"""Trial: does a cross-encoder reranker improve hybrid search? Offline, against a running server, nothing changed in it.

  collect  python rerank_trial.py collect --url URL --tasks T.json --ideas I.json --package DIGEST --out cand.json
           Reads the first N hybrid hits per query and the text of each hit's matched section (get_record).
  score    <python with torch+transformers> rerank_trial.py score --cand cand.json --model DIR --out scores-X.json
           Scores (query, passage) pairs with the model on CPU and records the time per query.
  report   python rerank_trial.py report --cand cand.json --scores scores-A.json [scores-B.json ...] --out report.json
           Compares the current order with reranked orders on the 20 committed tasks and the idea questions.
  servers  python rerank_trial.py servers --off URL --on URL --tasks T.json --ideas I.json --package DIGEST
               --exact exact-symbols.json --out servers.json [--rounds 3] [--concurrent 4]
           The same queries in the default mode against two servers on the same build, reranker off and on: the
           20 tasks, the idea questions, the exact names (on only), time per query and concurrent clients (on only).

Passages follow the server's embedding text (EmbeddingText): one section, navigation blocks left out, at most
2,000 characters, "title: X | text: Y". When the hit's snippet is found in one passage, that passage is scored;
otherwise the best of the section's first three. Hits matched by exact symbol (matchedBy COORDINATE) stay first.
"""
import argparse
import json
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parent / "idea-groups"))
from compare_search import Client, judge, percentile, relevant, run_exact, verdict  # noqa: E402

PASSAGE_CHARS = 2000
OMITTED = {"specified by", "overrides", "see also", "context"}
NOT_BODY = {"signature", "since", "luciad imports"}
RRF_K = 60


def block_text(block):
    parts = [block.get("text") or ""]
    parts += [i if isinstance(i, str) else json.dumps(i) for i in block.get("items") or []]
    table = block.get("table")
    if table:
        parts += [" | ".join(map(str, row)) for row in (table.get("rows") or [])]
    picture = block.get("picture")
    if picture:
        parts += [picture.get("caption") or "", picture.get("description") or ""]
    return "\n".join(p for p in parts if p).strip()


def passages(record_type, section):
    title = section.get("title") or "none"
    pieces = []
    for block in section.get("blocks") or []:
        label = (block.get("label") or "").lower()
        text = block_text(block)
        if not text:
            continue
        if label in OMITTED and (label != "context" or record_type == "EXAMPLE"):
            continue
        if record_type == "API" and (label.startswith("all ") or label.startswith("direct known ") or label.startswith("enclosing ")):
            continue
        pieces.append(text)
    out, current = [], ""
    for text in pieces:
        while text:
            part, text = text[:PASSAGE_CHARS], text[PASSAGE_CHARS:]
            if current and len(current) + 1 + len(part) > PASSAGE_CHARS:
                out.append(current)
                current = ""
            current = part if not current else current + "\n" + part
    if current:
        out.append(current)
    return [f"title: {title} | text: {p}" for p in out]


def collect(args):
    client = Client(args.url)
    status = client.call("index_status")[0]["data"]
    tasks = json.loads(Path(args.tasks).read_text(encoding="utf-8"))["tasks"]
    ideas = json.loads(Path(args.ideas).read_text(encoding="utf-8"))
    queries = [{"kind": "task", "id": t["id"], "query": t["query"], "expected": t["expected"]} for t in tasks]
    from compare_hierarchy import explanation_id
    for kind in ("specific", "broad"):
        for t in ideas[kind]:
            queries.append({"kind": "idea-" + kind, "id": t["id"], "query": t["query"],
                            "ideas": {explanation_id(args.package, i): i for i in t["ideas"]}})
    sections = {}
    for q in queries:
        response, millis = client.search(q["query"], "HYBRID", page=args.top)
        if response["error"]:
            raise SystemExit(f"{q['id']}: {response['error']}")
        q["searchMillis"] = round(millis)
        q["hits"] = []
        for hit in response["data"]["hits"]:
            citation = hit["citations"][0]
            key = hit["recordId"] + "#" + (citation["sectionId"] or "")
            if key not in sections:
                got, _ = client.call("get_record", recordIds=[hit["recordId"]], includeContent=True,
                                     sectionIds=[citation["sectionId"]] if citation["sectionId"] else [])
                found = [r for r in (got["data"] or {}).get("records", []) if r.get("status") == "FOUND"]
                secs = found[0]["sections"] if found else []
                if hit["recordType"] == "EXPLANATION":
                    secs = [s for s in secs if s.get("id") == "explanation"] or secs
                sections[key] = [p for s in secs for p in passages(hit["recordType"], s)]
            texts = sections[key]
            snippet = (hit.get("snippet") or "").strip()[:80]
            matched = [i for i, t in enumerate(texts) if snippet and snippet in t]
            q["hits"].append({"recordId": hit["recordId"], "recordType": hit["recordType"], "matchedBy": hit["matchedBy"],
                              "paths": [c["locator"]["relativePath"] for c in hit["citations"]],
                              "passages": [texts[matched[0]]] if matched else texts[:3] or [snippet or "none"]})
        print(q["kind"], q["id"], len(q["hits"]), "hits", f"{millis:.0f} ms", flush=True)
    out = {"build": status["buildId"], "top": args.top, "queries": queries}
    Path(args.out).write_text(json.dumps(out, indent=1) + "\n", encoding="utf-8")


