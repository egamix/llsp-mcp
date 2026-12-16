"""Where does the model alone rank each buried answer? (reranker diagnosis, Work Item 5.9)
Usage: <python with torch+transformers> pure_rank.py --model DIR --max-tokens N --url LIVE_URL --out FILE.json
For the 5 buried everyday queries: the fused top 30 (results/none.json, reranker off) plus the answer if it is below 30.
Passages as rerank_trial.py builds them (the hit's matched section; the passage holding the snippet, else the first
three); a record's score is its best passage. Reports the answer's rank by model score alone and the final rank the
server's order rule (1/(60 + fused rank) + 1/(60 + model rank)) gives it."""
import argparse, json, sys
from pathlib import Path
HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[4]
sys.path.insert(0, str(ROOT / "tools" / "compare-search"))
import compare_search
from compare_search import Client
from rerank_trial import passages
import torch
from transformers import AutoModelForSequenceClassification, AutoTokenizer

ap = argparse.ArgumentParser()
ap.add_argument("--model", required=True); ap.add_argument("--max-tokens", type=int, default=512)
ap.add_argument("--url", required=True); ap.add_argument("--out", required=True)
args = ap.parse_args()
compare_search.CONTRACT = "read-tools/4"
client = Client(args.url)
tok = AutoTokenizer.from_pretrained(args.model)
model = AutoModelForSequenceClassification.from_pretrained(args.model).eval()
none = json.loads((HERE / "results" / "none.json").read_text(encoding="utf-8"))["everyday"]
base = json.loads((HERE.parent / "part-e" / "everyday-base.json").read_text(encoding="utf-8"))["queries"]
out = {"model": args.model, "maxTokens": args.max_tokens, "queries": {}}
for number, row in none.items():
    if "answer" not in row: continue
    query, answer = base[number]["query"], row["answer"]["recordId"]
    fused = row["top50"][:30]
    if answer not in fused: fused = fused + [answer]
    response, _ = client.call("search_knowledge", query=query, mode="HYBRID", pageSize=50)
    hits = {h["recordId"]: h for h in response["data"]["hits"]}
    lexical, _ = client.call("search_knowledge", query=query, mode="LEXICAL", pageSize=50)
    for h in lexical["data"]["hits"]: hits.setdefault(h["recordId"], h)
    scores = {}
    for rid in fused:
        hit = hits.get(rid)
        if hit is None: continue
        section = hit["citations"][0]["sectionId"]
        got, _ = client.call("get_record", recordIds=[rid], includeContent=True, sectionIds=[section] if section else [])
        recs = [r for r in (got["data"] or {}).get("records", []) if r.get("status") == "FOUND"]
        texts = [p for s in (recs[0]["sections"] if recs else []) for p in passages(hit["recordType"], s)]
        snippet = (hit.get("snippet") or "").strip()[:80]
        matched = [t for t in texts if snippet and snippet in t]
        texts = matched[:1] or texts[:3] or [snippet or "none"]
        enc = tok([query] * len(texts), texts, padding=True, truncation="only_second", max_length=args.max_tokens, return_tensors="pt")
        with torch.inference_mode():
            logits = model(**enc).logits
        scores[rid] = max(logits[:, 0].tolist())
    ranked = sorted(scores, key=lambda r: -scores[r])
    model_rank = {r: i + 1 for i, r in enumerate(ranked)}
    fused_rank = {r: i + 1 for i, r in enumerate(fused)}
    final = sorted(scores, key=lambda r: -(1 / (60 + fused_rank[r]) + 1 / (60 + model_rank[r])))
    out["queries"][number] = {"query": query, "answer": row["answer"]["title"], "fusedRank": fused_rank[answer],
                              "modelRank": model_rank.get(answer), "finalRank": final.index(answer) + 1 if answer in final else None,
                              "scored": len(scores), "modelTop3": [hits[r]["citations"][0]["locator"]["relativePath"] for r in ranked[:3]]}
    q = out["queries"][number]
    print(number, q["answer"], "fused", q["fusedRank"], "model", q["modelRank"], "final", q["finalRank"], "| model top 3:", q["modelTop3"], flush=True)
Path(args.out).write_text(json.dumps(out, indent=1) + "\n", encoding="utf-8")
