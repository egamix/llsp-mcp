"""Lists the evidence a 3.9 writer needs for one idea group: each member's frozen source and the lines that
use the group's shared API types.

Article and training sections are found through their record IDs in the bundle's guide units; a section runs
from the line that holds its title to the next heading. Samples are listed file by file. Output is for reading
only; the draft cites the frozen bundle's own line numbers, which these are.

Usage: evidence.py <work-dir> <context-bundle-dir> <group-id> [<extra token> ...]
"""
import json
import re
import sys
from pathlib import Path

HEADING = re.compile(r"^\s*(#{1,6} |<h[1-6][ >])", re.I)
PER_MEMBER = 8   # matching lines shown per section
PER_FILE = 5     # matching lines shown per sample file
FILES = 8        # sample files shown per sample


def main():
    sys.stdout.reconfigure(encoding="utf-8")  # labels hold arrows and other non-cp1252 characters
    work, bundle, gid = Path(sys.argv[1]), Path(sys.argv[2]), int(sys.argv[3])
    extra = sys.argv[4:]
    units = json.loads((work / "units.json").read_text(encoding="utf8"))
    group = next(g for g in json.loads((work / "groups-B.json").read_text(encoding="utf8"))["list"] if g["group"] == gid)
    manifest = json.loads((bundle / "manifest.json").read_text(encoding="utf8"))
    by_record = {r: u for u in manifest["units"] for r in u.get("recordIds", [])}
    by_path = {u["path"]: u for u in manifest["units"]}
    tokens = sorted({a.rsplit(".", 1)[-1] for a in group["topApis"]}
                    | {a.rsplit(".", 1)[-1] for m in group["members"] for a in m["sharedApis"]} | set(extra))
    pattern = re.compile(r"\b(" + "|".join(map(re.escape, tokens)) + r")\b") if tokens else None
    print(f"# group B{gid}: {group['kinds']}  tokens: {', '.join(tokens)}")

    def text(u):
        return (bundle / "sources" / u["sourceHash"]).read_text(encoding="utf8").replace("\r\n", "\n").split("\n")

    def show(lines, first, last, limit):
        shown = 0
        for n in range(first, last + 1):
            if pattern and pattern.search(lines[n - 1]):
                print(f"    {n}: {lines[n - 1].strip()[:140]}")
                shown += 1
                if shown >= limit:
                    break

    for m in group["members"]:
        u = units[m["unit"]]
        if u["kind"] == "sample":
            print(f"\n## sample: {u['label']}  ({m['reason']})")
            for f in u["files"][:FILES]:
                src = by_path.get("src/" + f)
                if src:
                    print(f"  {src['path']}  lines {src['lines']}")
                    show(text(src), 1, src["lines"], PER_FILE)
            continue
        src = next((by_record[r] for r in u["records"] if r in by_record), None)
        if not src:
            print(f"\n## {u['kind']}: {u['path']} — {u['label']}  NOT IN BUNDLE")
            continue
        lines = text(src)
        title = u["label"][:40]
        start = next((i + 1 for i, line in enumerate(lines) if title and HEADING.match(line) and title in line),
                     next((i + 1 for i, line in enumerate(lines) if title and title in line), 1))
        end = next((i for i in range(start, len(lines)) if HEADING.match(lines[i])), len(lines))
        print(f"\n## {u['kind']}: {src['path']} — {u['label']}  lines {start}-{end}  ({m['reason']})")
        show(lines, start, end, PER_MEMBER)


if __name__ == "__main__":
    main()
