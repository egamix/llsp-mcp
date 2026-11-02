"""Convert PDF and PPTX files into guide markdown for the guides ingester (Story 9.1).

Runs before ingest and outside the Java build. Conversion never touches the network: models are
downloaded once with ``download-models`` and read from a local folder.

    python convert.py download-models --models DIR
    python convert.py convert --in DIR --out DIR --models DIR
"""
import argparse
import hashlib
import html
import importlib.metadata
import ipaddress
import json
import os
import re
import socket
import sys
import unicodedata
from contextlib import contextmanager
from dataclasses import dataclass, field, replace
from pathlib import Path

NOTES_SUFFIX = " (with notes)"
SOURCE_KINDS = {".pdf": "pdf", ".pptx": "slide-deck"}
MARKERS = {"pdf": "page", "slide-deck": "slide"}
REQUIRED_MODELS = ("RapidOcr", "docling-project--docling-layout-heron", "docling-project--docling-models")
REPORT_FILE = "conversion-report.json"
EXIT_OK, EXIT_FAILED, EXIT_NO_MODELS = 0, 1, 2


class NetworkBlocked(RuntimeError):
    """Raised when code inside a conversion tries to reach a non-loopback address."""


@dataclass(frozen=True)
class Block:
    """One rendered unit of a page: a heading, paragraph, list item, code block or table."""
    page: int
    kind: str  # heading | text | list | code | table
    text: str
    level: int = 0
    marker: str = "-"
    box: tuple | None = None  # (left, bottom, right, top) in PDF points, bottom-left origin


@dataclass
class Result:
    source: str
    status: str  # CONVERTED | UNCHANGED | FAILED
    output: str | None = None
    pages: int | None = None
    notesBaseline: str | None = None
    warnings: list = field(default_factory=list)
    reason: str | None = None


# ---------------------------------------------------------------------------------- network guard

def _loopback(host):
    if host in ("localhost", "", None):
        return True
    try:
        return ipaddress.ip_address(host).is_loopback
    except ValueError:
        return False


@contextmanager
def network_blocked():
    """Block every non-loopback connection and name lookup for the duration of the block.

    Loopback stays open because asyncio and some native libraries use local socket pairs.
    """
    real_connect, real_connect_ex = socket.socket.connect, socket.socket.connect_ex
    real_getaddrinfo, real_create = socket.getaddrinfo, socket.create_connection

    def check(sock, address):
        if sock.family == getattr(socket, "AF_UNIX", object()) or not isinstance(address, tuple):
            return
        if not _loopback(address[0]):
            raise NetworkBlocked(f"network access is blocked during conversion: {address[0]}")

    def connect(sock, address):
        check(sock, address)
        return real_connect(sock, address)

    def connect_ex(sock, address):
        check(sock, address)
        return real_connect_ex(sock, address)

    def getaddrinfo(host, *args, **kwargs):
        if not _loopback(host):
            raise NetworkBlocked(f"network access is blocked during conversion: {host}")
        return real_getaddrinfo(host, *args, **kwargs)

    def create_connection(address, *args, **kwargs):
        if not _loopback(address[0]):
            raise NetworkBlocked(f"network access is blocked during conversion: {address[0]}")
        return real_create(address, *args, **kwargs)

    socket.socket.connect, socket.socket.connect_ex = connect, connect_ex
    socket.getaddrinfo, socket.create_connection = getaddrinfo, create_connection
    try:
        yield
    finally:
        socket.socket.connect, socket.socket.connect_ex = real_connect, real_connect_ex
        socket.getaddrinfo, socket.create_connection = real_getaddrinfo, real_create


# ---------------------------------------------------------------------------------- inputs