def score(args):
    import torch
    from transformers import AutoModelForSequenceClassification, AutoTokenizer
    torch.set_num_threads(args.threads)
    tokenizer = AutoTokenizer.from_pretrained(args.model)
    model = AutoModelForSequenceClassification.from_pretrained(args.model).eval()
    cand = json.loads(Path(args.cand).read_text(encoding="utf-8"))
    result = {"model": args.model, "threads": args.threads, "maxTokens": args.max_tokens, "queries": {}}
    for q in cand["queries"]:
        pairs, owner = [], []
        for i, hit in enumerate(q["hits"][:args.window]):
            for text in hit["passages"]:
                pairs.append((q["query"], text))
                owner.append(i)
        started = time.perf_counter()
        scores = []
        with torch.inference_mode():
            for start in range(0, len(pairs), args.batch):
                batch = pairs[start:start + args.batch]
                enc = tokenizer([a for a, _ in batch], [b for _, b in batch], padding=True, truncation="only_second",
                                max_length=args.max_tokens, return_tensors="pt")
                logits = model(**enc).logits
                scores += (logits[:, 0] if logits.shape[1] == 1 else logits[:, -1]).tolist()
        millis = (time.perf_counter() - started) * 1000
        best = {}
        for i, s in zip(owner, scores):
            best[i] = max(best.get(i, float("-inf")), s)
        result["queries"][q["kind"] + ":" + q["id"]] = {"scores": [best[i] for i in sorted(best)], "pairs": len(pairs),
                                                       "millis": round(millis)}
        print(q["id"], len(pairs), "pairs", f"{millis:.0f} ms", flush=True)
    Path(args.out).write_text(json.dumps(result, indent=1) + "\n", encoding="utf-8")


def orders(hits, scores, window):
    """Current order, pure rerank, and fusion of the two ranks; exact-symbol hits stay first in every order."""
    n = min(window, len(scores))
    pinned = [i for i in range(n) if hits[i]["matchedBy"] == "COORDINATE"]
    rest = [i for i in range(n) if i not in pinned]
    by_score = sorted(rest, key=lambda i: -scores[i])
    rerank_rank = {i: r for r, i in enumerate(by_score)}
    fused = sorted(rest, key=lambda i: -(1 / (RRF_K + rest.index(i)) + 1 / (RRF_K + rerank_rank[i])))
    tail = list(range(n, len(hits)))
    return {"current": list(range(len(hits))), "rerank": pinned + by_score + tail, "fused": pinned + fused + tail}


def judge_task(q, order):
    ranks = [r + 1 for r, i in enumerate(order[:10]) if any(relevant(p, q["expected"]) for p in q["hits"][i]["paths"])]
    return {"firstRelevantRank": ranks[0] if ranks else None, "relevantInTop10": len(ranks)}


def judge_ideas(q, order):
    ranks = {}
    for r, i in enumerate(order[:10]):
        name = q["ideas"].get(q["hits"][i]["recordId"])
        if name:
            ranks.setdefault(name, r + 1)
    return {"found": len(ranks), "wanted": len(q["ideas"]), "first": sum(1 for v in ranks.values() if v == 1),
            "ranks": [ranks.get(n) for n in q["ideas"].values()]}


