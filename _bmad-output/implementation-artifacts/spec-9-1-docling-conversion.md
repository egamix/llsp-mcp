---
title: 'Convert PDF and PPTX files to guide markdown with docling'
type: 'feature'
created: '2026-10-30'
status: 'ready-for-dev'
route: 'dispatch'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/epic-9-context.md', '{project-root}/_bmad-output/implementation-artifacts/spike-9-1-docling-conversion.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** The owner's training decks (PDF; PPTX later) cannot be searched by agents. The Java ingest reads only text formats and must stay free of Python, docling and network access.

**Approach:** A standalone Python worker, run before ingest, converts each PDF or PPTX into one markdown file in an output folder that becomes the guides input. The markdown carries provenance and page/slide markers and is the frozen source of record. Training material is for purely internal team use (owner, 2026-10-30).

**Decisions:**
- Pairs named `X (with notes).pdf` and `X.pdf`: convert only the notes version, and use the plain one to separate notes from slide text. The plain file is not converted on its own.
- The worker uses the CPU build of PyTorch, with docling pinned to 2.145.0 on Python 3.13.
- Speaker notes are kept, labelled as notes, so 9.2 can mark them and rank them below slide text (owner, 2026-11-02).

## Boundaries & Constraints

**Always:** Output markdown is deterministic: no timestamps, stable ordering, LF line endings. A source whose SHA-256 is unchanged since the last run is skipped and its markdown is left byte-identical. Conversion runs with network access blocked inside the process. A missing model fails with a clear error naming the models folder and the download command. One bad file is recorded in the report and never stops the others.

**Never:** No change to the Java build, `cli ingest` or the serving image. No committed converted content or decks (they are confidential). No OCR of screenshots, picture descriptions or code-formula models. No GPU dependency.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| PDF deck | `D.pdf` | `D.md`: YAML header (`source`, `sourceSha256`, `sourceKind: pdf`, `converter`, `models`), `<!-- page: N -->` before each page's content | N/A |
| PPTX deck | `S.pptx` | `S.md`, `sourceKind: slide-deck`, `<!-- slide: N -->` markers | N/A |
| Notes pair | `X (with notes).pdf` + `X.pdf` | one `X (with notes).md`; text not on the plain page goes inside `<!-- notes -->` … `<!-- /notes -->` for that page; header has `notesBaseline` + its SHA-256 | page counts differ → no notes split, report a warning |
| Code block | code item on a PDF page | text re-read from the PDF text layer inside the item's box, line breaks kept | empty re-read → keep docling text |
| Image-only page | slide with only pictures | page marker kept, no `<!-- image -->` placeholders | N/A |
| Unchanged | same SHA-256 as the existing header | file untouched, report `UNCHANGED` | N/A |
| Corrupt file | truncated PDF | report `FAILED` + reason; other files convert | exit code 1 if any `FAILED` |
| No models | empty models folder | nothing converted | exit code 2, message names `download-models` |

</frozen-after-approval>

## Code Map

- `tools/contracts/` -- existing Python tooling; follow its style (standard library `unittest`, run from repo root). Do not change it.
- `app/cli/src/main/java/com/luciadmcp/knowledge/cli/IngestArguments.java` -- `--guides` is the folder the worker's output feeds. Do not change it.
- `_bmad-output/implementation-artifacts/spike-9-1-docling-conversion.md` -- the spike script and its findings: collapsed code, notes diffing, entities, stray numbers.
- docling API: `DocumentConverter`, `PdfPipelineOptions(artifacts_path=…, do_ocr=True, do_table_structure=True)`, `doc.iterate_items()` with `prov[0].page_no`/`bbox`. `docling-tools models download -o DIR` fetches the models. pypdfium2 `PdfTextPage.get_text_bounded` does the code re-read.
- Gitignore: `.gitignore` must cover any local output and venv paths the README suggests.

## Tasks & Acceptance

**Execution:**
- [ ] `tools/docling-convert/requirements.txt` -- pin docling 2.145.0 and the CPU PyTorch index -- reproducible install
- [ ] `tools/docling-convert/convert.py` -- CLI with `download-models --models DIR` and `convert --in DIR --out DIR --models DIR`. It covers: pairing, hashing and skipping, offline socket guard, the docling pipeline, notes split, code re-read, cleanup (entities, placeholders, a stray number before the first heading), header and markers, and `conversion-report.json` -- the feature
- [ ] `tools/docling-convert/test_convert.py` -- unit tests for header, markers, notes split, cleanup, skip-unchanged and failure isolation, using fake documents. One real-docling test converts a PPTX generated with python-pptx inside a socket guard -- covers the matrix without the confidential decks
- [ ] `tools/docling-convert/README.md` -- install, download models once, convert, rerun -- operator use
- [ ] `docs/roadmap.md` -- mark 9.1 built -- status

**Acceptance Criteria:**
- Given both training decks and a downloaded models folder, when `convert` runs, then it writes two markdown files and a report with no `FAILED` entry. The Lightspeed page 19 code block appears with its original line breaks, and the page 18 annotation lines are inside a notes block.
- Given a second run on the same inputs, when `convert` runs, then both files are reported `UNCHANGED` and their bytes are identical.
- Given any run, when a network connection is attempted inside the process, then it raises, and no test or run makes a network call.

## Verification

**Commands:**
- `D:/tmp/docling-venv/Scripts/python.exe -m unittest discover -s tools/docling-convert` -- expected: all pass
- `D:/tmp/docling-venv/Scripts/python.exe tools/docling-convert/convert.py convert --in "D:/luciad training/2. Presentation" --out D:/tmp/guides-converted --models D:/tmp/docling-models` -- expected: exit 0, 2 files, report clean

**Manual checks:**
- Read the page 18–19 output and two image-only pages in the converted Lightspeed file.
