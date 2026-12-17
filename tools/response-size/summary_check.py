"""Check the search `summary` of every hit of the committed queries, and draw a sample for the owner (Work Item 5.9, part A).

Usage: python summary_check.py --url http://127.0.0.1:8767/mcp --out <result.json> [--sample 60] [--seed 59]

Runs the 20 search tasks and the 42 name queries (default search, 10 hits, read-tools/5; a hit has a `summary`, and a
`snippet` only when it has no summary, so the old snippet column of the 2026-12 note comes from its read-tools/4 run). Each hit's record is read with get_record (includeContent). The check, per hit with a summary:
  - at most 240 characters;
  - the summary without a trailing "…" is a substring of the normalised text of one block of the record's first section
    (or of the section title), where normalising is RecordSummary.normalise: HTML tags removed, {@link}/{@code} replaced by
    their label, comment markers at the start of a line removed, whitespace collapsed.
It also counts hits without a summary (they keep the snippet) and lists a seeded random sample of hits with record type,
old snippet and new summary side by side. Standard library only.
"""
import argparse
import json
import random
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "compare-search"))
import compare_search  # noqa: E402
from hit_lists import queries  # noqa: E402

BLOCK_TAGS = {"p", "br", "div", "li", "ul", "ol", "dl", "dt", "dd", "tr", "td", "th", "table", "pre", "blockquote",
              "h1", "h2", "h3", "h4", "h5", "h6"}
TAG = re.compile(r"</?([A-Za-z][A-Za-z0-9]*)(\s[^>]*)?/?>")
INLINE = re.compile(r"\{@(linkplain|link|code|literal)\s+([^}]*)\}")
ENTITY = re.compile(r"&(lt|gt|amp|quot|nbsp|#39|apos);")
LT, GT = "", ""
SPACE = re.compile(r"[ \t\n\r\f\v]+")


def label(body):
    depth = 0
    for i, c in enumerate(body):
        if c == "(":
            depth += 1
        elif c == ")":
            depth -= 1
        elif depth == 0 and c.isspace():
            return body[i:].strip()
    return body


def normalise(text):
    lines = []
    for line in re.split(r"\r?\n", text):
        s = re.sub(r"^(/\*+|\*+/|\*+(?!\*)|//+|#+)\s?", "", line.strip())
        lines.append(re.sub(r"\s*\*+/$", "", s) + " ")
    s = "".join(lines)

    def inline(m):
        body = m.group(2).strip()
        if m.group(1).startswith("link"):
            body = label(body)
        return body.replace("<", LT).replace(">", GT)

    s = INLINE.sub(inline, s)
    s = TAG.sub(lambda m: " " if m.group(1).lower() in BLOCK_TAGS else "", s)
    names = {"lt": LT, "gt": GT, "amp": "&", "quot": '"', "nbsp": " "}
    s = ENTITY.sub(lambda m: names.get(m.group(1), "'"), s)
    return SPACE.sub(" ", s.replace(LT, "<").replace(GT, ">")).strip()


def block_texts(section):
    out = [section.get("title", "")]
    for block in section.get("blocks", []):
        out.append(block.get("text", ""))
        out += [i.get("text", "") for i in block.get("items", [])]
    return [normalise(t) for t in out if t]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--url", default="http://127.0.0.1:8767/mcp")
    parser.add_argument("--out", required=True)
    parser.add_argument("--sample", type=int, default=60)
    parser.add_argument("--seed", type=int, default=59)
    args = parser.parse_args()
    compare_search.CONTRACT = "read-tools/5"
    client = compare_search.Client(args.url)
    hits, cache = [], {}
    for label_, query in queries().items():
        if label_.startswith("exact:"):
            continue
        response, _ = client.call("search_knowledge", query=query, pageSize=10)
        for rank, hit in enumerate(response["data"]["hits"], 1):
            hits.append({"query": label_, "rank": rank, "recordId": hit["recordId"], "recordType": hit["type"],
                         "path": compare_search.citation_paths(hit)[0], "snippet": hit.get("snippet"), "summary": hit.get("summary")})
    result = {"hits": len(hits), "withSummary": 0, "withoutSummary": [], "tooLong": [], "notInText": []}
    for hit in hits:
        summary = hit["summary"]
        if summary is None:
            result["withoutSummary"].append({k: hit[k] for k in ("query", "recordType", "path", "snippet")})
            continue
        result["withSummary"] += 1
        if len(summary) > 240:
            result["tooLong"].append(hit)
        if hit["recordId"] not in cache:
            record, _ = client.call("get_record", recordIds=[hit["recordId"]], includeContent=True, pageSize=1)
            cache[hit["recordId"]] = block_texts(record["data"]["records"][0]["sections"][0])
        needle = summary[:-1] if summary.endswith("…") else summary
        if not any(needle in text for text in cache[hit["recordId"]]):
            result["notInText"].append(hit)
    random.Random(args.seed).shuffle(hits)
    result["sample"] = [{k: h[k] for k in ("recordType", "path", "snippet", "summary")} for h in hits[:args.sample]]
    Path(args.out).write_text(json.dumps(result, indent=1, ensure_ascii=False), encoding="utf-8")
    print({k: (len(v) if isinstance(v, list) else v) for k, v in result.items()})


if __name__ == "__main__":
    sys.exit(main())
