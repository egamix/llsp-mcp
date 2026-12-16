"""Compare the usage rules two server builds return on the same index (Work Item 5.10, rule scope).

  python tools/usage-rules/compare_rules.py record  <url> <catalog.sqlite> <out.json> <transcript.jsonl> ...
      replays every recorded check_symbols request, checks 150 random API names (seed 7) alone and after their own
      class name, and the reported cases
  python tools/usage-rules/compare_rules.py compare <old.json> <new.json> <catalog.sqlite>
      prints the acceptance measurements of spec-5-10-usage-rule-scope.md

Standard library only; the server must serve read-tools/5.
"""
import json
import sqlite3
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "response-size"))
from check_rules import Client, sample_names  # noqa: E402
from replay import requests_in  # noqa: E402

# Where the lock and event rules R1-R5 of rerun-2026-12-14/rules.md come from; None takes every sentence.
RULE_SOURCES = {"com.luciad.model.ILcdModel": None, "com.luciad.model.ILcdModel#FIRE_NOW": None,
                "com.luciad.model.ILcdModel#FIRE_LATER": None,
                "com.luciad.shape.shape3D.TLcdLonLatHeightPoint": "external locking"}
CASES = ["com.luciad.lucy.addons.ALcyAddOn#unplugFrom(ILcyLucyEnv)",
         "com.luciad.view.lightspeed.ILspView#getXYZWorldReference()",
         "com.luciad.model.ILcdModel#addModelListener(ILcdModelListener)",
         "com.luciad.model.ILcdModel#fireCollectedModelChanges()",
         "com.luciad.model.ILcd2DBoundsIndexedModel#addModelListener(ILcdModelListener)"]


def record(url, catalog, out, transcripts):
    client = Client(url)
    data = {"replay": [], "sample": [], "cases": {}}
    for path in transcripts:
        for _, arguments in requests_in([path], ["check_symbols"]):
            verdicts, size, error = client.call(arguments)
            data["replay"].append({"transcript": Path(path).parent.name + "/" + Path(path).name,
                                   "symbols": arguments["symbols"], "bytes": size, "verdicts": verdicts,
                                   "error": error["message"] if error else None})
    for name in sample_names(catalog, 7)[:150]:
        row = {"name": name, "alone": client.check([name])[0]}
        if "#" in name:
            row["withClass"] = client.check([name.split("#")[0], name])
        data["sample"].append(row)
    for name in CASES:
        data["cases"][name] = client.check([name])[0]
    Path(out).write_text(json.dumps(data, indent=1), encoding="utf-8")
    print(f"{len(data['replay'])} requests replayed, {len(data['sample'])} sample names")


def texts(verdicts):
    return {r["text"] for v in verdicts for r in v["usageRules"] or []}


def quantile(counts, p):
    return counts[min(len(counts) - 1, int(p * len(counts)))] if counts else 0


