"""3.12 test: group article sections, training sections and whole samples two ways.

A (RAPTOR-style): UMAP on the saved vectors, then a Gaussian mixture; a member joins every group whose
probability is at least SOFT.
B (GraphRAG-style): a graph whose edges are vector neighbours plus shared API types from the stored links
(weighted by how rare the type is), split into Louvain communities; a member also joins a second community
that holds at least SECOND of its edge weight.

Inputs come from a published bundle (catalog.sqlite) and the vectors dumped by DumpVectors.java. Nothing is
re-ingested or re-embedded. No topic-specific rule: the topics only choose which groups to show.

Usage: group.py <work-dir> <catalogue.json>  -> <work-dir>/units.json, groups-A.json, groups-B.json
"""
import collections
import json
import math
import sqlite3
import sys
from pathlib import Path

import networkx as nx
import numpy as np
import umap
from sklearn.mixture import GaussianMixture

SEED = 7
K = 10            # vector neighbours per unit in graph B
CLOSE = 95         # a vector edge or vector reason needs cosine above this percentile of random pairs
SOFT = 0.2        # A: probability needed to join a group
SECOND = 0.35     # B: share of edge weight needed to join a second community
RESOLUTION = 4.0  # B: Louvain resolution, chosen so group sizes are like A's
TARGET_SIZE = 20  # A: average group size used to choose the number of groups
MAX_SIZE = 40     # B: a larger community is split again inside itself, keeping the parent as its idea above
SUB_RESOLUTION = 1.0  # B: resolution inside a community being split
# Held-out evaluation material (roadmap): kept out of the test entirely.
HELD_OUT = ("cluster", "expression")


def held_out(text):
    t = text.lower()
    return any(h in t for h in HELD_OUT)


def load_units(work, catalogue):
    db = sqlite3.connect(work / "catalog.sqlite")
    # newline="\n": a stray CR in a label must not split a row and shift labels against vectors.
    meta = [line.rstrip("\n").split("\t") for line in open(work / "passages.tsv", encoding="utf8", newline="\n")]
    vectors = np.fromfile(work / "vectors.f32", dtype="<f4")
    assert vectors.size % len(meta) == 0, "passages.tsv and vectors.f32 are out of step"
    vectors = vectors.reshape(len(meta), -1)
    by_record = collections.defaultdict(list)
    for row, (record, _section, _label) in enumerate(meta):
        by_record[record].append(row)

    records = {r: (t, p, s) for r, t, p, s in db.execute(
        "select record_id, record_type, source_path, source_section from knowledge_records where record_type in ('GUIDE','EXAMPLE')")}
    owner = dict(db.execute("select record_id, type_fqn from records"))
    apis = collections.defaultdict(set)
    for source, target in db.execute(
            "select source_id, target_id from edges where type in ('SEE_ALSO','USES_TYPE','CONSTRUCTS','CALLS')"):
        if source in records and target in owner and owner[target]:
            apis[source].add(owner[target])

    units = []  # id, kind, label, path, rows, apis, records

    def add(kind, label, path, recs):
        rows = [row for r in recs for row in by_record.get(r, [])]
        if not rows or held_out(path + " " + label):
            return
        units.append({"id": f"{kind}:{path}#{label}" if kind != "sample" else f"sample:{label}", "kind": kind,
                      "label": label, "path": path, "rows": rows,
                      "apis": sorted(set().union(*(apis[r] for r in recs))), "records": recs})

    cards = {}
    for record, (rtype, path, section) in records.items():
        if rtype != "GUIDE":
            continue
        if path == "docs/samples.html":
            cards[section] = record
        elif path.endswith(".md"):
            add("training", section or "", path, [record])
        else:
            add("article", section or "", path, [record])

    cat = json.loads(Path(catalogue).read_text(encoding="utf8"))
    files = collections.defaultdict(list)
    for record, (rtype, path, _s) in records.items():
        if rtype == "EXAMPLE":
            files[path].append(record)
    members = collections.defaultdict(list)
    for source in cat["sources"]:
        path = source["path"].removeprefix("src/")
        for group in source["groupIds"]:
            members[group].append(path)
    for group in cat["groups"]:
        if group["kind"] != "APPLICATION":
            continue
        recs = [r for p in members[group["id"]] for r in files.get(p, [])]
        card = [r for name, r in cards.items() if name == group["name"].split(" — ")[-1]]
        add("sample", group["name"], ",".join(sorted(members[group["id"]]))[:300], recs + card)

    centroid = np.stack([vectors[u["rows"]].mean(0) for u in units])
    centroid /= np.linalg.norm(centroid, axis=1, keepdims=True)
    return units, centroid


def method_a(centroid):
    reduced = umap.UMAP(n_neighbors=15, n_components=10, metric="cosine", random_state=SEED).fit_transform(centroid).astype("float64")
    n = max(2, round(len(centroid) / TARGET_SIZE))
    gmm = GaussianMixture(n_components=n, covariance_type="diag", reg_covar=1e-3, random_state=SEED).fit(reduced)
    p = gmm.predict_proba(reduced)
    return [[g for g in np.flatnonzero(row >= SOFT)] or [int(row.argmax())] for row in p], n


def close_threshold(centroid):
    rng = np.random.default_rng(SEED)
    a, b = rng.integers(0, len(centroid), 20000), rng.integers(0, len(centroid), 20000)
    return float(np.percentile((centroid[a] * centroid[b]).sum(1), CLOSE))


