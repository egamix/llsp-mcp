"""Replay recorded tool requests (all six tools) against a server, for Work Item 5.9 (checks of stages 1 and 2).

Usage: python replay.py --url http://127.0.0.1:8767/mcp --out <result.json> <transcript.jsonl> [<transcript.jsonl> ...]
       python replay.py --compare <old-result.json> <new-result.json>

A transcript is a Claude Code session file. Every distinct `tool_use` of the six tools is sent again
(an id appears on several lines; each call is counted once). `--tools` limits the tools replayed. Arguments written as JSON strings (`"recordIds":
"[\"a\"]"`) are parsed. Each request runs with every contract version named here, the version always explicit:

  /4         read-tools/4 as recorded (earlier result files only: servers since 2026-12-16 answer read-tools/5 only)
  /5         read-tools/5 with limits.responseBytes 1048576 (the old default)
  /5default  read-tools/5 without limits; get_record follows `continuation` to the end

The result lists, per request and version, the bytes of the text the client reads, the calls a get_record
needed, the largest response, the (record, section) pairs reached, and `keys`: the records, verdicts or graph
nodes the answer holds, in order, written so that the two builds can be compared (a key renamed by a later
build reads the same). `--compare old.json new.json` prints the bytes per tool and version and whether the keys
are the same; it exits with 1 when they differ. Standard library only.
"""
import argparse
import json
import sys
import urllib.request
from pathlib import Path

NAMES = ("search_knowledge", "resolve_symbol", "get_record", "get_relationships", "check_symbols", "index_status")


class Client:
    def __init__(self, url):
        self.url = url
        self.headers = {"Content-Type": "application/json", "Accept": "application/json, text/event-stream"}
        response = self._post({"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {
            "protocolVersion": "2025-06-18", "capabilities": {}, "clientInfo": {"name": "replay", "version": "1"}}})[0]
        if response.get("Mcp-Session-Id"):
            self.headers["Mcp-Session-Id"] = response["Mcp-Session-Id"]
        self.headers["MCP-Protocol-Version"] = "2025-06-18"
        self._post({"jsonrpc": "2.0", "method": "notifications/initialized"})

    def _post(self, body):
        request = urllib.request.Request(self.url, json.dumps(body).encode(), self.headers)
        with urllib.request.urlopen(request, timeout=300) as response:
            text, headers = response.read().decode(), response.headers
        for line in text.splitlines():
            if line.startswith("data:"):
                text = line[5:]
        return headers, (json.loads(text) if text.strip() else None)

    def call(self, tool, arguments):
        _, reply = self._post({"jsonrpc": "2.0", "id": 2, "method": "tools/call", "params": {"name": tool, "arguments": arguments}})
        if "error" in reply:
            raise SystemExit(f"{tool}: {reply['error']}")
        result = reply["result"]
        text = "".join(c.get("text", "") for c in result.get("content", []) if c.get("type") == "text")
        return json.loads(text), len(text.encode("utf-8"))


def requests_in(paths, tools=NAMES):
    seen = {}
    for path in paths:
        for line in Path(path).read_text(encoding="utf-8").splitlines():
            try:
                entry = json.loads(line)
            except ValueError:
                continue
            content = (entry.get("message") or {}).get("content")
            if not isinstance(content, list):
                continue
            for part in content:
                tool = part.get("name", "").rsplit("__", 1)[-1]
                if part.get("type") == "tool_use" and tool in tools and part["id"] not in seen:
                    seen[part["id"]] = (tool, normalise(part["input"]))
    return list(seen.values())


def normalise(arguments):
    out = {}
    for key, value in arguments.items():
        if isinstance(value, str) and value[:1] in "[{":
            value = json.loads(value)
        elif value in ("true", "false"):
            value = value == "true"
        out[key] = value
    out.pop("contractVersion", None)
    return out


def sections_of(response):
    pairs = []
    for row in (response.get("data") or {}).get("records", []):
        if row.get("status") == "FOUND":
            ident = row.get("inputRecordId")
            pairs += [(ident[:16], s["id"][:16]) for s in row.get("sections", [])]
    return pairs