def sha256_file(path):
    digest = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def plan_inputs(in_dir):
    """Return (source, baseline-or-None) pairs in a stable order.

    A plain ``X.pdf`` next to ``X (with notes).pdf`` is only the notes baseline and is not
    converted on its own.
    """
    files = sorted((p for p in in_dir.rglob("*") if p.is_file() and p.suffix.lower() in SOURCE_KINDS),
                   key=lambda p: p.relative_to(in_dir).as_posix())
    baselines = {}
    for p in files:
        if p.stem.endswith(NOTES_SUFFIX):
            plain = p.with_name(p.stem[: -len(NOTES_SUFFIX)] + p.suffix)
            if plain.is_file():
                baselines[p] = plain
    used = set(baselines.values())
    return [(p, baselines.get(p)) for p in files if p not in used]


def model_ids(models_dir):
    """Identify each model folder by name and a hash of its relative paths and bytes."""
    ids = []
    for folder in sorted(p for p in models_dir.iterdir() if p.is_dir()):
        digest = hashlib.sha256()
        for f in sorted((q for q in folder.rglob("*") if q.is_file()), key=lambda q: q.relative_to(folder).as_posix()):
            digest.update(f.relative_to(folder).as_posix().encode())
            digest.update(sha256_file(f).encode())
        ids.append(f"{folder.name}@sha256:{digest.hexdigest()[:16]}")
    return ids


def missing_models(models_dir):
    if not models_dir.is_dir():
        return list(REQUIRED_MODELS)
    return [m for m in REQUIRED_MODELS if not (models_dir / m).is_dir() or not any((models_dir / m).rglob("*"))]


def converter_id():
    return f"docling {importlib.metadata.version('docling')}"


WORKER_ID = "convert.py@sha256:" + hashlib.sha256(Path(__file__).read_bytes().replace(b"\r\n", b"\n")).hexdigest()[:16]


def worker_id():
    """This script's own hash, taken when it loads, so a changed worker reconverts instead of
    skipping and an edit during a run cannot mix hashes."""
    return WORKER_ID


# ---------------------------------------------------------------------------------- header

def header_lines(fields):
    """Hand-written YAML so the bytes never depend on a YAML library's formatting."""
    lines = ["---"]
    for key, value in fields.items():
        if value is None:
            continue
        if isinstance(value, list):
            lines.append(f"{key}:")
            lines.extend(f"  - {json.dumps(v, ensure_ascii=False)}" for v in value)
        else:
            lines.append(f"{key}: {json.dumps(value, ensure_ascii=False)}")
    lines.append("---")
    return lines


def read_header(md_path):
    """Return the scalar header fields of an existing output file, or {} when absent or unreadable."""
    try:
        text = md_path.read_text(encoding="utf-8")
    except OSError:
        return {}
    if not text.startswith("---\n"):
        return {}
    fields = {}
    for line in text.split("\n")[1:]:
        if line == "---":
            break
        m = re.match(r"^(\w+): (.+)$", line)
        if m:
            try:
                fields[m.group(1)] = json.loads(m.group(2))
            except json.JSONDecodeError:
                pass
    return fields


# ---------------------------------------------------------------------------------- blocks

def squash(text):
    """Comparison key: letters and digits only, after NFKC and entity decoding. Bullets, quotes,
    dashes and table pipes are rendered differently by docling and the PDF text layer."""
    return re.sub(r"[\W_]+", "", unicodedata.normalize("NFKC", html.unescape(text))).casefold()


def clean(text):
    return unicodedata.normalize("NFKC", html.unescape(text)).strip()


def blocks_from_docling(doc, page_height=None):
    """Flatten a DoclingDocument into Blocks in reading order. Pictures, page headers and footers
    are dropped; tables are rendered with docling's own markdown exporter."""
    from docling_core.types.doc import CodeItem, DocItemLabel, ListItem, SectionHeaderItem, TableItem, TitleItem, TextItem

    skip = {DocItemLabel.PAGE_HEADER, DocItemLabel.PAGE_FOOTER, DocItemLabel.PICTURE}
    blocks = []
    for item, _level in doc.iterate_items():
        label = getattr(item, "label", None)
        if label in skip or not getattr(item, "prov", None):
            continue
        prov = item.prov[0]
        page = prov.page_no
        box = None
        if page_height and page in page_height:
            b = prov.bbox.to_bottom_left_origin(page_height[page])
            box = (b.l, b.b, b.r, b.t)
        if isinstance(item, TableItem):
            blocks.append(Block(page, "table", clean(item.export_to_markdown(doc)), box=box))
        elif isinstance(item, CodeItem):
            blocks.append(Block(page, "code", item.text.strip(), box=box))
        elif isinstance(item, (TitleItem, SectionHeaderItem)):
            blocks.append(Block(page, "heading", clean(item.text), box=box))
        elif isinstance(item, ListItem):
            marker = (item.marker or "1.") if item.enumerated else "-"
            blocks.append(Block(page, "list", clean(item.text), marker=marker, box=box))
        elif isinstance(item, TextItem):
            blocks.append(Block(page, "text", clean(item.text), box=box))
    return [b for b in blocks if b.text]