def method_b(units, centroid, close):
    g = nx.Graph()
    g.add_nodes_from(range(len(units)))
    sims = centroid @ centroid.T
    np.fill_diagonal(sims, -1)
    for i in range(len(units)):
        for j in np.argsort(-sims[i])[:K]:
            if sims[i, j] >= close:
                g.add_edge(i, int(j), vector=float(sims[i, j]))
    users = collections.defaultdict(list)
    for i, u in enumerate(units):
        for api in u["apis"]:
            users[api].append(i)
    n = len(units)
    for api, us in users.items():
        if len(us) < 2 or len(us) > 0.05 * n:  # types used nearly everywhere say nothing
            continue
        idf = math.log(n / len(us))
        for a in range(len(us)):
            for b in range(a + 1, len(us)):
                e = g.get_edge_data(us[a], us[b]) or {}
                g.add_edge(us[a], us[b], vector=e.get("vector", 0.0), api=e.get("api", 0.0) + idf)
    for _a, _b, e in g.edges(data=True):
        e["weight"] = e.get("vector", 0.0) * 4 + min(e.get("api", 0.0), 8.0) / 2
    communities, parents = split(g, nx.community.louvain_communities(g, weight="weight", resolution=RESOLUTION, seed=SEED))
    primary = {i: c for c, members in enumerate(communities) for i in members}
    # A member alone joins the community it is most strongly tied to, if it has ties.
    for c, members in enumerate(communities):
        if len(members) != 1:
            continue
        (i,) = members
        weight = collections.Counter()
        for j, e in g[i].items():
            if len(communities[primary[j]]) > 1:
                weight[primary[j]] += e["weight"]
        if weight:
            target = weight.most_common(1)[0][0]
            communities[target] = communities[target] | {i}
            communities[c] = set()
            primary[i] = target
    membership = []
    for i in range(len(units)):
        weight = collections.Counter()
        for j, e in g[i].items():
            weight[primary[j]] += e["weight"]
        total = sum(weight.values()) or 1
        groups = [primary[i]] + [c for c, w in weight.items() if c != primary[i] and w / total >= SECOND]
        membership.append(groups)
    return membership, sum(1 for c in communities if c), parents


def split(g, communities):
    """Splits any community over MAX_SIZE inside itself until none is, recording each part's parent."""
    done, parents, queue = [], [], [(set(c), None) for c in communities]
    while queue:
        members, parent = queue.pop()
        parts = []
        if len(members) > MAX_SIZE:
            parts = nx.community.louvain_communities(g.subgraph(members), weight="weight", resolution=SUB_RESOLUTION, seed=SEED)
        if len(parts) > 1:
            label = f"p{len(parents)}"
            parents.append({"id": label, "parent": parent, "size": len(members)})
            queue.extend((set(p), label) for p in parts)
        else:
            done.append(members)
            parents.append({"id": len(done) - 1, "parent": parent, "size": len(members)})
    return done, parents


def describe(units, centroid, membership, count, close):
    groups = collections.defaultdict(list)
    for i, gs in enumerate(membership):
        for c in gs:
            groups[c].append(i)
    common = collections.Counter(api for u in units for api in u["apis"])
    out = []
    for c, members in groups.items():
        centre = centroid[members].mean(0)
        centre /= np.linalg.norm(centre)
        counts = collections.Counter(api for i in members for api in units[i]["apis"] if common[api] <= 0.05 * len(units))
        rows = []
        for i in members:
            cos = float(centroid[i] @ centre)
            others = [j for j in members if j != i]
            near = float((centroid[others] @ centroid[i]).mean()) if others else 0.0
            shared = [api for api in units[i]["apis"] if counts[api] >= 2]
            shared.sort(key=lambda a: (common[a], -counts[a]))  # rarest first: the most telling
            reason = ("both" if near >= close and shared else "vector" if near >= close else "shared API" if shared else "weak")
            rows.append({"unit": i, "kind": units[i]["kind"], "path": units[i]["path"], "label": units[i]["label"],
                         "closeness": round(cos, 3), "meanToOthers": round(near, 3), "sharedApis": shared[:4], "reason": reason})
        rows.sort(key=lambda r: -r["closeness"])
        out.append({"group": int(c), "size": len(members), "kinds": dict(collections.Counter(units[i]["kind"] for i in members)),
                    "topApis": [a for a, n in counts.most_common(6) if n >= 2], "members": rows})
    return {"groups": count, "closeThreshold": round(close, 3), "multiMembers": sum(len(m) > 1 for m in membership), "list": out}


def main():
    work, catalogue = Path(sys.argv[1]), sys.argv[2]
    units, centroid = load_units(work, catalogue)
    print(len(units), collections.Counter(u["kind"] for u in units))
    (work / "units.json").write_text(json.dumps([{k: v for k, v in u.items() if k != "rows"} for u in units]), encoding="utf8")
    close = close_threshold(centroid)
    a, na = method_a(centroid)
    (work / "groups-A.json").write_text(json.dumps(describe(units, centroid, a, na, close)), encoding="utf8")
    b, nb, parents = method_b(units, centroid, close)
    described = describe(units, centroid, b, nb, close)
    tree = {p["id"]: p for p in parents}
    for g in described["list"]:
        chain, node = [], tree.get(g["group"], {}).get("parent")
        while node is not None:
            chain.append(node)
            node = tree[node]["parent"]
        g["parents"] = chain
    described["parents"] = [p for p in parents if isinstance(p["id"], str)]
    (work / "groups-B.json").write_text(json.dumps(described), encoding="utf8")
    print("A", na, "groups; B", nb, "groups")


if __name__ == "__main__":
    main()
