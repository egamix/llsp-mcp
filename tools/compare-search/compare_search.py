"""Compare keyword-only and hybrid search on committed tasks, through MCP, against a running server.

Usage: python compare_search.py --tasks <tasks.json> --exact <exact-symbols.json> --out <results.json>
           [--url http://127.0.0.1:8770/mcp] [--contract read-tools/5] [--pid <server-pid>] [--rounds 5] [--concurrent 4]

The server answers read-tools/5 only: short record IDs, renamed keys (type, path, recordId), no citations on an API hit
with a symbol, and no matchedBy when it is LEXICAL_AND_VECTOR. The hit reader below puts those back.

Every task runs in both modes with pageSize 10 and no filters, modes alternating, so neither mode gets the
warmer caches. Standard library only; it connects to the given server and nothing else.
"""
import argparse
import concurrent.futures
import json
import math
import subprocess
import threading
import time
import urllib.request
from pathlib import Path

CONTRACT = "read-tools/5"
MODES = ("LEXICAL", "HYBRID")


class Client:
    def __init__(self, url):
        self.url = url
        self.headers = {"Content-Type": "application/json", "Accept": "application/json, text/event-stream"}
        response, _ = self._post({"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {
            "protocolVersion": "2025-06-18", "capabilities": {}, "clientInfo": {"name": "compare-search", "version": "1"}}})
        if response.get("Mcp-Session-Id"):
            self.headers["Mcp-Session-Id"] = response["Mcp-Session-Id"]
        self.headers["MCP-Protocol-Version"] = "2025-06-18"
        self._post({"jsonrpc": "2.0", "method": "notifications/initialized"})

    def _post(self, body):
        request = urllib.request.Request(self.url, json.dumps(body).encode(), self.headers)
        with urllib.request.urlopen(request, timeout=60) as response:
            text = response.read().decode()
            headers = response.headers
        for line in text.splitlines():
            if line.startswith("data:"):
                text = line[5:]
        return headers, json.loads(text) if text.strip() else None

    def call(self, tool, **arguments):
        started = time.perf_counter()
        _, reply = self._post({"jsonrpc": "2.0", "id": 2, "method": "tools/call",
                               "params": {"name": tool, "arguments": {"contractVersion": CONTRACT, **arguments}}})
        millis = (time.perf_counter() - started) * 1000
        if "error" in reply:
            raise SystemExit(f"{tool}: {reply['error']}")
        return reply["result"]["structuredContent"], millis

    def search(self, query, mode, page=10):
        return self.call("search_knowledge", query=query, mode=mode, pageSize=page)


def relevant(path, expected):
    for entry in expected:
        prefix = entry.endswith("/") or "." not in entry.rsplit("/", 1)[-1]
        if path == entry or prefix and path.startswith(entry):
            return True
    return False


def percentile(values, share):
    ordered = sorted(values)
    return ordered[max(0, math.ceil(share * len(ordered)) - 1)]


def api_page(symbol):
    """The page of an API symbol (H2): packages joined by "/", the type and its nested types by ".", then ".html"."""
    parts = symbol.split("#", 1)[0].split(".")
    first = next((i for i, p in enumerate(parts) if p[:1].isupper()), len(parts) - 1)
    return "/".join(parts[:first] + [".".join(parts[first:])]) + ".html"


def citation_paths(hit):
    paths = [c["locator"].get("path", c["locator"].get("relativePath")) for c in hit.get("citations", [])]
    if not paths and hit.get("symbol"):
        paths = [api_page(hit["symbol"])]
    return paths


def judge(response, expected):
    hits = []
    for hit in response["data"]["hits"]:
        paths = citation_paths(hit)
        citations = hit.get("citations") or [{"locator": {}}]
        hits.append({"recordType": hit.get("type", hit.get("recordType")), "matchedBy": hit.get("matchedBy", "LEXICAL_AND_VECTOR"),
                     "path": paths[0], "section": citations[0]["locator"].get("section"), "symbol": hit.get("symbol"),
                     "relevant": any(relevant(p, expected) for p in paths)})
    ranks = [i + 1 for i, hit in enumerate(hits) if hit["relevant"]]
    return {"firstRelevantRank": ranks[0] if ranks else None, "relevantInTop10": len(ranks),
            "truncated": response.get("truncated", False), "hits": hits}


def verdict(lexical, hybrid):
    """HYBRID_BETTER / HYBRID_WORSE only when neither measure disagrees; otherwise MIXED or SAME."""
    a, b = (r["firstRelevantRank"] or 11 for r in (lexical, hybrid))
    rank, count = (a > b) - (a < b), (hybrid["relevantInTop10"] > lexical["relevantInTop10"]) - (
        hybrid["relevantInTop10"] < lexical["relevantInTop10"])
    if rank == count == 0:
        return "SAME"
    if rank * count < 0:
        return "MIXED"
    return "HYBRID_BETTER" if rank + count > 0 else "HYBRID_WORSE"


