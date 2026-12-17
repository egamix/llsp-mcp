"""Check that read-tools/5 plain-text excerpts keep every word of the read-tools/4 excerpts, in order (Work Item 5.9, part B).

Usage: python excerpt_words.py --url http://127.0.0.1:8767/mcp --catalog <catalog.sqlite> --out <result.json> <transcript.jsonl> [...]

The record IDs come from the get_record requests in the given Claude Code session files (the Observer sites re-runs 14b
and 14c). They are short IDs; --catalog (the served build's catalog.sqlite, opened read-only) gives the full IDs that
read-tools/4 needs. Each record is fetched under read-tools/4 and read-tools/5 with a 1 MiB response limit. For every explanation
record and every `source excerpt` paragraph, the visible text of the /4 excerpt (text nodes outside script and style, read with
html.parser) must appear word for word, in order, in the /5 text; extra words (the ` | ` between table cells) are allowed.
Standard library only.

Historical: needs a server that still answers read-tools/4, as built before 2026-12-16. Servers since answer read-tools/5 only.
"""
import argparse
import html.parser
import json
import sqlite3
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from replay import Client, requests_in  # noqa: E402


BLOCKS = {"p", "div", "li", "ul", "ol", "dl", "dt", "dd", "h1", "h2", "h3", "h4", "h5", "h6", "tr", "td", "th", "table",
          "blockquote", "br", "pre"}


class Visible(html.parser.HTMLParser):
    """Visible text: the text nodes outside script and style. A block tag ends a word, an inline tag (a, code, b) does not."""

    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.skip, self.text = 0, []

    def handle_starttag(self, tag, attrs):
        self.skip += tag in ("script", "style")
        self.text.append(" " if tag in BLOCKS else "")

    def handle_endtag(self, tag):
        self.skip -= tag in ("script", "style") and self.skip > 0
        self.text.append(" " if tag in BLOCKS else "")

    def handle_data(self, data):
        if not self.skip:
            self.text.append(data)

    @property
    def words(self):
        return "".join(self.text).split()


def words(text):
    parser = Visible()
    parser.feed(text)
    parser.close()
    return parser.words


def in_order(needle, haystack):
    at = 0
    for word in haystack:
        if at < len(needle) and word == needle[at]:
            at += 1
    return at == len(needle), at


def excerpts(response):
    out = []
    for row in (response.get("data") or {}).get("records", []):
        if row.get("status") != "FOUND" or row["record"]["recordType"] != "EXPLANATION":
            continue
        for number, section in enumerate(row.get("sections", [])):
            for block in section.get("blocks", []):
                if block.get("label") == "source excerpt" and block.get("kind") == "PARAGRAPH":
                    out.append((row["inputRecordId"][:16], number, block["text"]))
    return out


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--url", default="http://127.0.0.1:8767/mcp")
    parser.add_argument("--catalog", required=True)
    parser.add_argument("--out", required=True)
    parser.add_argument("files", nargs="+")
    args = parser.parse_args()
    ids = []
    for tool, arguments in requests_in(args.files):
        if tool == "get_record":
            ids += [i for i in arguments["recordIds"] if i not in ids]
    db = sqlite3.connect(f"file:{Path(args.catalog).resolve().as_posix()}?mode=ro", uri=True)
    ids = [r[0] for i in ids for r in db.execute("SELECT record_id FROM knowledge_records WHERE record_id LIKE ?", (i + "%",))]
    client = Client(args.url)
    result = {"records": 0, "excerpts": 0, "withTags": 0, "failures": []}
    for start in range(0, len(ids), 10):
        batch = ids[start:start + 10]
        base = {"recordIds": batch, "includeContent": True, "limits": {"responseBytes": 1048576}, "pageSize": 50}
        full, _ = client.call("get_record", {**base, "contractVersion": "read-tools/4"})
        compact, _ = client.call("get_record", {**base, "contractVersion": "read-tools/5"})
        a, b = excerpts(full), excerpts(compact)
        result["records"] += len({e[0] for e in a})
        if len(a) != len(b):
            result["failures"].append({"batch": batch, "reason": f"{len(a)} excerpts under /4, {len(b)} under /5"})
            continue
        for (record, number, old), (_, _, new) in zip(a, b):
            result["excerpts"] += 1
            result["withTags"] += old != new
            ok, matched = in_order(words(old), new.split())
            if not ok and old == new:
                # No tag, so the text is unchanged by rule; html.parser would still decode an entity such as &lt; in it.
                result["unchangedWithEntities"] = result.get("unchangedWithEntities", 0) + 1
                continue
            if not ok:
                result["failures"].append({"record": record, "section": number, "matchedWords": matched,
                                           "words": len(words(old)), "old": old[:300], "new": new[:300]})
    print(json.dumps({k: v if k != "failures" else len(v) for k, v in result.items()}))
    Path(args.out).write_text(json.dumps(result, indent=1), encoding="utf-8")
    return 1 if result["failures"] else 0


if __name__ == "__main__":
    sys.exit(main())
