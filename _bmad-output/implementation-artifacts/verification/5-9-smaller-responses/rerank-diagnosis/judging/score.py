"""Score the 12 reranker runs on the re-judged everyday queries (reranker diagnosis, Work Item 5.9).
Usage: python score.py [--settled settled.json]
Reads judgments-{A,B}-{1,2}.json. Agreement: exact share and quadratic-weighted Cohen's kappa. Final grade: the
judges' grade when they agree, the lower one when they differ by 1, the settled grade (settled.json, pair -> grade)
when they differ by 2 (listed and left out until settled). Per run over the 20 queries: nDCG@10 (gain 2^g - 1, ideal
from every judged record of the query), relevant records in the top 10 (grade >= 1 and grade 2), reciprocal rank of
the first grade-2 record. Paired bootstrap over queries (10,000 resamples, seed 16): mean difference against the live
run (minilm-256) and E against no E, with 95% intervals. Writes scores.json."""
import argparse, glob, json, math, random
from pathlib import Path
HERE = Path(__file__).resolve().parent
ap = argparse.ArgumentParser(); ap.add_argument("--settled"); args = ap.parse_args()
key = json.loads((HERE.parent / "pool-key.json").read_text(encoding="utf-8")) if (HERE.parent / "pool-key.json").exists() else json.loads((HERE / "pool-key.json").read_text(encoding="utf-8"))
def load(j): return {x["pair"]: x["grade"] for b in (1, 2) for x in json.loads((HERE / f"judgments-{j}-{b}.json").read_text(encoding="utf-8"))}
A, B = load("A"), load("B")
assert set(A) == set(B) == set(key), "judgments do not cover the pool"
settled = json.loads(Path(args.settled).read_text(encoding="utf-8")) if args.settled else {}
pairs = sorted(key)
agree = sum(A[p] == B[p] for p in pairs) / len(pairs)
# quadratic-weighted kappa
cats = [0, 1, 2]; n = len(pairs)
obs = {(a, b): 0 for a in cats for b in cats}
for p in pairs: obs[(A[p], B[p])] += 1
ra = {c: sum(A[p] == c for p in pairs) for c in cats}; rb = {c: sum(B[p] == c for p in pairs) for c in cats}
w = lambda a, b: (a - b) ** 2 / 4
kappa = 1 - sum(w(a, b) * obs[(a, b)] for a in cats for b in cats) / sum(w(a, b) * ra[a] * rb[b] / n for a in cats for b in cats)
grade, open_ = {}, []
for p in pairs:
    if A[p] == B[p]: grade[p] = A[p]
    elif abs(A[p] - B[p]) == 1: grade[p] = min(A[p], B[p])
    elif p in settled: grade[p] = settled[p]
    else: open_.append(p)
qrels = {}
for p, g in grade.items(): qrels.setdefault(p[1:].split("-")[0], {})[key[p]] = g
def metrics(top10, rel):
    gains = [2 ** rel.get(r, 0) - 1 for r in top10]
    dcg = sum(g / math.log2(i + 2) for i, g in enumerate(gains))
    ideal = sorted((2 ** g - 1 for g in rel.values()), reverse=True)[:10]
    idcg = sum(g / math.log2(i + 2) for i, g in enumerate(ideal))
    first2 = next((i + 1 for i, r in enumerate(top10) if rel.get(r, 0) == 2), None)
    return {"ndcg": dcg / idcg if idcg else 0.0, "rel1": sum(rel.get(r, 0) >= 1 for r in top10),
            "rel2": sum(rel.get(r, 0) == 2 for r in top10), "rr2": 1 / first2 if first2 else 0.0}
runs = {}
for p in sorted(glob.glob(str(HERE.parent / "results" / "*.json"))):
    name = Path(p).stem
    if name.startswith("pure"): continue
    every = json.load(open(p, encoding="utf-8"))["everyday"]
    runs[name] = {n: metrics(r["top10"], qrels.get(n, {})) for n, r in every.items()}
def mean(run, m): return sum(v[m] for v in run.values()) / len(run)
def boot(x, y, m, reps=10000):
    qs = sorted(x); d = [x[q][m] - y[q][m] for q in qs]; rng = random.Random(16)
    means = sorted(sum(d[rng.randrange(len(d))] for _ in d) / len(d) for _ in range(reps))
    return {"diff": sum(d) / len(d), "low": means[int(0.025 * reps)], "high": means[int(0.975 * reps) - 1],
            "better": sum(v > 0 for v in d), "worse": sum(v < 0 for v in d)}
M = ["ndcg", "rel1", "rel2", "rr2"]
out = {"pairs": n, "agreement": round(agree, 3), "kappa": round(kappa, 3), "open": open_,
       "gradeCounts": {c: sum(g == c for g in grade.values()) for c in cats},
       "runs": {r: {m: round(mean(v, m), 3) for m in M} for r, v in runs.items()}, "vsLive": {}, "eVsNoE": {}}
for r in runs:
    if r != "minilm-256": out["vsLive"][r] = {m: {k: round(v, 3) if isinstance(v, float) else v for k, v in boot(runs[r], runs["minilm-256"], m).items()} for m in ("ndcg", "rel2")}
for r in runs:
    if r.endswith("-E") and r[:-2] in runs:
        out["eVsNoE"][r[:-2]] = {m: {k: round(v, 3) if isinstance(v, float) else v for k, v in boot(runs[r], runs[r[:-2]], m).items()} for m in ("ndcg", "rel2")}
(HERE / "scores.json").write_text(json.dumps(out, indent=1) + "\n", encoding="utf-8")
print(f"pairs {n}  exact agreement {agree:.1%}  weighted kappa {kappa:.2f}  grades {out['gradeCounts']}  open {len(open_)}")
print(f"{'run':14} {'nDCG@10':>8} {'rel>=1':>7} {'rel=2':>6} {'RR(2)':>6}")
for r, v in sorted(out["runs"].items(), key=lambda x: -x[1]["ndcg"]): print(f"{r:14} {v['ndcg']:>8} {v['rel1']:>7} {v['rel2']:>6} {v['rr2']:>6}")
print("E against no E (nDCG@10 diff, 95% interval, queries better/worse):")
for r, v in out["eVsNoE"].items(): print(f"  {r:12} {v['ndcg']['diff']:+.3f} [{v['ndcg']['low']:+.3f}, {v['ndcg']['high']:+.3f}]  {v['ndcg']['better']}/{v['ndcg']['worse']}")
print("Against live minilm-256 (nDCG@10):")
for r, v in out["vsLive"].items(): print(f"  {r:14} {v['ndcg']['diff']:+.3f} [{v['ndcg']['low']:+.3f}, {v['ndcg']['high']:+.3f}]  {v['ndcg']['better']}/{v['ndcg']['worse']}")
