"""Compare the usage rules two server builds return on the same index (Work Item 5.10, attempt 2).

  python tools/usage-rules/compare_rules.py record  <url> <catalog.sqlite> <out.json> <transcript.jsonl> ...
      replays every recorded check_symbols request, checks 150 random API names (seed 7) alone and after their own
      class name, and the reported cases
  python tools/usage-rules/compare_rules.py compare <old.json> <new.json>
      prints the acceptance measurements of spec-5-10-usage-rule-scope.md

A sentence counts as returned when it is in a verdict's usageRules or in data.classRules. Standard library only; the
server must serve read-tools/5. (The comparison for attempt 1 is at commit 619e153.)
"""
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "response-size"))
from check_rules import Client, sample_names  # noqa: E402
from replay import requests_in  # noqa: E402

CASES = ["com.luciad.lucy.addons.ALcyAddOn#unplugFrom(ILcyLucyEnv)",
         "com.luciad.view.lightspeed.ILspView#getXYZWorldReference()",
         "com.luciad.model.ILcdModel#addElement(Object,int)",
         "com.luciad.model.ILcdModel#addModelListener(ILcdModelListener)",
         "com.luciad.model.ILcd2DBoundsIndexedModel#addModelListener(ILcdModelListener)"]
ADDON_SENTENCE = "TLcyXMLAddOnLoader, which reads an XML file"
LAYER_SENTENCE = "layernode must not be inserted"
# MemberFacts.RULE and IMPERATIVE as they are now, and the wording 5.10 removed.
RULE = re.compile(r"\b(?:must|never|should always|only be called|ha(?:ve|s) to|not thread[- ]safe|event dispatch thread"
                  r"|(?:write|read)[- ]?lock(?:s|ed|ing)?)\b", re.IGNORECASE)
IMPERATIVE = re.compile(r"(?:^|[,;:(]\s*)(?:do not|don['\u2019]t)\b", re.IGNORECASE)
NEED_TO_BE = re.compile(r"\bneeds? to be\b", re.IGNORECASE)


def need_to_be_only(text):
    return bool(NEED_TO_BE.search(text)) and not (RULE.search(text) or IMPERATIVE.search(text))


def record(url, catalog, out, transcripts):
    client = Client(url)
    data = {"replay": [], "sample": [], "cases": {}, "caseClasses": {}}
    for path in transcripts:
        for _, arguments in requests_in([path], ["check_symbols"]):
            verdicts, size, error, classes = client.call(arguments)
            data["replay"].append({"transcript": Path(path).parent.name + "/" + Path(path).name,
                                   "symbols": arguments["symbols"], "bytes": size, "verdicts": verdicts,
                                   "classRules": classes, "error": error["message"] if error else None})
    for name in sample_names(catalog, 7)[:150]:
        verdicts, classes = client.check([name])
        row = {"name": name, "alone": verdicts[0], "aloneClasses": classes}
        if "#" in name:
            row["withClass"], row["withClassClasses"] = client.check([name.split("#")[0], name])
        data["sample"].append(row)
    for name in CASES:
        verdicts, classes = client.check([name])
        data["cases"][name], data["caseClasses"][name] = verdicts[0], classes
    Path(out).write_text(json.dumps(data, indent=1), encoding="utf-8")
    print(f"{len(data['replay'])} requests replayed, {len(data['sample'])} sample names")


def texts(verdicts, classes=None):
    """Every rule sentence of a response: the verdicts' own and the class rules."""
    return ({r["text"] for v in verdicts for r in v["usageRules"] or []}
            | {r["text"] for entry in (classes or {}).values() for r in entry["rules"]})


def calls(row):
    """The calls of one sample name: (verdicts, classRules) alone and after its class name."""
    out = [([row["alone"]], row.get("aloneClasses", {}))]
    if "withClass" in row:
        out.append((row["withClass"], row.get("withClassClasses", {})))
    return out


def rule_bytes(row):
    """Bytes of the rule fields as read-tools/5 writes them, rebuilt from the recorded answer."""
    def size(value):
        return len(json.dumps(value, separators=(",", ":"), ensure_ascii=False).encode("utf-8"))
    out = {"usageRules": 0, "ruleClasses": 0, "classRules": 0}
    for v in row["verdicts"]:
        if v["usageRules"]:
            out["usageRules"] += size([{"text": r["text"], **({"recordId": r["recordId"]} if r["recordId"] != v["recordId"] else {}),
                                        **({"forImplementers": True} if r["forImplementers"] else {})} for r in v["usageRules"]])
        if v.get("ruleClasses"):
            out["ruleClasses"] += size(v["ruleClasses"])
    if row.get("classRules"):
        out["classRules"] = size({name: {**entry, "rules": [{"text": r["text"], **({"forImplementers": True} if r["forImplementers"] else {})}
                                                            for r in entry["rules"]]} for name, entry in row["classRules"].items()})
    return out


