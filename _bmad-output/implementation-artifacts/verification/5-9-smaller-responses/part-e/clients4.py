"""Latency of the default search from 4 clients at once: median and 95th percentile per server (Work Item 5.9, part E)."""
import concurrent.futures, json, sys, threading, math
from pathlib import Path
sys.path.insert(0, "tools/compare-search")
import compare_search
compare_search.CONTRACT = "read-tools/4"
rows = json.load(open(sys.argv[2], encoding="utf-8"))["rows"]
local = threading.local()
def one(row):
    if not hasattr(local, "c"): local.c = compare_search.Client(sys.argv[1])
    return local.c.call("search_knowledge", query=row["query"], pageSize=10)[1]
with concurrent.futures.ThreadPoolExecutor(4) as pool: ms = sorted(pool.map(one, rows * 4))
p = lambda s: ms[max(0, math.ceil(s * len(ms)) - 1)]
print(json.dumps({"url": sys.argv[1], "requests": len(ms), "p50": round(p(.5)), "p95": round(p(.95)), "max": round(ms[-1])}))
