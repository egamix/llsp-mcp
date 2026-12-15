"""Replay recorded get_record and check_symbols requests against a server, for Work Item 5.9 (stage 1 checks).

Usage: python replay.py --url http://127.0.0.1:8767/mcp --out <result.json> <transcript.jsonl> [<transcript.jsonl> ...]
       python replay.py --compare <old-result.json> <new-result.json>

A transcript is a Claude Code session file. Every distinct `tool_use` of get_record and check_symbols is sent again
(an id appears on several lines; each call is counted once). Arguments written as JSON strings (`"recordIds":
"[\"a\"]"`) are parsed. Each request runs with every contract version named here, the version always explicit:

  /4         read-tools/4 as recorded
  /5         read-tools/5 with limits.responseBytes 1048576 (the old default)
  /5default  read-tools/5 without limits; get_record follows `continuation` to the end

The result lists, per request and version, the bytes of the text the client reads, the calls a get_record
needed, the largest response, and the (record, section) pairs reached. Standard library only.
"""
import argparse
import json
import sys
import urllib.request
from pathlib import Path

NAMES = ("get_record", "check_symbols")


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


def requests_in(paths):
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
                if part.get("type") == "tool_use" and tool in NAMES and part["id"] not in seen:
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


def run(client, tool, arguments, version):
    arguments = {**arguments, "contractVersion": "read-tools/4" if version == "/4" else "read-tools/5"}
    if version == "/5":
        arguments["limits"] = {**arguments.get("limits", {}), "responseBytes": 1048576}
    first, size = client.call(tool, arguments)
    row = {"bytes": size, "calls": 1, "largest": size, "error": (first.get("error") or {}).get("code")}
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
    return row


def compare(old, new):
    for version in ("/4", "/5", "/5default"):
        for tool in NAMES:
            a = sum(r[version]["bytes"] for r in old["requests"] if r["tool"] == tool and version in r)
            b = sum(r[version]["bytes"] for r in new["requests"] if r["tool"] == tool and version in r)
            if a:
                print(f"{tool:14} {version:10} {a:9} -> {b:9} bytes  {100 * (a - b) / a:5.1f}% smaller")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--url", default="http://127.0.0.1:8767/mcp")
    parser.add_argument("--out")
    parser.add_argument("--compare", action="store_true")
    parser.add_argument("files", nargs="+")
    args = parser.parse_args()
    if args.compare:
        compare(*(json.loads(Path(f).read_text(encoding="utf-8")) for f in args.files))
        return
    client = Client(args.url)
    out = {"url": args.url, "requests": []}
    for tool, arguments in requests_in(args.files):
        row = {"tool": tool, "arguments": arguments}
        for version in ("/4", "/5", "/5default") if tool == "get_record" else ("/4", "/5"):
            row[version] = run(client, tool, arguments, version)
        out["requests"].append(row)
        print(tool, {v: (row[v]["bytes"], row[v]["calls"]) for v in row if v.startswith("/")})
    Path(args.out).write_text(json.dumps(out, indent=1), encoding="utf-8")


if __name__ == "__main__":
    sys.exit(main())