def show_lost(lost):
    """lost: {sentence: [where]}; returns how many are not explained by the removed wording."""
    other = 0
    for label, keep in (("only through \"need(s) to be\"", True), ("OTHER", False)):
        chosen = {t: w for t, w in lost.items() if need_to_be_only(t) == keep}
        print(f"  matched {label}: {len(chosen)} distinct sentences, {sum(map(len, chosen.values()))} occurrences")
        for t, where in sorted(chosen.items(), key=lambda e: (-len(e[1]), e[0])):
            print(f"    {len(where)} | {t} | " + ", ".join(sorted(set(where))))
        other = len(chosen) if not keep else other
    return other


def compare(old_path, new_path):
    old, new = (json.loads(Path(p).read_text(encoding="utf-8")) for p in (old_path, new_path))

    print("== 1. sentences the old answer returns anywhere and the new one does not, per replayed request")
    lost, carried = {}, 0
    for number, (a, b) in enumerate(zip(old["replay"], new["replay"], strict=True)):
        assert a["symbols"] == b["symbols"] and a["error"] == b["error"], number
        before = texts(a["verdicts"])
        carried += len(before)
        for t in before - texts(b["verdicts"], b["classRules"]):
            lost.setdefault(t, []).append(f"request {number}")
    print(f"  {len(old['replay'])} requests, {carried} (request, sentence) pairs in the old answers")
    other = show_lost(lost)
    print(f"  result: {'PASS' if not other else 'FAIL'}")

    print("== 2. reported cases")
    everywhere = [(row["verdicts"], row["classRules"]) for row in new["replay"]]
    everywhere += [c for row in new["sample"] for c in calls(row)]
    everywhere += [([new["cases"][n]], new["caseClasses"][n]) for n in CASES]
    for label, needle in (("TLcyXMLAddOnLoader", ADDON_SENTENCE), ("layer node", LAYER_SENTENCE)):
        on_members = sum(1 for verdicts, _ in everywhere for v in verdicts if "#" in v["name"]
                         for r in v["usageRules"] or [] if needle in r["text"])
        under = sorted({name for _, classes in everywhere for name, entry in classes.items()
                        for r in entry["rules"] if needle in r["text"]})
        print(f"  {label}: in a member's usageRules {on_members} times (of {len(everywhere)} answers); classRules entries: {under}")
    for name in CASES:
        for label, data in (("old", old), ("new", new)):
            v = data["cases"].get(name)
            if v is None:
                continue
            classes = data.get("caseClasses", {}).get(name, {})
            print(f"  {label} {name} {v['proof']}: usageRules {len(v['usageRules'] or [])}, ruleClasses "
                  f"{[(c.rsplit('.', 1)[-1], len(classes[c]['rules'])) for c in v.get('ruleClasses', [])]}")

    print("== 3. check_symbols bytes on the replays")
    a, b = (sum(r["bytes"] for r in d["replay"]) for d in (old, new))
    print(f"  old {a}, new {b}: {100 * (b - a) / a:+.1f}%; result: {'PASS' if b <= a else 'FAIL'}")
    for label, data in (("old", old), ("new", new)):
        parts = [rule_bytes(row) for row in data["replay"]]
        print(f"  {label} rule fields: " + ", ".join(f"{k} {sum(p[k] for p in parts)}" for k in parts[0]))
    print("  per transcript (old -> new bytes):")
    for transcript in dict.fromkeys(r["transcript"] for r in old["replay"]):
        x, y = (sum(r["bytes"] for r in d["replay"] if r["transcript"] == transcript) for d in (old, new))
        print(f"    {transcript}: {x} -> {y} ({100 * (y - x) / x:+.1f}%)")

    print("== 4. sentences lost on the 150-name sample (alone and after the class name)")
    lost = {}
    for a, b in zip(old["sample"], new["sample"], strict=True):
        assert a["name"] == b["name"]
        for (before, _), (after, classes) in zip(calls(a), calls(b), strict=True):
            for t in texts(before) - texts(after, classes):
                lost.setdefault(t, []).append(a["name"].rsplit(".", 1)[-1])
    other = show_lost(lost)
    print(f"  result: {'PASS' if not other else 'FAIL'}")

    print("== 5. class rule entries in the answers")
    entries = {name: (len(entry["rules"]), entry.get("truncated", False)) for _, classes in everywhere for name, entry in classes.items()}
    print(f"  {len(entries)} classes listed; largest {max(n for n, _ in entries.values())} sentences; "
          f"truncated: {sorted(n for n, (_, cut) in entries.items() if cut)}")


if __name__ == "__main__":
    if sys.argv[1] == "record":
        record(sys.argv[2], sys.argv[3], sys.argv[4], sys.argv[5:])
    else:
        compare(sys.argv[2], sys.argv[3])
