"""Compare ideas alone with ideas under topics (Work Item 3.14) on broad and specific questions, through MCP.

Server A serves a build with the ideas only, server B the same ideas plus topics and relations. For each task the
first page (10 hits, hybrid search) is read. An idea counts as found when it is a hit; on B, also when a topic hit
leads down to it through get_relationships (IDEA_NARROWER, recursive), as an agent would follow it.

Usage: python compare_hierarchy.py <tasks.json> <structure.json> <url-a> <package-a> <url-b> <package-b> <out.json>
  package-* is the approved analysis package digest the build compiled; it fixes the explanation record IDs.
"""
import hashlib
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "compare-search"))
from compare_search import Client  # noqa: E402

SDK = "2024.0"


def explanation_id(package, claim):
    md = hashlib.sha256()
    for field in ["explanation/1", "LuciadLightspeed", SDK, package, claim]:
        data = field.encode()
        md.update(str(len(data)).encode() + b":" + data)
    return md.hexdigest()


def run(client, package, task, claims, topics):
    ids = {explanation_id(package, c): c for c in claims}
    response, _ = client.call("search_knowledge", query=task["query"], mode="HYBRID", pageSize=10)
    hits = response["data"]["hits"]
    ranks = {}
    topic_hits = []
    for rank, hit in enumerate(hits, 1):
        claim = ids.get(hit["recordId"])
        if claim:
            ranks.setdefault(claim, rank)
            if claim in topics:
                topic_hits.append((rank, claim, hit["recordId"]))
    reached = set()
    for _, _, record in topic_hits:
        graph, _ = client.call("get_relationships", seed=record, family="CONTEXTUAL", direction="OUT", mode="RECURSIVE",
                               types=["IDEA_NARROWER"], pageSize=50)
        text = json.dumps(graph["data"])
        reached |= {c for r, c in ids.items() if r in text}
    wanted = task["ideas"]
    return {"hits": [ids.get(h["recordId"], h["recordType"]) for h in hits],
            "ideaRanks": {i: ranks.get(i) for i in wanted},
            "foundAsHits": sum(1 for i in wanted if i in ranks),
            "foundWithTopics": sum(1 for i in wanted if i in ranks or i in reached),
            "topicHits": [(r, c) for r, c, _ in topic_hits]}


def main(tasks_file, structure_file, url_a, package_a, url_b, package_b, out):
    tasks = json.loads(Path(tasks_file).read_text(encoding="utf8"))
    structure = json.loads(Path(structure_file).read_text(encoding="utf8"))
    topics = {t["claim"] for t in structure["topics"]}
    claims = topics | {r["claim"] for r in structure["relations"]} | {c for t in structure["topics"] for c in t["children"]}
    a, b = Client(url_a), Client(url_b)
    results = {}
    for kind in ("broad", "specific"):
        rows = []
        for task in tasks[kind]:
            ra, rb = run(a, package_a, task, claims, topics), run(b, package_b, task, claims, topics)
            rows.append({"id": task["id"], "query": task["query"], "ideas": len(task["ideas"]), "ideasOnly": ra, "withTopics": rb})
            print(kind, task["id"], f"ideas {len(task['ideas'])}",
                  f"A hits {ra['foundAsHits']}", f"B hits {rb['foundAsHits']} +topics {rb['foundWithTopics']}",
                  f"B topics {rb['topicHits']}", f"ranks A {list(ra['ideaRanks'].values())} B {list(rb['ideaRanks'].values())}", sep="  ")
        results[kind] = rows
    Path(out).write_text(json.dumps(results, indent=1), encoding="utf8")


if __name__ == "__main__":
    main(*sys.argv[1:])
