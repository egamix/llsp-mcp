"""3.12: group article sections, training sections, whole samples and pictures.

A (RAPTOR-style): UMAP on the saved vectors, then a Gaussian mixture; a member joins every group whose
probability is at least SOFT.
B (GraphRAG-style): a graph whose edges are vector neighbours plus shared API types from the stored links
(weighted by how rare the type is), split into Louvain communities; a member also joins a second community
that holds at least SECOND of its edge weight.

The owner chose B on 2026-12-04; A runs only with --with-a.

Pictures (2026-12-09) do not shape the communities. Each picture joins the groups of the sections and samples
that show it, and any group that holds at least SECOND of its API ties. Its API types are the class names in
its written description that are Javadoc types, plus the type of a Javadoc page that shows it. Names that are
not Javadoc types are dropped.

General rules from the second run, all from stored structure, none per topic:
- Sections of one article page are tied to each other (training decks are not: a deck is one file for many ideas).
- A unit whose passages are mostly code has no vector ties (code listings were grouping by page shape); if its
  page has other sections it is tied only to them, since its API types are mostly set-up code.
- A guide section that names a sample's package or file in its text is tied to that sample, if the name fits
  at most NAMED_MAX samples (a shared helper class says nothing).
- API ties between a sample and a section count double (sample code vectors sit far from the prose about them).

Inputs come from a published bundle (catalog.sqlite), the vectors dumped by DumpVectors.java, the bundle's
picture vector cache and the picture descriptions. Nothing is re-ingested or re-embedded. No topic-specific
rule: the topics only choose which groups to show.

Usage: group.py <work-dir> <catalogue.json> <picture-cache-dir> <descriptions-dir> [--with-a]
  -> <work-dir>/units.json, pictures.json, groups-B.json (and groups-A.json)
"""
import collections
import hashlib
import json
import math
import re
import sqlite3
import sys
from pathlib import Path

import networkx as nx
import numpy as np

SEED = 7
K = 10            # vector neighbours per unit in graph B
CLOSE = 95         # a vector edge or vector reason needs cosine above this percentile of random pairs
SOFT = 0.2        # A: probability needed to join a group
SECOND = 0.35     # B: share of edge weight needed to join a second community
RESOLUTION = 4.0  # B: Louvain resolution, chosen so group sizes are like A's
TARGET_SIZE = 20  # A: average group size used to choose the number of groups
MAX_SIZE = 40     # B: a larger community is split again inside itself, keeping the parent as its idea above
SUB_RESOLUTION = 1.0  # B: resolution inside a community being split
CODE_SHARE = 0.6  # a unit with at least this share of passages labelled "code ..." links by API types only
SAMPLE_TIE = 2.0  # weight factor for an API tie between a sample and an article or training section
NAMED_MAX = 3     # a sample name in guide text ties to at most this many samples, else it is ignored
SAMPLE_NAME = re.compile(rb"samples[./](?:[a-z0-9_]+[./]){1,6}[A-Za-z0-9_]+")
# A picture is stored as length-prefixed strings: path, sha256 (64 chars), media type, width, height, alt.
PIC = re.compile(rb"\x00\x00\x00\x40([0-9a-f]{64})\x00\x00\x00[\x09\x0a](image/(?:png|jpeg|gif))")
# Held-out evaluation material (roadmap): kept out of the test entirely.
HELD_OUT = ("cluster", "expression")


def held_out(text):
    t = text.lower()
    return any(h in t for h in HELD_OUT)