def report(args):
    cand = json.loads(Path(args.cand).read_text(encoding="utf-8"))
    out = {"build": cand["build"], "window": args.window, "models": {}}
    for path in args.scores:
        scored = json.loads(Path(path).read_text(encoding="utf-8"))
        name = Path(scored["model"]).name
        rows, summary = [], {}
        millis = [v["millis"] for v in scored["queries"].values()]
        for q in cand["queries"]:
            s = scored["queries"][q["kind"] + ":" + q["id"]]["scores"]
            row = {"kind": q["kind"], "id": q["id"], "query": q["query"]}
            for variant, order in orders(q["hits"], s, args.window).items():
                row[variant] = judge_task(q, order) if q["kind"] == "task" else judge_ideas(q, order)
            if q["kind"] == "task":
                for variant in ("rerank", "fused"):
                    v = verdict(row["current"], row[variant]).replace("HYBRID", "RERANK")
                    row[variant]["verdict"] = v
                    summary.setdefault(variant, {}).setdefault(v, 0)
                    summary[variant][v] += 1
            rows.append(row)
        ideas = {variant: {k: sum(r[variant][k] for r in rows if r["kind"].startswith("idea")) for k in ("found", "wanted", "first")}
                 for variant in ("current", "rerank", "fused")}
        tasks = {variant: {"withRelevantInTop10": sum(1 for r in rows if r["kind"] == "task" and r[variant]["firstRelevantRank"]),
                           "relevantInTop10": sum(r[variant]["relevantInTop10"] for r in rows if r["kind"] == "task"),
                           "firstRelevantAt1": sum(1 for r in rows if r["kind"] == "task" and r[variant]["firstRelevantRank"] == 1)}
                 for variant in ("current", "rerank", "fused")}
        out["models"][name] = {"taskVerdicts": summary, "tasks": tasks, "ideas": ideas,
                               "millisPerQuery": {"median": sorted(millis)[len(millis) // 2], "max": max(millis)},
                               "threads": scored["threads"], "rows": rows}
        print(name, json.dumps({"verdicts": summary, "tasks": tasks, "ideas": ideas,
                                "millis": out["models"][name]["millisPerQuery"]}))
    Path(args.out).write_text(json.dumps(out, indent=1) + "\n", encoding="utf-8")


def query_list(args):
    tasks = json.loads(Path(args.tasks).read_text(encoding="utf-8"))["tasks"]
    ideas = json.loads(Path(args.ideas).read_text(encoding="utf-8"))
    queries = [{"kind": "task", "id": t["id"], "query": t["query"], "expected": t["expected"]} for t in tasks]
    from compare_hierarchy import explanation_id
    for kind in ("specific", "broad"):
        for t in ideas[kind]:
            queries.append({"kind": "idea-" + kind, "id": t["id"], "query": t["query"],
                            "ideas": {explanation_id(args.package, i): i for i in t["ideas"]}})
    return queries


def idea_ranks(response, ideas):
    ranks = {}
    for r, hit in enumerate(response["data"]["hits"][:10]):
        name = ideas.get(hit["recordId"])
        if name:
            ranks.setdefault(name, r + 1)
    return ranks


def servers(args):
    """Reranker off against on, through MCP. Both servers must serve the same build."""
    clients = {"off": Client(args.off), "on": Client(args.on)}
    status = {name: c.call("index_status")[0]["data"] for name, c in clients.items()}
    if status["off"]["buildId"] != status["on"]["buildId"]:
        raise SystemExit("the two servers serve different builds")
    for name, c in clients.items():
        if status[name]["vectorSearch"]["state"] != "ACTIVE":
            raise SystemExit(f"{name}: vector search is not active")
        c.call("search_knowledge", query="warm up")
    rows = []
    for q in query_list(args):
        results, latency = {}, {"off": [], "on": []}
        for number in range(args.rounds):
            for name in ("off", "on") if number % 2 == 0 else ("on", "off"):
                # The default mode, as agents call it: HYBRID on this contract.
                response, millis = clients[name].call("search_knowledge", query=q["query"], pageSize=10)
                if response["error"]:
                    raise SystemExit(f"{q['id']} {name}: {response['error']}")
                latency[name].append(millis)
                ids = [h["recordId"] for h in response["data"]["hits"]]
                if number == 0:
                    results[name] = (response, ids)
                elif ids != results[name][1]:
                    raise SystemExit(f"{q['id']} {name}: results changed between rounds")
        row = {"kind": q["kind"], "id": q["id"], "query": q["query"],
               "millis": {n: round(percentile(v, .5)) for n, v in latency.items()}}
        row["addedMillis"] = row["millis"]["on"] - row["millis"]["off"]
        if q["kind"] == "task":
            for name in ("off", "on"):
                judged = judge(results[name][0], q["expected"])
                row[name] = {k: judged[k] for k in ("firstRelevantRank", "relevantInTop10")}
            row["verdict"] = verdict(row["off"], row["on"]).replace("HYBRID", "RERANK")
        else:
            for name in ("off", "on"):
                ranks = idea_ranks(results[name][0], q["ideas"])
                row[name] = {"found": len(ranks), "wanted": len(q["ideas"]), "first": sum(1 for v in ranks.values() if v == 1),
                             "ranks": ranks}
            row["lost"] = sorted(set(row["off"]["ranks"]) - set(row["on"]["ranks"]))
        row["onIds"] = results["on"][1]
        rows.append(row)
        print(q["kind"], q["id"], row["verdict"] if q["kind"] == "task" else f"ideas {row['off']['found']} -> {row['on']['found']}",
              f"off {row['millis']['off']} ms, on {row['millis']['on']} ms", flush=True)
    tasks = [r for r in rows if r["kind"] == "task"]
    ideas = [r for r in rows if r["kind"] != "task"]
    verdicts = {}
    for r in tasks:
        verdicts[r["verdict"]] = verdicts.get(r["verdict"], 0) + 1
    added = [r["addedMillis"] for r in rows]
    summary = {
        "build": status["on"]["buildId"],
        "taskVerdicts": verdicts,
        "tasks": {n: {"withRelevantInTop10": sum(1 for r in tasks if r[n]["firstRelevantRank"]),
                      "relevantInTop10": sum(r[n]["relevantInTop10"] for r in tasks),
                      "firstRelevantAt1": sum(1 for r in tasks if r[n]["firstRelevantRank"] == 1)} for n in ("off", "on")},
        "ideas": {n: {k: sum(r[n][k] for r in ideas) for k in ("found", "wanted", "first")} for n in ("off", "on")},
        "ideasLost": {r["id"]: r["lost"] for r in ideas if r["lost"]},
        "addedMillisPerQuery": {"median": percentile(added, .5), "max": max(added)},
        "millisPerQuery": {n: {"median": percentile([r["millis"][n] for r in rows], .5), "max": max(r["millis"][n] for r in rows)}
                           for n in ("off", "on")},
    }
    exact = json.loads(Path(args.exact).read_text(encoding="utf-8"))["names"]
    summary["exactSymbols"] = run_exact(clients["on"], exact)
    summary["concurrent"] = concurrent_check(args.on, rows, args.concurrent)
    print(json.dumps(summary, indent=1))
    Path(args.out).write_text(json.dumps({"summary": summary, "rows": rows}, indent=1) + "\n", encoding="utf-8")


def concurrent_check(url, rows, threads):
    """Every query from several clients at once; each must return what the serial run returned."""
    import concurrent.futures
    import threading
    local = threading.local()

    def one(row):
        if not hasattr(local, "client"):
            local.client = Client(url)
        response, millis = local.client.call("search_knowledge", query=row["query"], pageSize=10)
        ids = [h["recordId"] for h in response["data"]["hits"]] if not response["error"] else None
        return ids == row["onIds"], millis

    with concurrent.futures.ThreadPoolExecutor(threads) as pool:
        done = list(pool.map(one, rows * threads))
    millis = [m for _, m in done]
    return {"clients": threads, "requests": len(done), "differentFromSerial": sum(1 for same, _ in done if not same),
            "p50Millis": round(percentile(millis, .5)), "maxMillis": round(max(millis))}


def main():
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest="command", required=True)
    c = sub.add_parser("collect")
    c.add_argument("--url", default="http://127.0.0.1:8766/mcp")
    c.add_argument("--tasks", required=True)
    c.add_argument("--ideas", required=True)
    c.add_argument("--package", required=True)
    c.add_argument("--top", type=int, default=50)
    c.add_argument("--out", required=True)
    s = sub.add_parser("score")
    s.add_argument("--cand", required=True)
    s.add_argument("--model", required=True)
    s.add_argument("--window", type=int, default=30)
    s.add_argument("--batch", type=int, default=16)
    s.add_argument("--threads", type=int, default=8)
    s.add_argument("--max-tokens", type=int, default=512)
    s.add_argument("--out", required=True)
    r = sub.add_parser("report")
    r.add_argument("--cand", required=True)
    r.add_argument("--scores", nargs="+", required=True)
    r.add_argument("--window", type=int, default=30)
    r.add_argument("--out", required=True)
    v = sub.add_parser("servers")
    v.add_argument("--off", default="http://127.0.0.1:8766/mcp")
    v.add_argument("--on", default="http://127.0.0.1:8777/mcp")
    v.add_argument("--tasks", required=True)
    v.add_argument("--ideas", required=True)
    v.add_argument("--package", required=True)
    v.add_argument("--exact", required=True)
    v.add_argument("--rounds", type=int, default=3)
    v.add_argument("--concurrent", type=int, default=4)
    v.add_argument("--out", required=True)
    args = parser.parse_args()
    {"collect": collect, "score": score, "report": report, "servers": servers}[args.command](args)


if __name__ == "__main__":
    main()
