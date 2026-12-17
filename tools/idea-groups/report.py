"""Writes the review page: for each topic, the groups that hold the most of the topic's search hits.

The topics only choose which groups to show; grouping never sees them. Hits are the first 50 of the server's
default search plus the first 50 of a guides-only search (most default hits are API records, which are not
group members). Both searches are pinned to the grouped build, so a server on another build fails the run.

The page quotes picture descriptions, so it belongs in the git-ignored local/ folder, not in the repo.

Usage: report.py <work-dir> <out.md> <mcp-url> <build-id> <topic>...
"""
import collections
import json
import sys
import urllib.request
from pathlib import Path

SHOWN = 3      # groups per topic
MEMBERS = 25   # members listed per group
PICTURES = 8   # pictures listed per group


class Mcp:
    def __init__(self, url):
        self.url, self.session, self.n = url, None, 0
        self.call("initialize", {"protocolVersion": "2025-03-26", "capabilities": {}, "clientInfo": {"name": "idea-groups", "version": "1"}})
        self.call("notifications/initialized", {}, notify=True)

    def call(self, method, params, notify=False):
        self.n += 1
        body = {"jsonrpc": "2.0", "method": method, "params": params}
        if not notify:
            body["id"] = self.n
        headers = {"Content-Type": "application/json", "Accept": "application/json, text/event-stream"}
        if self.session:
            headers["Mcp-Session-Id"] = self.session
        with urllib.request.urlopen(urllib.request.Request(self.url, json.dumps(body).encode(), headers), timeout=60) as r:
            self.session = r.headers.get("Mcp-Session-Id") or self.session
            text = r.read().decode()
        for line in text.splitlines():
            if line.startswith("data:"):
                text = line[5:]
        return json.loads(text) if text.strip() else None

    def search(self, query, build, **extra):
        result = self.call("tools/call", {"name": "search_knowledge", "arguments": {
            "contractVersion": "read-tools/5", "query": query, "pageSize": 50, "buildId": build, **extra}})["result"]
        data = result.get("structuredContent") or json.loads(result["content"][0]["text"])
        if result.get("isError") or "data" not in data:
            raise SystemExit(f"search failed for {query!r}: {json.dumps(data)[:300]}")
        return [h["recordId"] for h in data["data"]["hits"]]


def main():
    work, out, url, build, topics = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3], sys.argv[4], sys.argv[5:]
    units = json.loads((work / "units.json").read_text(encoding="utf8"))
    unit_of = collections.defaultdict(set)
    for i, u in enumerate(units):
        for r in u["records"]:
            unit_of[r[:16]].add(i)  # read-tools/5 hits give record IDs by their first 16 characters
    d = json.loads((work / "groups-B.json").read_text(encoding="utf8"))
    by_id = {g["group"]: g for g in d["list"]}
    mcp = Mcp(url)
    lines = ["# 3.12 groups to review", "",
             "Each topic shows the groups that hold the most of its search hits (first 50 of the default search plus "
             "first 50 of a guides-only search).",
             "Reason: `vector` = closer to the other members than 95% of random pairs; `shared API` = uses an API type "
             "another member uses (types used by over 5% of all units are ignored); `same page` = another section of "
             "the same article is in the group; `names sample` / `named by a section` = the section's text names the "
             "sample's package or file; `weak` = none of these.",
             "Pictures: `on page` = shown in a member; `shared API` = the class names in its description are mostly "
             "used by this group's members.", ""]
    for topic in topics:
        records = mcp.search(topic, build) + mcp.search(topic, build, sourceKind="guide")
        hits = {i for r in records for i in unit_of.get(r[:16], ())}
        lines += [f"## {topic}", "", f"{len(hits)} of the hits are article sections, training sections or samples.", ""]
        holding = collections.Counter({g["group"]: len({x["unit"] for x in g["members"]} & hits) for g in d["list"]})
        for gid, n in holding.most_common(SHOWN):
            if n == 0:
                continue
            g = by_id[gid]
            kinds = ", ".join(f"{v} {k}" for k, v in sorted(g["kinds"].items()))
            within = f"; split from {' < '.join(g['parents'])}" if g.get("parents") else ""
            lines += [f"### B{gid}: {kinds}; {n} search hits{within}",
                      f"Most shared API types: {', '.join(a.rsplit('.', 1)[-1] for a in g['topApis']) or 'none'}", "",
                      "| Kind | Member | Reason | Shared API types |", "|---|---|---|---|"]
            for x in g["members"][:MEMBERS]:
                name = x["label"] if x["kind"] == "sample" else f"{x['path']} — {x['label']}"
                hit = " (hit)" if x["unit"] in hits else ""
                apis = ", ".join(a.rsplit(".", 1)[-1] for a in x["sharedApis"])
                lines.append(f"| {x['kind']} | {cell(name)}{hit} | {x['reason']} | {apis} |")
            if g["size"] > MEMBERS:
                lines.append(f"| | … {g['size'] - MEMBERS} more | | |")
            for p in g.get("pictures", [])[:PICTURES]:
                where = ", ".join(x.rsplit("/", 1)[-1] for x in p["pages"])
                apis = ", ".join(a.rsplit(".", 1)[-1] for a in p["sharedApis"])
                lines.append(f"| picture ({p['kind']}) | {cell(p['summary'])} — {cell(where)} | {p['reason']} | {apis} |")
            if len(g.get("pictures", [])) > PICTURES:
                lines.append(f"| | … {len(g['pictures']) - PICTURES} more pictures | | |")
            lines.append("")
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text("\n".join(lines), encoding="utf8")


def cell(text):
    return text.replace("|", "/").replace("\n", " ")


if __name__ == "__main__":
    main()