def load_units(work, catalogue, picture_vectors):
    db = sqlite3.connect(work / "catalog.sqlite")
    # newline="\n": a stray CR in a label must not split a row and shift labels against vectors.
    meta = [line.rstrip("\n").split("\t") for line in open(work / "passages.tsv", encoding="utf8", newline="\n")]
    vectors = np.fromfile(work / "vectors.f32", dtype="<f4")
    assert vectors.size % len(meta) == 0, "passages.tsv and vectors.f32 are out of step"
    vectors = vectors.reshape(len(meta), -1)
    by_record = collections.defaultdict(list)
    code_rows = set()
    # Picture vectors are their own members, not part of the page's text. The label "picture" does not tell them
    # apart (a text passage can start at a caption), so rows are matched to the picture vector cache exactly.
    known = {v.tobytes() for v in picture_vectors.values()}
    for row, (record, _section, label) in enumerate(meta):
        if label == "picture" and vectors[row].tobytes() in known:
            continue
        by_record[record].append(row)
        if label.startswith("code"):
            code_rows.add(row)

    records = {r: (t, p, s) for r, t, p, s in db.execute(
        "select record_id, record_type, source_path, source_section from knowledge_records where record_type in ('GUIDE','EXAMPLE')")}
    owner = dict(db.execute("select record_id, type_fqn from records"))
    apis = collections.defaultdict(set)
    for source, target in db.execute(
            "select source_id, target_id from edges where type in ('SEE_ALSO','USES_TYPE','CONSTRUCTS','CALLS')"):
        if source in records and target in owner and owner[target]:
            apis[source].add(owner[target])

    units = []  # id, kind, label, path, rows, apis, records

    written = collections.defaultdict(set)
    for record, payload in db.execute(
            "select s.record_id, s.payload from documentation_sections s join knowledge_records k using(record_id) "
            "where k.record_type = 'GUIDE' and k.source_path != 'docs/samples.html'"):
        written[record] |= {m.group(0).decode().replace(".", "/") for m in SAMPLE_NAME.finditer(payload)}

    def add(kind, label, path, recs, files=()):
        rows = [row for r in recs for row in by_record.get(r, [])]
        if not rows or held_out(path + " " + label):
            return
        units.append({"files": list(files), "names": sorted(set().union(*(written[r] for r in recs))),"id": f"{kind}:{path}#{label}" if kind != "sample" else f"sample:{label}", "kind": kind,
                      "label": label, "path": path, "rows": rows,
                      "codeOnly": sum(r in code_rows for r in rows) >= CODE_SHARE * len(rows),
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
        add("sample", group["name"], ",".join(sorted(members[group["id"]]))[:300], recs + card, members[group["id"]])

    samples = [i for i, u in enumerate(units) if u["kind"] == "sample"]
    for u in units:
        found = set()
        for name in u["names"]:
            fits = {i for i in samples if any(f == name + ".java" or f.startswith(name + "/") for f in units[i]["files"])}
            if 0 < len(fits) <= NAMED_MAX:
                found |= fits
        u["namedSamples"] = sorted(found)

    centroid = np.stack([vectors[u["rows"]].mean(0) for u in units])
    centroid /= np.linalg.norm(centroid, axis=1, keepdims=True)
    return units, centroid, db, owner


def load_pictures(db, owner, units, vectors, descriptions_dir):
    """One member per picture file: where it is shown, its API types and its picture vector."""
    unit_of = collections.defaultdict(set)
    for i, u in enumerate(units):
        for r in u["records"]:
            unit_of[r].add(i)
    simple = collections.defaultdict(set)
    for fqn in set(owner.values()):
        if fqn:
            simple[fqn.rsplit(".", 1)[-1]].add(fqn)
    described = {}
    for f in sorted(Path(descriptions_dir).glob("*.jsonl")):
        for line in open(f, encoding="utf8"):
            if line.strip():
                d = json.loads(line)
                described[d["sha256"]] = d
    shown = collections.defaultdict(lambda: {"units": set(), "pages": set(), "javadocTypes": set()})
    for record, rtype, path, payload in db.execute(
            "select k.record_id, k.record_type, k.source_path, s.payload from documentation_sections s "
            "join knowledge_records k using(record_id) where instr(s.payload, cast('image/' as blob)) > 0"):
        if held_out(path):
            continue
        for m in PIC.finditer(payload):
            p = shown[m.group(1).decode()]
            p["pages"].add(path)
            p["units"] |= unit_of.get(record, set())
            if rtype == "API" and owner.get(record):
                p["javadocTypes"].add(owner[record])
    pictures, dropped, unknown = [], 0, collections.Counter()
    for sha, p in sorted(shown.items()):
        key = hashlib.sha256(f"picture sha256:{sha}".encode()).hexdigest()
        d = described.get(sha, {})
        if key not in vectors or held_out(" ".join([d.get("summary", "")] + sorted(p["pages"]))):
            dropped += 1
            continue
        names = set()
        for name in d.get("names", []):
            if name in simple and len(simple[name]) == 1:
                names |= simple[name]
            elif name[:1].isupper() and name[:4] in ("ILcd", "TLcd", "ILsp", "TLsp", "ALcd", "ALsp", "ILcy", "TLcy", "ALcy"):
                unknown[name] += 1
        v = vectors[key] / np.linalg.norm(vectors[key])
        pages = sorted(p["pages"])
        pictures.append({"sha256": sha, "kind": d.get("kind", ""), "summary": d.get("summary", ""), "pages": pages,
                         "deck": any(x.endswith(".md") for x in pages), "units": sorted(p["units"]),
                         "apis": sorted(names | p["javadocTypes"]), "vector": v})
    return pictures, dropped, unknown


def read_cache(folder):
    """The picture vector cache: records of hash(32), float32 vector (little endian), crc32c(4)."""
    data = (folder / "vectors.bin").read_bytes()
    out = {}
    for dim in (768, 512, 1024, 256, 384):
        size = 32 + 4 * dim + 4
        if len(data) % size == 0:
            break
    else:
        raise SystemExit("unknown vector cache layout")
    for i in range(0, len(data), size):
        out[data[i:i + 32].hex()] = np.frombuffer(data[i + 32:i + 32 + 4 * dim], dtype="<f4")
    return out


def method_a(centroid):
    import umap  # only for --with-a
    from sklearn.mixture import GaussianMixture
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
        if units[i]["codeOnly"]:
            continue
        for j in np.argsort(-sims[i])[:K]:
            if sims[i, j] >= close and not units[j]["codeOnly"]:
                g.add_edge(i, int(j), vector=float(sims[i, j]))
    pages = collections.defaultdict(list)
    for i, u in enumerate(units):
        if u["kind"] == "article":
            pages[u["path"]].append(i)
    for us in pages.values():
        for a in range(len(us)):
            for b in range(a + 1, len(us)):
                g.add_edge(us[a], us[b], **(g.get_edge_data(us[a], us[b]) or {}), page=1.0)
    for i, u in enumerate(units):
        for j in u["namedSamples"]:
            g.add_edge(i, j, **(g.get_edge_data(i, j) or {}), named=1.0)
    users = collections.defaultdict(list)
    for i, u in enumerate(units):
        if u["codeOnly"] and len(pages.get(u["path"], ())) > 1:
            continue  # tied to its page instead: a code listing's types are mostly set-up code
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
                mixed = (units[us[a]]["kind"] == "sample") != (units[us[b]]["kind"] == "sample")
                g.add_edge(us[a], us[b], **(e | {"api": e.get("api", 0.0) + idf * (SAMPLE_TIE if mixed else 1.0)}))
    for _a, _b, e in g.edges(data=True):
        e["weight"] = (e.get("vector", 0.0) * 4 + min(e.get("api", 0.0), 8.0) / 2
                       + e.get("page", 0.0) * 2 + e.get("named", 0.0) * 4)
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
    return membership, sum(1 for c in communities if c), parents, primary


def place_pictures(pictures, units, membership, primary):
    """Each picture joins the groups of the units that show it and any group with SECOND of its API ties."""
    users = collections.defaultdict(list)
    for i, u in enumerate(units):
        for api in u["apis"]:
            users[api].append(i)
    n = len(units)
    placed = []
    for p in pictures:
        groups = {}
        for i in p["units"]:
            for c in membership[i]:
                groups[c] = "on page"
        weight = collections.Counter()
        for api in p["apis"]:
            us = users.get(api, [])
            if not us or len(us) > 0.05 * n:
                continue
            for i in us:
                weight[primary[i]] += math.log(n / len(us))
        total = sum(weight.values())
        for c, w in weight.items():
            if total and w / total >= SECOND:
                groups[c] = "on page and shared API" if groups.get(c) == "on page" else "shared API"
        placed.append(groups)
    return placed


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


def u_kind_page(units, i, members):
    u = units[i]
    return u["kind"] == "article" and any(units[j]["path"] == u["path"] for j in members if j != i)


def describe(units, centroid, membership, count, close, pictures=(), placed=()):
    groups = collections.defaultdict(list)
    for i, gs in enumerate(membership):
        for c in gs:
            groups[c].append(i)
    picture_rows = collections.defaultdict(list)
    for p, gs in zip(pictures, placed):
        for c, reason in gs.items():
            picture_rows[c].append((p, reason))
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
            same_page = u_kind_page(units, i, members)
            named = [j for j in members if j in units[i]["namedSamples"] or i in units[j]["namedSamples"]]
            flags = [f for f, on in (("vector", near >= close), ("shared API", bool(shared)), ("same page", same_page),
                                     ("names sample" if units[i]["kind"] != "sample" else "named by a section", bool(named))) if on]
            reason = " + ".join(flags) or "weak"
            rows.append({"unit": i, "kind": units[i]["kind"], "path": units[i]["path"], "label": units[i]["label"],
                         "closeness": round(cos, 3), "meanToOthers": round(near, 3), "sharedApis": shared[:4], "reason": reason})
        rows.sort(key=lambda r: -r["closeness"])
        pics = []
        for p, reason in picture_rows.get(c, []):
            shared = sorted((a for a in p["apis"] if counts[a] >= 1), key=lambda a: (common[a], -counts[a]))
            pics.append({"sha256": p["sha256"], "kind": p["kind"], "summary": p["summary"], "pages": p["pages"][:3],
                         "deck": p["deck"], "closeness": round(float(p["vector"] @ centre), 3), "reason": reason,
                         "sharedApis": shared[:4]})
        pics.sort(key=lambda r: -r["closeness"])
        kinds = collections.Counter(units[i]["kind"] for i in members)
        if pics:
            kinds["picture"] = len(pics)
        out.append({"group": int(c), "size": len(members), "kinds": dict(kinds),
                    "topApis": [a for a, n in counts.most_common(6) if n >= 2], "members": rows, "pictures": pics})
    return {"groups": count, "closeThreshold": round(close, 3), "multiMembers": sum(len(m) > 1 for m in membership), "list": out}


def main():
    work, catalogue, cache, descriptions = Path(sys.argv[1]), sys.argv[2], sys.argv[3], sys.argv[4]
    picture_vectors = read_cache(Path(cache))
    units, centroid, db, owner = load_units(work, catalogue, picture_vectors)
    print(len(units), collections.Counter(u["kind"] for u in units), sum(u["codeOnly"] for u in units), "mostly code")
    (work / "units.json").write_text(json.dumps([{k: v for k, v in u.items() if k != "rows"} for u in units]), encoding="utf8")
    print(sum(1 for u in units if u["namedSamples"]), "sections name a sample;",
          sum(len(u["namedSamples"]) for u in units), "ties")
    pictures, dropped, unknown = load_pictures(db, owner, units, picture_vectors, descriptions)
    print(len(pictures), "pictures;", dropped, "left out (no vector or held out);",
          sum(1 for p in pictures if not p["units"]), "shown only in Javadoc;", "names not in the Javadoc:", dict(unknown))
    close = close_threshold(centroid)
    if "--with-a" in sys.argv:
        a, na = method_a(centroid)
        (work / "groups-A.json").write_text(json.dumps(describe(units, centroid, a, na, close)), encoding="utf8")
    b, nb, parents, primary = method_b(units, centroid, close)
    placed = place_pictures(pictures, units, b, primary)
    print(sum(1 for g in placed if g), "pictures placed in a group;", sum(1 for g in placed if not g), "in none")
    (work / "pictures.json").write_text(json.dumps([{k: v for k, v in p.items() if k != "vector"} | {"groups": g}
                                                    for p, g in zip(pictures, placed)]), encoding="utf8")
    described = describe(units, centroid, b, nb, close, pictures, placed)
    tree = {p["id"]: p for p in parents}
    for g in described["list"]:
        chain, node = [], tree.get(g["group"], {}).get("parent")
        while node is not None:
            chain.append(node)
            node = tree[node]["parent"]
        g["parents"] = chain
    described["parents"] = [p for p in parents if isinstance(p["id"], str)]
    (work / "groups-B.json").write_text(json.dumps(described), encoding="utf8")
    print("B", nb, "groups")


if __name__ == "__main__":
    main()