def drop_slide_numbers(blocks):
    """A text block that is only the page's own number is a printed slide number, not content."""
    return [b for b in blocks if not (b.kind == "text" and b.text.strip() == str(b.page))]


def note_lines(notes_text, base_text):
    """Lines of the "with notes" page that are not lines of the plain page."""
    base = {squash(line) for line in base_text.splitlines()}
    return [line.strip() for line in notes_text.splitlines() if squash(line) and squash(line) not in base]


def _keyed(text):
    """``squash(text)`` plus, for each of its characters, the index in ``text`` it came from."""
    chars, where = [], []
    for i, ch in enumerate(text):
        for c in re.sub(r"[\W_]+", "", unicodedata.normalize("NFKC", ch)).casefold():
            chars.append(c)
            where.append(i)
    return "".join(chars), where


def _cut(text, keys):
    """Find each key (longest first) in ``text`` by comparison key; return (rest, cut parts)."""
    keyed, where = _keyed(text)
    spans = []
    for key in sorted(keys, key=lambda k: (-len(k), k)):
        at = keyed.find(key)
        while at >= 0:
            span = (where[at], where[at + len(key) - 1] + 1)
            if all(span[1] <= s or span[0] >= e for s, e in spans):
                spans.append(span)
                break
            at = keyed.find(key, at + 1)
    spans.sort()
    rest, last = [], 0
    for s, e in spans:
        rest.append(text[last:s])
        last = e
    return " ".join(" ".join(rest + [text[last:]]).split()), [text[s:e].strip() for s, e in spans]


def boilerplate_keys(page_texts, share=0.5):
    """Comparison keys of lines printed on at least ``share`` of the pages (confidentiality
    footers, copyright lines), which docling does not always label as page header or footer."""
    counts = {}
    for text in page_texts:
        for key in {squash(line) for line in text.splitlines()}:
            if len(key) >= 6:
                counts[key] = counts.get(key, 0) + 1
    return {key for key, n in counts.items() if n >= share * len(page_texts)} if page_texts else set()


def drop_boilerplate(blocks, keys):
    """Drop blocks made only of boilerplate lines (and digits, such as a page number)."""
    def only_boilerplate(text):
        rest = squash(text)
        for key in sorted(keys, key=lambda k: (-len(k), k)):
            rest = rest.replace(key, "")
        return rest.isdigit() or not rest
    return [b for b in blocks if not (keys and squash(b.text) and only_boilerplate(b.text))]


def _made_of(key, page_text):
    """True when ``key`` consists only of whole lines of ``page_text``, in any order. Lines shorter
    than four characters (page numbers, single symbols) are ignored so they cannot erase parts of
    a note."""
    rest = key
    for line in sorted({k for k in (squash(line) for line in page_text.splitlines()) if len(k) >= 4},
                       key=lambda k: (-len(k), k)):
        rest = rest.replace(line, "")
    return not rest


def split_notes(blocks, notes_pages, baseline_pages, layer_text=None):
    """Classify every block, then add the note lines no block carries."""
    tagged = classify_blocks(blocks, notes_pages, baseline_pages, layer_text)
    return tagged + uncovered_notes(tagged, notes_pages, baseline_pages)


