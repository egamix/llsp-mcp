"""Response size per tool call and per field, through MCP, for Work Item 5.9 (read-tools/5).

Usage: python measure.py --url http://127.0.0.1:8766/mcp --contract read-tools/4 --out <result.json> [--tasks <4.3 tasks.json>]

Calls a fixed set: the 20 committed search tasks (hybrid, 10 hits), get_record on large types, check_symbols on an
import list, get_relationships on an add-on class. For each call it records the bytes of the text content the agent
reads, and attributes the bytes of every leaf value ('"key":value,') to its key name, so the field shares add up
to about the whole response. Standard library only; it connects to the given server and nothing else.
"""
import argparse
import collections
import json
import sys
import urllib.request
from pathlib import Path

LARGE_TYPES = ["com.luciad.view.lightspeed.ILspView", "com.luciad.model.TLcdVectorModel"]
IMPORTS = ["com.luciad.view.lightspeed.ILspView", "com.luciad.model.TLcdVectorModel#addElement",
           "com.luciad.view.lightspeed.layer.shape.TLspShapeLayerBuilder", "com.luciad.shape.shape2D.TLcdLonLatPoint",
           "com.luciad.lucy.addons.tea.lineofsight.TLcyLOSAddOn", "com.luciad.view.lightspeed.TLspNoSuchView"]


class Client:
    def __init__(self, url, contract):
        self.url, self.contract = url, contract
        self.headers = {"Content-Type": "application/json", "Accept": "application/json, text/event-stream"}
        response = self._post({"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {
            "protocolVersion": "2025-06-18", "capabilities": {}, "clientInfo": {"name": "measure", "version": "1"}}})[0]
        if response.get("Mcp-Session-Id"):
            self.headers["Mcp-Session-Id"] = response["Mcp-Session-Id"]
        self.headers["MCP-Protocol-Version"] = "2025-06-18"
        self._post({"jsonrpc": "2.0", "method": "notifications/initialized"})

    def _post(self, body):
        request = urllib.request.Request(self.url, json.dumps(body).encode(), self.headers)
        with urllib.request.urlopen(request, timeout=120) as response:
            text, headers = response.read().decode(), response.headers
        for line in text.splitlines():
            if line.startswith("data:"):
                text = line[5:]
        return headers, (json.loads(text) if text.strip() else None)

    def call(self, tool, **arguments):
        _, reply = self._post({"jsonrpc": "2.0", "id": 2, "method": "tools/call",
                               "params": {"name": tool, "arguments": {"contractVersion": self.contract, **arguments}}})
        if "error" in reply:
            raise SystemExit(f"{tool}: {reply['error']}")
        return reply["result"]


def leaves(value, key, sizes):
    if isinstance(value, dict):
        for k, v in value.items():
            leaves(v, k, sizes)
    elif isinstance(value, list) and value and any(isinstance(v, (dict, list)) for v in value):
        for v in value:
            leaves(v, key, sizes)
    else:
        sizes[key] += len(json.dumps(key)) + 1 + len(json.dumps(value, ensure_ascii=False, separators=(",", ":"))) + 1


def measure(result):
    text = "".join(c.get("text", "") for c in result.get("content", []) if c.get("type") == "text")
    try:
        parsed = json.loads(text)
    except ValueError:
        parsed = result.get("structuredContent")
    sizes = collections.Counter()
    leaves(parsed, "(root)", sizes)
    return len(text.encode()), sizes, parsed


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--url", default="http://127.0.0.1:8766/mcp")
    parser.add_argument("--contract", default="read-tools/4")
    parser.add_argument("--tasks", default=str(Path(__file__).resolve().parents[2] / "_bmad-output/implementation-artifacts/verification/4-3-search-comparison-tasks.json"))
    parser.add_argument("--out", required=True)
    args = parser.parse_args()
    client = Client(args.url, args.contract)
    tasks = json.loads(Path(args.tasks).read_text(encoding="utf8"))
    tasks = tasks["tasks"] if isinstance(tasks, dict) else tasks
    calls = [("search_knowledge", t["id"], {"query": t["query"], "mode": "HYBRID", "pageSize": 10}) for t in tasks]
    calls += [("resolve_symbol", name, {"symbol": name}) for name in LARGE_TYPES]
    calls += [("check_symbols", "imports", {"symbols": IMPORTS})]
    calls += [("get_relationships", "TLcyLOSAddOn IN", {"seed": "com.luciad.lucy.addons.tea.lineofsight.TLcyLOSAddOn", "direction": "IN", "pageSize": 20})]
    out, totals = [], {}
    for tool, label, arguments in calls:
        size, sizes, parsed = measure(client.call(tool, **arguments))
        if tool == "resolve_symbol":  # get_record on the resolved type: the record an agent reads in full
            ids = [r["recordId"] for r in (parsed.get("data") or {}).get("records", parsed.get("data", {}).get("matches", []))][:1] \
                if isinstance(parsed.get("data"), dict) else []
            if ids:
                tool, (size, sizes, parsed) = "get_record", measure(client.call("get_record", recordIds=ids))
        hits = [h.get("citations", [{}])[0].get("locator", {}).get("relativePath") for h in (parsed.get("data") or {}).get("hits", [])] \
            if isinstance(parsed.get("data"), dict) else []
        out.append({"tool": tool, "label": label, "bytes": size, "fields": dict(sizes.most_common()), "hitPaths": hits,
                    "hitIds": [h.get("recordId") for h in (parsed.get("data") or {}).get("hits", [])] if isinstance(parsed.get("data"), dict) else []})
        t = totals.setdefault(tool, {"calls": 0, "bytes": 0, "fields": collections.Counter()})
        t["calls"] += 1; t["bytes"] += size; t["fields"].update(sizes)
    for tool, t in totals.items():
        print(f"{tool}: {t['calls']} calls, {t['bytes'] // t['calls']} bytes each on average")
        whole = sum(t["fields"].values())
        for key, value in t["fields"].most_common(12):
            print(f"  {key:22} {100 * value / whole:5.1f}%")
    Path(args.out).write_text(json.dumps({"url": args.url, "contract": args.contract, "calls": out,
                                          "totals": {k: {**v, "fields": dict(v["fields"])} for k, v in totals.items()}}, indent=1), encoding="utf8")


if __name__ == "__main__":
    sys.exit(main())
