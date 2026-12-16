"""The 20 everyday-word queries of the Haiku report ("The general gap"): top hits of a server (Work Item 5.9, parts E and C).
Usage: python everyday.py --url URL --out FILE.json
For the 5 queries whose answer fusion buried, the answer is the record at keyword rank K of the report's table in a keyword
search (the report's first answering record); its hybrid rank (pageSize 50) is saved with the top 10 of every query.
Standard library only; connects to the given server and nothing else."""
import argparse, json, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[5] / "tools" / "compare-search"))
import compare_search

QUERIES = [
    "Lucy let the user click on the map to create a point",
    "in Lucy the user clicks the map and a new object appears there",
    "Lucy add a layer for my own data to the map",
    "Lucy add-on add a layer to the Lightspeed map component",
    "Lucy save my add-on's state when the user saves their session and restore it later",
    "remember what the user set up in my add-on next time Lucy starts from a saved file",
    "Lucy let the user change settings of my layer in a panel",
    "Lucy show a properties dialog for a selected layer",
    "make map labels not overlap each other",
    "hide labels that collide with other labels",
    "let the user measure the distance between two points on the map",
    "show how far apart two clicked locations are",
    "show a popup next to an object on the map with its details",
    "open a small window attached to a map feature",
    "change how an object looks when the mouse is over it",
    "make a feature stand out on hover",
    "show which area of the terrain can be seen from a point",
    "compute what an observer on a hill can see",
    "draw lines of latitude and longitude over the map",
    "show a coordinate graticule on the map",
]
# query number (1-based) -> keyword rank of its answer, for the 5 queries the report shows buried by fusion
BURIED = {1: 12, 2: 3, 4: 10, 8: 4, 19: 1}

ap = argparse.ArgumentParser()
ap.add_argument("--url", required=True)
ap.add_argument("--out", required=True)
args = ap.parse_args()
compare_search.CONTRACT = "read-tools/4"
client = compare_search.Client(args.url)
out = {"url": args.url, "queries": {}}
for number, query in enumerate(QUERIES, 1):
    hybrid, _ = client.call("search_knowledge", query=query, mode="HYBRID", pageSize=50)
    ids = [h["recordId"] for h in hybrid["data"]["hits"]]
    entry = {"query": query, "hybrid": ids}
    if number in BURIED:
        keyword, _ = client.call("search_knowledge", query=query, mode="LEXICAL", pageSize=50)
        answer = keyword["data"]["hits"][BURIED[number] - 1]
        entry["answer"] = {"recordId": answer["recordId"], "symbol": answer.get("symbol"), "title": answer["citations"][0]["locator"]["relativePath"],
                           "keywordRank": BURIED[number], "hybridRank": ids.index(answer["recordId"]) + 1 if answer["recordId"] in ids else None}
    out["queries"][str(number)] = entry
Path(args.out).write_text(json.dumps(out, indent=1), encoding="utf-8")
for number, e in out["queries"].items():
    if "answer" in e: print(number, e["answer"]["title"], "keyword", e["answer"]["keywordRank"], "hybrid", e["answer"]["hybridRank"])