def classify_blocks(blocks, notes_pages, baseline_pages, layer_text=None):
    """Return (block, is_note) pairs. ``notes_pages`` and ``baseline_pages`` map page number to the
    text layer of that page in the "with notes" and the plain PDF. ``layer_text(page, box)``
    returns the "with notes" text layer inside a box.

    A block that is exactly a note line is a note. A block found whole on the plain page is slide
    content. Otherwise docling has merged slide text and a note typed next to it: note lines are
    cut out (row by row for code and tables) and the rest stays slide content. Text and list
    blocks that match no note line and are not on the plain page are notes, unless their area has
    no text layer: notes are typed text, so such a block was read by OCR from a slide image. Code
    and tables are kept as slide content, because their layout differs from the text layer.
    """
    out = []
    for b in blocks:
        base = squash(baseline_pages.get(b.page, ""))
        noted = {squash(line) for line in note_lines(notes_pages.get(b.page, ""), baseline_pages.get(b.page, ""))}
        key = squash(b.text)
        if key and key in noted:
            out.append((b, True))
            continue
        if not key or not noted or key in base or _made_of(key, baseline_pages.get(b.page, "")):
            out.append((b, False))
            continue
        if b.kind in ("code", "table"):
            rows = b.text.split("\n")
            moved = [row.strip() for row in rows if squash(row) and squash(row) in noted]
            kept = [row for row in rows if not (squash(row) and squash(row) in noted)]
            if moved and any(squash(row) for row in kept):
                out.append((replace(b, text="\n".join(kept).strip("\n")), False))
            out += [(replace(b, kind="text", text=" ".join(moved)), True)] if moved else [(b, False)]
            continue
        rest, cut = _cut(b.text, [k for k in noted if k])
        if cut and squash(rest) and squash(rest) in base:
            out.append((replace(b, text=rest), False))
            out.append((replace(b, kind="text", text=" ".join(cut)), True))
        elif not cut and layer_text and b.box and not squash(layer_text(b.page, b.box)):
            out.append((b, False))
        else:
            out.append((b, True))
    return out


def uncovered_notes(tagged, notes_pages, baseline_pages):
    """Note lines that no block carries, for example because docling read their area as a
    picture, taken straight from the text layer so no note is lost."""
    covered = {}
    for b, _ in tagged:
        covered[b.page] = covered.get(b.page, "") + squash(b.text)
    extra = []
    for page in sorted(notes_pages):
        for line in note_lines(notes_pages[page], baseline_pages.get(page, "")):
            if squash(line) not in covered.get(page, ""):
                extra.append((Block(page, "text", clean(line)), True))
    return extra


def reread_code(blocks, page_text_in_box):
    """Replace each code block's text with the text found inside its box on the source page, which
    keeps the line breaks docling drops. ``page_text_in_box(page, box)`` returns that text."""
    out = []
    for b in blocks:
        if b.kind == "code" and b.box:
            text = page_text_in_box(b.page, b.box).replace("\r\n", "\n").replace("\r", "\n")
            text = "\n".join(line.rstrip() for line in text.split("\n")).strip("\n")
            if text.strip():
                b = replace(b, text=text)
        out.append(b)
    return out


def render_block(b):
    if b.kind == "heading":
        return f"## {b.text}"
    if b.kind == "list":
        return f"{b.marker} {b.text}"
    if b.kind == "code":
        return f"```\n{b.text}\n```"
    return b.text


def render_blocks(blocks):
    """Blocks separated by blank lines; consecutive list items stay together as one list."""
    lines, previous = [], None
    for b in blocks:
        if not (previous == "list" and b.kind == "list"):
            lines.append("")
        lines.append(render_block(b))
        previous = b.kind
    return lines


def render(fields, marker, pages, tagged):
    """Render the header, then for each page its marker, slide content and a notes block."""
    lines = header_lines(fields)
    by_page = {}
    for b, is_note in tagged:
        by_page.setdefault(b.page, ([], []))[1 if is_note else 0].append(b)
    for page in range(1, pages + 1):
        content, notes = by_page.get(page, ([], []))
        lines += ["", f"<!-- {marker}: {page} -->"]
        lines += render_blocks(content)
        if notes:
            lines += ["", "<!-- notes -->"] + render_blocks(notes) + ["", "<!-- /notes -->"]
    return "\n".join(lines) + "\n"


