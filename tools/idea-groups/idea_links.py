"""Write the idea-groups/1 file that ingest links approved ideas with (Work Item 3.10).

For each approved idea, lists the guide sections and sample files of the 3.12 group it was written from (the
outermost record of each file, not its methods), and for each picture of the group the record that shows it. Every record is checked against the target build's catalog; a member
or picture that is not in it is left out and counted.

Usage: python idea_links.py <groups.json> <units.json> <claim-groups.json> <catalog.sqlite> <sdk> <out.json> [structure.json]
  claim-groups.json maps claim ID to group name, for example {"idea-gxy-labelling": "B118"}.
  structure.json (Work Item 3.14) holds the "topics" and "relations" that are copied into the output unchanged.
"""
import json
import re
import sqlite3
import sys
from collections import Counter

HEX = re.compile(rb"[0-9a-f]{64}")


def main(groups_file, units_file, claims_file, catalog, sdk, out, structure_file=None):
    groups = {f"B{g['group']}": g for g in json.load(open(groups_file, encoding="utf8"))["list"]}
    units = json.load(open(units_file, encoding="utf8"))
    claims = json.load(open(claims_file, encoding="utf8"))
    db = sqlite3.connect(f"file:{catalog}?mode=ro", uri=True)
    kinds = dict(db.execute("SELECT record_id, record_type FROM knowledge_records WHERE sdk_version=?", (sdk,)))
    paths = dict(db.execute("SELECT record_id, source_path FROM knowledge_records WHERE sdk_version=?", (sdk,)))
    keys = dict(db.execute("SELECT record_id, canonical_key FROM records WHERE sdk_version=?", (sdk,)))
    lines = {r: (a, b) for r, a, b in db.execute(
        "SELECT record_id, source_first_line, source_last_line FROM knowledge_records WHERE sdk_version=? AND record_type='EXAMPLE'", (sdk,))}

    def outermost(records):
        """Example records not inside another record of the same file; guide records unchanged."""
        def inside(r, o):
            same_file = o != r and paths[o] == paths[r]
            return same_file and lines[o] != lines[r] and lines[o][0] <= lines[r][0] and lines[r][1] <= lines[o][1]
        examples = [r for r in records if kinds.get(r) == "EXAMPLE"]
        return [r for r in records if kinds.get(r) != "EXAMPLE" or not any(inside(r, o) for o in examples)]

    wanted = {p["sha256"] for name in set(claims.values()) for p in groups[name].get("pictures", [])}
    shown = {}
    for record, payload in db.execute("SELECT record_id, payload FROM documentation_sections"):
        for sha in set(HEX.findall(payload)):
            sha = sha.decode()
            if sha in wanted:
                shown.setdefault(sha, set()).add(record)

    counts = Counter()
    ideas = []
    for claim, name in sorted(claims.items()):
        group = groups[name]
        members, own = [], set()
        for m in group["members"]:
            if "unit" not in m:
                continue
            for record in outermost(units[m["unit"]]["records"]):
                if kinds.get(record) in ("GUIDE", "EXAMPLE") and record not in own:
                    own.add(record)
                    members.append({"record": record, "reason": m["reason"]})
                    counts["member"] += 1
                elif record not in own:
                    counts["member not in build"] += 1
        pictures = []
        for p in group.get("pictures", []):
            records = shown.get(p["sha256"], set())
            if not records:
                counts["picture not in build"] += 1
                continue
            # The group's own section first, then a section of a page the grouping saw it on, then any.
            record = min(records, key=lambda r: (r not in own, paths.get(r) not in p.get("pages", []), r))
            target = record if kinds.get(record) in ("GUIDE", "EXAMPLE") else keys.get(record)
            if target is None:
                counts["picture record without key"] += 1
                continue
            pictures.append({"sha256": p["sha256"], "record": target, "reason": p["reason"]})
            counts["picture"] += 1
        ideas.append({"claim": claim, "group": name, "members": members, "pictures": pictures})

    with open(out, "w", encoding="utf8", newline="\n") as f:
        result = {"version": "idea-groups/1", "ideas": ideas}
        if structure_file:
            with open(structure_file, encoding="utf8") as g:
                structure = json.load(g)
            result.update({k: structure[k] for k in ("topics", "relations") if structure.get(k)})
        json.dump(result, f, indent=1, ensure_ascii=False)
    print(f"ideas={len(ideas)} " + " ".join(f"{k.replace(' ', '-')}={v}" for k, v in sorted(counts.items())))


if __name__ == "__main__":
    main(*sys.argv[1:])
