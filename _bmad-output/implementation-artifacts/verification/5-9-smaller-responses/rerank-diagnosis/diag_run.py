"""Reranker diagnosis (Work Item 5.9, after part E missed its target): one server configuration, measured.
Usage: python diag_run.py --url URL --label LABEL --out FILE.json [--rounds 3]
- The 20 everyday-word queries of part E: hybrid top 50 record IDs; for the 5 buried answers (record IDs from
  ../part-e/everyday-base.json) their hybrid rank.
- The 20 search tasks (verification/4-3-search-comparison-tasks.json): first relevant rank and relevant hits in the top 10.
- Time per query, one client, every query ROUNDS times: median and 95th percentile.
Standard library only; read-tools/4; connects to the given server and nothing else."""
import argparse, json, statistics, sys, time
from pathlib import Path
HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[4]
sys.path.insert(0, str(ROOT / "tools" / "compare-search"))
import compare_search
from compare_search import Client, judge, percentile

ap = argparse.ArgumentParser()
ap.add_argument("--url", required=True); ap.add_argument("--label", required=True); ap.add_argument("--out", required=True)
ap.add_argument("--rounds", type=int, default=3)
args = ap.parse_args()
compare_search.CONTRACT = "read-tools/4"
client = Client(args.url)
base = json.loads((HERE.parent / "part-e" / "everyday-base.json").read_text(encoding="utf-8"))["queries"]
tasks = json.loads((ROOT / "_bmad-output/implementation-artifacts/verification/4-3-search-comparison-tasks.json").read_text(encoding="utf-8"))["tasks"]
out = {"label": args.label, "everyday": {}, "tasks": {}, "millis": []}
for number, entry in base.items():
    response, _ = client.call("search_knowledge", query=entry["query"], mode="HYBRID", pageSize=50)
    if response["error"]: raise SystemExit(f"everyday {number}: {response['error']}")
    ids = [h["recordId"] for h in response["data"]["hits"]]
    row = {"top10": ids[:10], "top50": ids}
    if "answer" in entry:
        a = entry["answer"]["recordId"]
        row["answer"] = {"recordId": a, "title": entry["answer"]["title"], "keywordRank": entry["answer"]["keywordRank"],
                         "hybridRank": ids.index(a) + 1 if a in ids else None}
    out["everyday"][number] = row
for t in tasks:
    response, _ = client.call("search_knowledge", query=t["query"], mode="HYBRID", pageSize=10)
    if response["error"]: raise SystemExit(f"task {t['id']}: {response['error']}")
    j = judge(response, t["expected"])
    out["tasks"][t["id"]] = {"firstRelevantRank": j["firstRelevantRank"], "relevantInTop10": j["relevantInTop10"]}
queries = [e["query"] for e in base.values()] + [t["query"] for t in tasks]
for _ in range(args.rounds):
    for q in queries:
        started = time.perf_counter()
        client.call("search_knowledge", query=q, mode="HYBRID", pageSize=10)
        out["millis"].append(round((time.perf_counter() - started) * 1000))
m = out["millis"]
out["summary"] = {"buriedRanks": {n: r["answer"]["hybridRank"] for n, r in out["everyday"].items() if "answer" in r},
                  "tasksRelevantInTop10": sum(r["relevantInTop10"] for r in out["tasks"].values()),
                  "tasksFirstRelevantMean": round(statistics.mean(r["firstRelevantRank"] or 11 for r in out["tasks"].values()), 2),
                  "medianMillis": statistics.median(m), "p95Millis": percentile(m, 0.95)}
Path(args.out).write_text(json.dumps(out, indent=1) + "\n", encoding="utf-8")
print(args.label, json.dumps(out["summary"]))
