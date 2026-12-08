"""Writes the review page: for each topic, the groups of both methods that hold the most of the topic's search hits.

The topics only choose which groups to show; grouping never sees them. Search is the configured MCP server's
default search (read-tools/4), first 50 hits.

Usage: report.py <work-dir> <out.md> <mcp-url> <topic>...
"""
import collections
import json
import sys
import urllib.request
from pathlib import Path

SHOWN = 2      # groups per method and topic
MEMBERS = 25   # members listed per group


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

    def search(self, query):
        result = self.call("tools/call", {"name": "search_knowledge", "arguments": {
            "contractVersion": "read-tools/4", "query": query, "pageSize": 50}})["result"]
        data = result.get("structuredContent") or json.loads(result["content"][0]["text"])
        return [h["recordId"] for h in data["data"]["hits"]]


def main():
    work, out, url, topics = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3], sys.argv[4:]
    units = json.loads((work / "units.json").read_text(encoding="utf8"))
    unit_of = collections.defaultdict(set)
    for i, u in enumerate(units):
        for r in u["records"]:
            unit_of[r].add(i)
    methods = {m: json.loads((work / f"groups-{m}.json").read_text(encoding="utf8")) for m in "AB"}
    mcp = Mcp(url)
    lines = ["# 3.12 grouping test: groups to review", "",
             "Each topic shows the groups that hold the most of its first 50 search hits. "
             "A = vector grouping only (RAPTOR-style). B = vectors plus shared API types (GraphRAG-style).",
             "Reason: `vector` = closer to the other members than 95% of random pairs; `shared API` = uses an API type "
             "another member uses (types used by over 5% of all units are ignored); `weak` = neither.", ""]
    for topic in topics:
        hits = [i for r in mcp.search(topic) for i in sorted(unit_of.get(r, ()))]
        lines += [f"## {topic}", "", f"{len(set(hits))} of the 50 hits are article sections, training sections or samples.", ""]
        for m, d in methods.items():
            holding = collections.Counter()
            for g in d["list"]:
                ids = {x["unit"] for x in g["members"]}
                holding[g["group"]] = len(ids & set(hits))
            by_id = {g["group"]: g for g in d["list"]}
            for gid, n in holding.most_common(SHOWN):
                if n == 0:
                    continue
                g = by_id[gid]
                kinds = ", ".join(f"{v} {k}" for k, v in sorted(g["kinds"].items()))
                within = f"; split from {' < '.join(g['parents'])}" if g.get("parents") else ""
                lines += [f"### {m}{gid}: {g['size']} members ({kinds}); {n} search hits{within}",
                          f"Most shared API types: {', '.join(a.rsplit('.', 1)[-1] for a in g['topApis']) or 'none'}", "",
                          "| Kind | Member | Reason | Shared API types |", "|---|---|---|---|"]
                for x in g["members"][:MEMBERS]:
                    name = x["label"] if x["kind"] == "sample" else f"{x['path']} — {x['label']}"
                    hit = " (hit)" if x["unit"] in hits else ""
                    apis = ", ".join(a.rsplit(".", 1)[-1] for a in x["sharedApis"])
                    lines.append(f"| {x['kind']} | {name.replace('|', '/')}{hit} | {x['reason']} | {apis} |")
                if g["size"] > MEMBERS:
                    lines.append(f"| | … {g['size'] - MEMBERS} more | | |")
                lines.append("")
    out.write_text("\n".join(lines), encoding="utf8")


if __name__ == "__main__":
    main()
