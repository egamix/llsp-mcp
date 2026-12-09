"""Counts for the 3.12 review page, from the files group.py writes.

Usage: stats.py <work-dir>  -> prints one line per measure
"""
import collections
import json
import statistics
import sys
from pathlib import Path


def main():
    work = Path(sys.argv[1])
    d = json.loads((work / "groups-B.json").read_text(encoding="utf8"))
    units = json.loads((work / "units.json").read_text(encoding="utf8"))
    pictures = json.loads((work / "pictures.json").read_text(encoding="utf8"))
    groups = d["list"]
    sizes = [g["size"] for g in groups]
    member_of = collections.Counter(m["unit"] for g in groups for m in g["members"])
    code_listing = lambda m: units[m["unit"]]["codeOnly"]  # noqa: E731
    out = {
        "Units grouped": f"{len(units)} ({', '.join(f'{v} {k}' for k, v in collections.Counter(u['kind'] for u in units).items())})",
        "Groups": len(groups),
        "Median size (largest)": f"{statistics.median(sizes):g} ({max(sizes)})",
        "Groups over 40 members": sum(s > 40 for s in sizes),
        "Groups of one": sum(s == 1 for s in sizes),
        "Groups mixing samples with articles or training": sum(
            1 for g in groups if g["kinds"].get("sample") and (g["kinds"].get("article") or g["kinds"].get("training"))),
        "Units in more than one group": sum(1 for n in member_of.values() if n > 1),
        "Groups split from a bigger one": f"{sum(1 for g in groups if g.get('parents'))}, under {len(d.get('parents', []))} parents",
        "Most code listings from different pages in one group": max(
            (len({units[m['unit']]['path'] for m in g["members"] if code_listing(m)}) for g in groups), default=0),
        "Pictures": f"{len(pictures)} ({sum(p['deck'] for p in pictures)} from training decks)",
        "Pictures in a group": sum(1 for p in pictures if p["groups"]),
        "Pictures in no group": f"{sum(1 for p in pictures if not p['groups'])} "
                                f"({sum(1 for p in pictures if not p['groups'] and not p['units'])} shown only in Javadoc)",
        "Groups with a picture": sum(1 for g in groups if g.get("pictures")),
        "Sections that name a sample": sum(1 for u in units if u.get("namedSamples")),
    }
    for k, v in out.items():
        print(f"{k}\t{v}")


if __name__ == "__main__":
    main()
