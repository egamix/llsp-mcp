"""Save the hits of every committed query from a running server, and compare two saved lists (Work Item 5.9 gate).

Usage: python hit_lists.py --url http://127.0.0.1:8767/mcp --out <hits.json> [--contract read-tools/5]
       python hit_lists.py --compare <hits-a.json> <hits-b.json>

Runs the 20 search tasks, the 42 name queries and the 130 exact names, each as a default search (no mode, 10 hits),
and saves the record IDs of the hits in order. read-tools/5 gives IDs by their first 16 characters; the comparison
uses that form, so lists saved earlier with full IDs compare ID for ID. Standard library only; it connects to the given server and nothing else.
"""
import argparse
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import compare_search  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
TASKS = ROOT / "_bmad-output/implementation-artifacts/verification/4-3-search-comparison-tasks.json"
NAME_QUERIES = ROOT / "_bmad-output/implementation-artifacts/verification/search-names-in-query-2026-12-14/results.json"
EXACT = Path(__file__).resolve().parent / "exact-symbols.json"


def queries():
    tasks = json.loads(TASKS.read_text(encoding="utf-8"))
    tasks = tasks["tasks"] if isinstance(tasks, dict) else tasks
    out = {f"task:{t['id']}": t["query"] for t in tasks}
    for number, entry in enumerate(json.loads(NAME_QUERIES.read_text(encoding="utf-8"))["nameQueries"]):
        out[f"name-query:{number:02d}"] = entry["query"]
    for name in json.loads(EXACT.read_text(encoding="utf-8"))["names"]:
        out[f"exact:{name}"] = name
    return out


def compare(a, b):
    left, right = a["queries"], b["queries"]
    short = lambda ids: [i[:16] for i in ids or []]
    differ = [k for k in left if short(left[k]) != short(right.get(k))]
    print(f"{len(left)} queries, {len(differ)} differ")
    for key in differ:
        print(" ", key, "\n    A:", [i[:8] for i in left[key]], "\n    B:", [i[:8] for i in right.get(key, [])])
    return 1 if differ or left.keys() != right.keys() else 0


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--url", default="http://127.0.0.1:8767/mcp")
    parser.add_argument("--contract", default="read-tools/5")
    parser.add_argument("--out")
    parser.add_argument("--compare", nargs=2)
    args = parser.parse_args()
    if args.compare:
        return compare(*(json.loads(Path(f).read_text(encoding="utf-8")) for f in args.compare))
    compare_search.CONTRACT = args.contract
    client = compare_search.Client(args.url)
    status = client.call("index_status")[0]["data"]
    result = {"url": args.url, "contract": args.contract, "buildId": status["buildId"], "mode": status["mode"], "queries": {}}
    for label, query in queries().items():
        response, _ = client.call("search_knowledge", query=query, pageSize=10)
        if response.get("error"):
            raise SystemExit(f"{label}: {response['error']}")
        result["queries"][label] = [h["recordId"] for h in response["data"]["hits"]]
    Path(args.out).write_text(json.dumps(result, indent=1), encoding="utf-8")
    print(f"{len(result['queries'])} queries saved to {args.out}")


if __name__ == "__main__":
    sys.exit(main())