def keys_of(tool, response):
    """What the answer holds, in order: the same for read-tools/5 before and after its key renames and cuts."""
    data = response.get("data") or {}
    if response.get("error"):
        return [["error", response["error"].get("code")]]
    if tool == "search_knowledge":
        return [h["recordId"] for h in data.get("hits", [])]
    if tool == "resolve_symbol":
        return [m.get("recordId") for m in data.get("matches", [])]
    if tool == "get_record":
        return [[r.get("inputRecordId"), r.get("status"), [s["id"][:16] for s in r.get("sections", [])]] for r in data.get("records", [])]
    if tool == "get_relationships":
        return [data.get("nodes", []), [e.get("edgeId") for e in data.get("edges", [])]]
    if tool == "check_symbols":
        # EXACT verdicts with a qualifiedName leave out `input` under later builds; the name found is the same.
        return [[v.get("proof"), v.get("selectedRecordId", v.get("recordId")), v.get("qualifiedName") or v.get("input")] for v in data.get("verdicts", [])]
    return [data.get("state"), data.get("mode")]


def run(client, tool, arguments, version):
    arguments = {**arguments, "contractVersion": "read-tools/5"}
    if version == "/5":
        arguments["limits"] = {**arguments.get("limits", {}), "responseBytes": 1048576}
    first, size = client.call(tool, arguments)
    row = {"bytes": size, "calls": 1, "largest": size, "error": (first.get("error") or {}).get("code"), "keys": keys_of(tool, first)}
    if tool != "get_record":
        return row
    reached = sections_of(first)
    response, total = first, size
    while version == "/5default" and response.get("continuation"):
        response, size = client.call(tool, {**arguments, "continuation": response["continuation"]})
        reached += sections_of(response)
        total += size
        row["calls"] += 1
        row["largest"] = max(row["largest"], size)
        if row["calls"] > 200:
            raise SystemExit("continuations do not end")
    row["bytes"] = total if version == "/5default" else size
    row["sections"] = reached
    row["keys"] = [[[r.get("inputRecordId"), r.get("status")] for r in (first.get("data") or {}).get("records", [])], reached]
    return row


def compare(old, new):
    """Bytes per tool and version, and whether the two runs hold the same keys in the same order. Returns 1 when they differ."""
    differ = []
    for version in ("/4", "/5", "/5default"):
        total_a = total_b = 0
        for tool in NAMES:
            a = sum(r[version]["bytes"] for r in old["requests"] if r["tool"] == tool and version in r)
            b = sum(r[version]["bytes"] for r in new["requests"] if r["tool"] == tool and version in r)
            total_a, total_b = total_a + a, total_b + b
            if a:
                print(f"{tool:18} {version:10} {a:9} -> {b:9} bytes  {100 * (a - b) / a:5.1f}% smaller")
        if total_a:
            print(f"{'all tools':18} {version:10} {total_a:9} -> {total_b:9} bytes  {100 * (total_a - total_b) / total_a:5.1f}% smaller")
    same = 0
    for number, (x, y) in enumerate(zip(old["requests"], new["requests"])):
        if (x["tool"], x["arguments"]) != (y["tool"], y["arguments"]):
            raise SystemExit(f"request {number} is not the same request in both runs")
        for version in ("/4", "/5", "/5default"):
            if version in x and version in y and "keys" in x[version] and "keys" in y[version]:
                if x[version]["keys"] == y[version]["keys"]:
                    same += 1
                else:
                    differ.append((number, x["tool"], version))
    if len(old["requests"]) != len(new["requests"]):
        raise SystemExit("the runs have different numbers of requests")
    print(f"keys (hits, records, verdicts, in order): {same} request-versions the same, {len(differ)} differ")
    for number, tool, version in differ:
        print("  differs:", number, tool, version, json.dumps(old["requests"][number]["arguments"])[:100])
    return 1 if differ else 0


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--url", default="http://127.0.0.1:8767/mcp")
    parser.add_argument("--out")
    parser.add_argument("--compare", action="store_true")
    parser.add_argument("--tools", nargs="+", choices=NAMES, default=list(NAMES), help="replay only these tools")
    parser.add_argument("files", nargs="+")
    args = parser.parse_args()
    if args.compare:
        return compare(*(json.loads(Path(f).read_text(encoding="utf-8")) for f in args.files))
    client = Client(args.url)
    out = {"url": args.url, "requests": []}
    for tool, arguments in requests_in(args.files, args.tools):
        row = {"tool": tool, "arguments": arguments}
        for version in ("/5", "/5default") if tool == "get_record" else ("/5",):
            row[version] = run(client, tool, arguments, version)
        out["requests"].append(row)
        print(tool, {v: (row[v]["bytes"], row[v]["calls"]) for v in row if v.startswith("/")})
    Path(args.out).write_text(json.dumps(out, indent=1), encoding="utf-8")


if __name__ == "__main__":
    sys.exit(main())