# ---------------------------------------------------------------------------------- conversion

def pdf_tools(path):
    import pypdfium2 as pdfium
    pdf = pdfium.PdfDocument(str(path))

    def page_text(page):
        return pdf[page - 1].get_textpage().get_text_range()

    def text_in_box(page, box, pad=1.0):
        left, bottom, right, top = box
        return pdf[page - 1].get_textpage().get_text_bounded(left - pad, bottom - pad, right + pad, top + pad)

    return pdf, page_text, text_in_box


def make_converter(models_dir):
    from docling.datamodel.base_models import InputFormat
    from docling.datamodel.pipeline_options import PdfPipelineOptions, RapidOcrOptions
    from docling.document_converter import DocumentConverter, PdfFormatOption, PowerpointFormatOption

    opts = PdfPipelineOptions(artifacts_path=str(models_dir), do_ocr=True, do_table_structure=True,
                              do_code_enrichment=False, do_formula_enrichment=False,
                              do_picture_classification=False, do_picture_description=False,
                              ocr_options=RapidOcrOptions(backend="torch"))
    return DocumentConverter(
        allowed_formats=[InputFormat.PDF, InputFormat.PPTX],
        format_options={InputFormat.PDF: PdfFormatOption(pipeline_options=opts),
                        InputFormat.PPTX: PowerpointFormatOption()})


def convert_one(converter, source, baseline, rel, out_path, models, warnings):
    kind = SOURCE_KINDS[source.suffix.lower()]
    doc = converter.convert(source, raises_on_error=True).document
    pages = max([len(doc.pages)] + [p.page_no for item, _ in doc.iterate_items() for p in getattr(item, "prov", [])])
    heights = {n: p.size.height for n, p in doc.pages.items()} if kind == "pdf" else None
    blocks = drop_slide_numbers(blocks_from_docling(doc, heights))
    tagged = None
    if kind == "pdf":
        pdf, notes_text, text_in_box = pdf_tools(source)
        texts = {n: notes_text(n) for n in range(1, len(pdf) + 1)}
        blocks = drop_boilerplate(reread_code(blocks, text_in_box), boilerplate_keys(list(texts.values())))
        warning = pair_warning(source, baseline)
        if warning:
            warnings.append(warning)
        elif baseline:
            plain, plain_text, _ = pdf_tools(baseline)
            tagged = split_notes(blocks, texts, {n: plain_text(n) for n in range(1, len(plain) + 1)}, text_in_box)
            plain.close()
        pdf.close()
    if tagged is None:
        tagged = [(b, False) for b in blocks]
    fields = {"source": rel, "sourceSha256": sha256_file(source), "sourceKind": kind,
              "notesBaseline": baseline.name if baseline else None,
              "notesBaselineSha256": sha256_file(baseline) if baseline else None,
              "converter": converter_id(), "worker": worker_id(), "models": models}
    write_atomically(out_path, render(fields, MARKERS[kind], pages, tagged).encode("utf-8"))
    return pages


def pair_warning(source, baseline):
    """The warning for a notes pair whose page counts differ (no notes split), or None."""
    if not baseline or source.suffix.lower() != ".pdf":
        return None
    import pypdfium2 as pdfium
    notes, plain = pdfium.PdfDocument(str(source)), pdfium.PdfDocument(str(baseline))
    try:
        if len(notes) != len(plain):
            return f"notes not split: {len(notes)} pages vs {len(plain)} in {baseline.name}"
        return None
    finally:
        notes.close(), plain.close()


def write_atomically(path, data):
    """Write to a temporary file beside ``path`` and rename it into place, so an interrupted write
    never leaves a file whose header claims a finished conversion."""
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_name(path.name + ".tmp")
    try:
        tmp.write_bytes(data)
        os.replace(tmp, path)
    finally:
        tmp.unlink(missing_ok=True)