def compare(old_path, new_path, catalog):
    old, new = (json.loads(Path(p).read_text(encoding="utf-8")) for p in (old_path, new_path))
    db = sqlite3.connect(f"file:{catalog}?mode=ro", uri=True)
    sources = {}
    for key, needle in RULE_SOURCES.items():
        (ident,), = db.execute("select record_id from records where canonical_key = ?", (key,))
        sources[ident[:16]] = (key, needle)

    print("== 1. R1-R5 sentences per recorded request")
    missing, seen_texts, carried, per_file = 0, {}, 0, {}
    for number, (a, b) in enumerate(zip(old["replay"], new["replay"], strict=True)):
        assert a["symbols"] == b["symbols"] and a["error"] == b["error"], number
        wanted = {}
        for v in a["verdicts"]:
            for r in v["usageRules"] or []:
                key, needle = sources.get(r["recordId"][:16], (None, None))
                if key and (needle is None or needle in r["text"]):
                    wanted.setdefault(r["text"], (key, v["name"]))
        lost = set(wanted) - texts(b["verdicts"])
        seen_texts.update({t: key for t, (key, _) in wanted.items()})
        carried += len(wanted)
        missing += len(lost)
        row = per_file.setdefault(a["transcript"], [0, 0, 0])
        row[0] += 1
        row[1] += len(wanted)
        row[2] += len(lost)
        for t in lost:
            print(f"  MISSING request {number} ({a['transcript']}) [{wanted[t][0]}] was on {wanted[t][1]} :: {t}")
    for name, (n, w, l) in per_file.items():
        print(f"  {name}: {n} requests, {w} sentence occurrences in the old answers, {l} missing")
    print(f"  total: {len(old['replay'])} requests, {carried} occurrences ({len(seen_texts)} distinct), {missing} missing")
    for t, key in sorted(seen_texts.items(), key=lambda e: (e[1], e[0])):
        print(f"    [{key.rsplit('.', 1)[-1]}] {t}")

    print("== 2. sentences that leave a member verdict (150 names, alone and after their class name)")
    left, members, with_rules, gained, types_changed = [], 0, [0, 0], [], []
    for a, b in zip(old["sample"], new["sample"], strict=True):
        assert a["name"] == b["name"]
        if "#" not in a["name"]:
            before, after = texts([a["alone"]]), texts([b["alone"]])
            if before != after:
                types_changed.append((a["name"], sorted(before - after), sorted(after - before)))
            continue
        members += 1
        with_rules[0] += bool(texts([a["alone"]]))
        with_rules[1] += bool(texts([b["alone"]]))
        # The member verdict in either call: the name alone, and after its class name as the skill sends imports.
        before = texts([a["alone"]]) | texts(a["withClass"][1:])
        after = texts([b["alone"]]) | texts(b["withClass"][1:])
        left += [(a["name"], t, "class verdict" if t in texts(b["withClass"][:1]) else "dropped") for t in sorted(before - after)]
        gained += [(a["name"], t) for t in sorted(after - before)]
    dropped = [x for x in left if x[2] == "dropped"]
    by_text = {}
    for name, t, where in left:
        by_text.setdefault((where, t), []).append(name)
    print(f"  {members} member names; with at least one rule when checked alone: {with_rules[0]} old, {with_rules[1]} new")
    print(f"  left a member verdict: {len(left)} (name, sentence) pairs; still on the class verdict {len(left) - len(dropped)}, "
          f"dropped {len(dropped)} ({len({t for _, t, _ in dropped})} distinct sentences); gained {len(gained)}")
    for where in ("dropped", "class verdict"):
        print(f"  {where}:")
        for (w, t), names in sorted(by_text.items(), key=lambda e: (-len(e[1]), e[0])):
            if w == where:
                print(f"    {len(names)} | {t} | " + ", ".join(n.rsplit(".", 1)[-1] for n in names))
    for name, t in gained:
        print(f"  gained: {name} :: {t}")
    for name, gone, added in types_changed:
        print(f"  type verdict changed: {name} lost {gone} gained {added}")

    print("== 3. reported cases (old / new rules)")
    for name in CASES:
        for label, data in (("old", old), ("new", new)):
            v = data["cases"][name]
            print(f"  {label} {name} {v['proof']}: {len(v['usageRules'] or [])} rules")
            for r in v["usageRules"] or []:
                print(f"      [{r['recordId'][:8]}] {r['text']}")

    print("== 4. rules per member verdict and check_symbols bytes on the replays")
    for label, data in (("old", old), ("new", new)):
        counts, types = [], []
        for row in data["replay"]:
            for v in row["verdicts"]:
                if v["usageRules"] is not None:
                    (counts if "#" in v["name"] else types).append(len(v["usageRules"]))
        counts.sort()
        types.sort()
        uncomputed = sum(1 for row in data["replay"] for v in row["verdicts"] if v["recordId"] and v["usageRules"] is None)
        print(f"  {label}: {len(counts)} member verdicts, rules median {quantile(counts, 0.5)}, p90 {quantile(counts, 0.9)}, "
              f"total {sum(counts)}; {len(types)} type verdicts, rules total {sum(types)}; "
              f"bytes {sum(r['bytes'] for r in data['replay'])}; exact names without rules computed {uncomputed}; "
              f"requests refused {sum(1 for r in data['replay'] if r['error'])}")


if __name__ == "__main__":
    if sys.argv[1] == "record":
        record(sys.argv[2], sys.argv[3], sys.argv[4], sys.argv[5:])
    else:
        compare(sys.argv[2], sys.argv[3], sys.argv[4])
