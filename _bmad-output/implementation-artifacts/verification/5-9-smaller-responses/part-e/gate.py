"""Gate for parts E and C: compare saved hit lists with the stage 1 baseline (Work Item 5.9).
Usage: python gate.py BASELINE.json NEW.json
Prints the changed hit lists, how many records of a task's/query's baseline top 5 left the new top 10, and whether every
exact name keeps its first hit."""
import json, sys
a = json.load(open(sys.argv[1], encoding="utf-8"))["queries"]
b = json.load(open(sys.argv[2], encoding="utf-8"))["queries"]
changed, lost, first_changed = [], [], []
for key, base in a.items():
    new = b[key]
    if base != new: changed.append(key)
    if not key.startswith("exact:"):
        gone = [r for r in base[:5] if r not in new[:10]]
        if gone: lost.append((key, [base.index(r) + 1 for r in gone]))
    elif base[:1] != new[:1]:
        first_changed.append(key)
groups = {"task": 0, "name-query": 0, "exact": 0}
for k in changed: groups[k.split(":")[0]] += 1
print("queries", len(a), "changed", len(changed), groups)
print("top-5 records that left the top 10:", len(lost))
for k, ranks in lost: print("  ", k, "baseline ranks", ranks)
print("exact names whose first hit changed:", len(first_changed), first_changed[:10])
for k in changed:
    if k.startswith("exact:"): continue
    base, new = a[k], b[k]
    moved = [(i + 1, new.index(r) + 1 if r in new else None) for i, r in enumerate(base) if r in new and new.index(r) != i]
    print(k, "removed", sum(1 for r in base if r not in new), "added", sum(1 for r in new if r not in base), "moved", len(moved))
