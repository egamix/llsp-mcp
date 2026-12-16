"""Pool for re-judging the 20 everyday queries (reranker diagnosis, Work Item 5.9).
Usage: python pool.py --url LIVE_URL
Pairs = the union of every run's top 10 (../results/*.json). For each pair: record type, path, symbol, and up to 1,200
characters of the section the hit cites for this query (from a live hybrid or keyword search), else the first section.
Pairs are shuffled within each query (seed 16) and carry no run label, so judges cannot tell which run ranked them.
Writes pool.json (for judges: pair id, query, record text) and pool-key.json (pair id -> record ID)."""
import argparse, glob, json, random, sys
from pathlib import Path
HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[5]
sys.path.insert(0, str(ROOT / "tools" / "compare-search"))
import compare_search
from compare_search import Client
from rerank_trial import block_text

ap = argparse.ArgumentParser(); ap.add_argument("--url", required=True); args = ap.parse_args()
compare_search.CONTRACT = "read-tools/4"
client = Client(args.url)
base = json.loads((HERE.parents[1] / "part-e" / "everyday-base.json").read_text(encoding="utf-8"))["queries"]
pool = {}
for p in sorted(glob.glob(str(HERE.parent / "results" / "*.json"))):
    if "pure" in p: continue
    for n, r in json.load(open(p, encoding="utf-8"))["everyday"].items():
        pool.setdefault(n, [])
        for rid in r["top10"]:
            if rid not in pool[n]: pool[n].append(rid)
rng = random.Random(16)
pairs, key = [], {}
for n in sorted(pool, key=int):
    query = base[n]["query"]
    hits = {}
    for mode in ("HYBRID", "LEXICAL"):
        resp, _ = client.call("search_knowledge", query=query, mode=mode, pageSize=50)
        for h in resp["data"]["hits"]: hits.setdefault(h["recordId"], h)
    ids = pool[n][:]; rng.shuffle(ids)
    for i, rid in enumerate(ids):
        hit = hits.get(rid)
        section = hit["citations"][0]["sectionId"] if hit else None
        got, _ = client.call("get_record", recordIds=[rid], includeContent=True, sectionIds=[section] if section else [])
        rec = [r for r in (got["data"] or {}).get("records", []) if r.get("status") == "FOUND"][0]
        secs = rec.get("sections") or []
        sec = secs[0] if secs else {}
        text = "\n".join(t for t in (block_text(b) for b in sec.get("blocks") or []) if t)
        meta = rec.get("record") or {}
        cit = (meta.get("citations") or [{}])[0].get("locator", {})
        pid = f"q{n}-{i + 1:02d}"
        pairs.append({"pair": pid, "query": query, "recordType": meta.get("recordType"), "path": cit.get("relativePath"),
                      "symbol": meta.get("symbol"), "section": cit.get("section") or sec.get("title"), "text": text[:1200]})
        key[pid] = rid
    print(n, len(ids), flush=True)
(HERE / "pool.json").write_text(json.dumps(pairs, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
(HERE / "pool-key.json").write_text(json.dumps(key, indent=1) + "\n", encoding="utf-8")
print("pairs", len(pairs))