def run_tasks(client, tasks, rounds):
    results = []
    for task in tasks:
        row = {"id": task["id"], "query": task["query"], "keywordExpectedToWin": task["keywordExpectedToWin"]}
        latency = {mode: [] for mode in MODES}
        for number in range(rounds):
            for mode in MODES if number % 2 == 0 else MODES[::-1]:
                response, millis = client.search(task["query"], mode)
                if response.get("error"):
                    raise SystemExit(f"{task['id']} {mode}: {response['error']}")
                latency[mode].append(millis)
                judged = judge(response, task["expected"])
                if number == 0:
                    row[mode] = judged
                elif [h["path"] for h in judged["hits"]] != [h["path"] for h in row[mode]["hits"]]:
                    raise SystemExit(f"{task['id']} {mode}: results changed between rounds")
        for mode in MODES:
            row[mode]["latencyMillis"] = {"median": round(percentile(latency[mode], .5)), "max": round(max(latency[mode]))}
        row["verdict"] = verdict(row["LEXICAL"], row["HYBRID"])
        results.append(row)
        print(task["id"], row["verdict"], *(f"{m}: rank {row[m]['firstRelevantRank']} of {row[m]['relevantInTop10']} "
              f"{row[m]['latencyMillis']['median']} ms" for m in MODES), sep="  ")
    return results


def run_exact(client, names):
    failures, unresolved = [], []
    for name in names:
        verdicts, _ = client.call("check_symbols", symbols=[name])
        verdict_ = verdicts["data"]["verdicts"][0]
        record = verdict_.get("recordId", verdict_.get("selectedRecordId"))
        if record is None:
            unresolved.append(name)
            continue
        # The default mode, not an explicit one: this is what agents get.
        response, _ = client.call("search_knowledge", query=name)
        hits = response["data"]["hits"] if response.get("data") else []
        first = hits[0] if hits else {"recordId": None, "matchedBy": None}
        matched = first.get("matchedBy", "LEXICAL_AND_VECTOR") if hits else None
        if first["recordId"] != record or matched != "COORDINATE":
            failures.append({"name": name, "expected": record, "first": first["recordId"], "matchedBy": matched,
                             "error": response.get("error")})
    return {"names": len(names), "notOneExactRecord": unresolved, "rankedFirst": len(names) - len(failures) - len(unresolved),
            "failures": failures}


def run_concurrent(url, tasks, threads, rounds, mode):
    work = [(t["query"], mode) for _ in range(rounds) for t in tasks]
    local, errors, lock = threading.local(), [], threading.Lock()

    def one(item):
        if not hasattr(local, "client"):
            local.client = Client(url)
        response, millis = local.client.search(*item)
        if response.get("error"):
            with lock:
                errors.append(response["error"]["code"])
        return millis

    with concurrent.futures.ThreadPoolExecutor(threads) as pool:
        millis = list(pool.map(one, work))
    return {"mode": mode, "requestsAtOnce": threads, "requests": len(millis), "errors": errors,
            "p50Millis": round(percentile(millis, .5)), "p95Millis": round(percentile(millis, .95)), "maxMillis": round(max(millis))}


def memory(pid):
    """Current and peak working set of the server process (Windows)."""
    out = subprocess.run(["powershell", "-NoProfile", "-Command",
                          f"$p=Get-Process -Id {int(pid)}; \"$($p.WorkingSet64) $($p.PeakWorkingSet64) $($p.PrivateMemorySize64)\""],
                         capture_output=True, text=True, check=True).stdout.split()
    return {k: round(int(v) / 2 ** 30, 2) for k, v in zip(("workingSetGiB", "peakWorkingSetGiB", "privateGiB"), out)}


def main():
    global CONTRACT
    parser = argparse.ArgumentParser()
    parser.add_argument("--tasks", required=True)
    parser.add_argument("--exact", required=True)
    parser.add_argument("--out", required=True)
    parser.add_argument("--url", default="http://127.0.0.1:8770/mcp")
    parser.add_argument("--contract", default=CONTRACT)
    parser.add_argument("--pid")
    parser.add_argument("--rounds", type=int, default=5)
    parser.add_argument("--concurrent", type=int, default=4)
    args = parser.parse_args()
    CONTRACT = args.contract
    tasks = json.loads(Path(args.tasks).read_text(encoding="utf-8"))["tasks"]
    exact = json.loads(Path(args.exact).read_text(encoding="utf-8"))["names"]
    client = Client(args.url)
    status = client.call("index_status")[0]["data"]
    if status["vectorSearch"]["state"] != "ACTIVE":
        raise SystemExit(f"vector search is not active: {status['vectorSearch']}")
    client.search("warm up", "HYBRID")
    result = {"build": {k: status[k] for k in ("sdkVersion", "buildId", "mode", "vectorSearch", "coverage")},
              "tasks": run_tasks(client, tasks, args.rounds), "exactSymbols": run_exact(client, exact)}
    result["concurrent"] = [run_concurrent(args.url, tasks, args.concurrent, args.rounds, mode) for mode in MODES]
    if args.pid:
        result["serverMemory"] = memory(args.pid)
    for key in ("exactSymbols", "concurrent", "serverMemory"):
        print(key, json.dumps(result.get(key)))
    Path(args.out).write_text(json.dumps(result, indent=1) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