def stale_outputs(out_dir, planned):
    """Markdown files this worker wrote earlier whose source is no longer planned (renamed,
    deleted, or now only the plain half of a notes pair). They are reported, not deleted."""
    if not out_dir.is_dir():
        return []
    stale = []
    for md in sorted(out_dir.rglob("*.md"), key=lambda p: p.relative_to(out_dir).as_posix()):
        rel = md.relative_to(out_dir).as_posix()
        if rel.casefold() not in planned and str(read_header(md).get("worker", "")).startswith("convert.py@"):
            stale.append(rel)
    return stale


def run(in_dir, out_dir, models_dir, converter_factory=make_converter):
    """Convert every input, write the report, and return the exit code."""
    missing = missing_models(models_dir)
    if missing:
        print(f"error: models folder {models_dir} is missing {', '.join(missing)}; run once with network access: "
              f"python convert.py download-models --models {models_dir}", file=sys.stderr)
        return EXIT_NO_MODELS
    os.environ.update(HF_HUB_OFFLINE="1", TRANSFORMERS_OFFLINE="1")
    models = model_ids(models_dir)
    results = []
    claimed = {}  # output path (case-folded) -> the source that writes it
    with network_blocked():
        converter = None
        for source, baseline in plan_inputs(in_dir):
            rel = source.relative_to(in_dir).as_posix()
            out_rel = rel[: -len(source.suffix)] + ".md"
            out_path = out_dir / out_rel
            result = Result(rel, "FAILED", output=out_rel, notesBaseline=baseline.name if baseline else None)
            try:
                if out_rel.casefold() in claimed:
                    raise ValueError(f"output {out_rel} is already written for {claimed[out_rel.casefold()]}; "
                                     f"rename one of the two sources")
                claimed[out_rel.casefold()] = rel
                existing = read_header(out_path)
                if (existing.get("sourceSha256") == sha256_file(source)
                        and existing.get("notesBaselineSha256") == (sha256_file(baseline) if baseline else None)
                        and existing.get("converter") == converter_id()
                        and existing.get("worker") == worker_id()):
                    result.status = "UNCHANGED"
                    warning = pair_warning(source, baseline)
                    if warning:
                        result.warnings.append(warning)
                else:
                    converter = converter or converter_factory(models_dir)
                    result.pages = convert_one(converter, source, baseline, rel, out_path, models, result.warnings)
                    result.status = "CONVERTED"
            except Exception as e:  # one bad file never stops the others
                result.reason = f"{type(e).__name__}: {e}"
            results.append(result)
            print(f"{result.status} {rel}" + (f" ({result.reason})" if result.reason else ""), flush=True)
    stale = stale_outputs(out_dir, set(claimed))
    for rel in stale:
        print(f"STALE {rel} (its source is gone or is now a notes baseline; delete it before ingest)", flush=True)
    report = {"converter": converter_id(), "models": models,
              "files": [{k: v for k, v in vars(r).items() if v not in (None, [])} for r in results]}
    if stale:
        report["stale"] = stale
    out_dir.mkdir(parents=True, exist_ok=True)
    (out_dir / REPORT_FILE).write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return EXIT_FAILED if any(r.status == "FAILED" for r in results) else EXIT_OK


def download(models_dir):
    from docling.utils.model_downloader import download_models
    download_models(models_dir, progress=True, with_layout=True, with_tableformer=True, with_rapidocr=True,
                    with_code_formula=False, with_picture_classifier=False)
    return EXIT_OK


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    sub = parser.add_subparsers(dest="command", required=True)
    d = sub.add_parser("download-models", help="fetch the docling models once (needs network access)")
    d.add_argument("--models", type=Path, required=True)
    c = sub.add_parser("convert", help="convert PDF and PPTX files to markdown (no network access)")
    c.add_argument("--in", dest="in_dir", type=Path, required=True)
    c.add_argument("--out", type=Path, required=True)
    c.add_argument("--models", type=Path, required=True)
    args = parser.parse_args(argv)
    if args.command == "download-models":
        return download(args.models)
    return run(args.in_dir, args.out, args.models)


if __name__ == "__main__":
    sys.exit(main())
