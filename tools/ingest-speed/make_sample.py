"""Build the timing sample of spec-ingest-parallel.md: a fixed share of each input root, chosen by a hash of the
relative path, never by hand.

usage: python tools/ingest-speed/make_sample.py --javadoc J --samples S --guides G --config C --out O [--share 15]

Units chosen by hash (sha256 of the unit's relative path, first 4 bytes mod 100 < share):
- Javadoc: package folders (a folder that holds .html pages directly); the folder's own files and its doc-files.
  Files at the Javadoc root and the root's non-package folders (resources, script-dir, legal, index-files) are kept.
- Samples: Java package folders (a folder that holds .java files directly), with their other files.
- Guides: each HTML article and each Markdown deck (a deck keeps its .pictures folder). docs/samples.html and the
  allowlist are kept: they are one-file lanes.
- Config: each file.
Pictures and other non-page files of the guides folder are copied whole (a picture nobody cites is not read).
Writes <O>/sample-files.txt (every copied file, relative to <O>) and <O>/sample-shares.txt.
"""
import argparse, hashlib, os, shutil


def chosen(rel, share):
    return int.from_bytes(hashlib.sha256(rel.replace("\\", "/").encode("utf-8")).digest()[:4], "big") % 100 < share


def copy(src_root, dst_root, rel, listing, lane):
    src, dst = os.path.join(src_root, rel), os.path.join(dst_root, rel)
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    shutil.copy2(src, dst)
    listing.append(lane + "/" + rel.replace("\\", "/"))


def walk_files(root):
    for d, _, files in os.walk(root):
        for f in files:
            yield os.path.relpath(os.path.join(d, f), root)


def javadoc(src, dst, share, listing):
    units = kept = 0
    for d, dirs, files in os.walk(src):
        rel = os.path.relpath(d, src)
        if rel == ".":
            for f in files:
                copy(src, dst, f, listing, "javadoc")
            continue
        top = rel.split(os.sep)[0]
        if top != "com":
            for f in files:
                copy(src, dst, os.path.join(rel, f), listing, "javadoc")
            continue
        if "doc-files" in rel.split(os.sep):
            continue
        if not any(f.endswith(".html") for f in files):
            continue
        units += 1
        if not chosen(rel, share):
            continue
        kept += 1
        for f in files:
            copy(src, dst, os.path.join(rel, f), listing, "javadoc")
        docs = os.path.join(d, "doc-files")
        if os.path.isdir(docs):
            for f in walk_files(docs):
                copy(src, dst, os.path.join(rel, "doc-files", f), listing, "javadoc")
    return "javadoc: %d of %d package folders" % (kept, units)


def samples(src, dst, share, listing):
    units = kept = 0
    for d, _, files in os.walk(src):
        if not any(f.endswith(".java") for f in files):
            continue
        rel = os.path.relpath(d, src)
        units += 1
        if not chosen(rel, share):
            continue
        kept += 1
        for f in files:
            copy(src, dst, os.path.join(rel, f), listing, "samples")
    return "samples: %d of %d package folders" % (kept, units)


def guides(src, dst, share, listing):
    units = kept = 0
    decks = [f for f in os.listdir(src) if f.endswith(".md")]
    for rel in walk_files(src):
        r = rel.replace("\\", "/")
        if r in ("docs/samples.html", "guides-allowlist.txt"):
            copy(src, dst, rel, listing, "guides")
        elif r.endswith(".html") or (r.endswith(".md") and "/" not in r):
            units += 1
            if chosen(r, share):
                kept += 1
                copy(src, dst, rel, listing, "guides")
        elif any(r.startswith(d[:-3] + ".pictures/") for d in decks):
            deck = next(d for d in decks if r.startswith(d[:-3] + ".pictures/"))
            if chosen(deck, share):
                copy(src, dst, rel, listing, "guides")
        else:
            copy(src, dst, rel, listing, "guides")
    return "guides: %d of %d pages and decks (docs/samples.html and allowlist kept)" % (kept, units)


def config(src, dst, share, listing):
    units = kept = 0
    for rel in walk_files(src):
        units += 1
        if chosen(rel, share):
            kept += 1
            copy(src, dst, rel, listing, "config")
    return "config: %d of %d files" % (kept, units)


def main():
    ap = argparse.ArgumentParser()
    for a in ("javadoc", "samples", "guides", "config", "out"):
        ap.add_argument("--" + a, required=True)
    ap.add_argument("--share", type=int, default=15)
    a = ap.parse_args()
    if os.path.exists(a.out):
        raise SystemExit("output folder exists: " + a.out)
    listing, shares = [], []
    shares.append(javadoc(a.javadoc, os.path.join(a.out, "javadoc"), a.share, listing))
    shares.append(samples(a.samples, os.path.join(a.out, "samples"), a.share, listing))
    shares.append(guides(a.guides, os.path.join(a.out, "guides"), a.share, listing))
    shares.append(config(a.config, os.path.join(a.out, "config"), a.share, listing))
    with open(os.path.join(a.out, "sample-files.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(sorted(listing)) + "\n")
    with open(os.path.join(a.out, "sample-shares.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write("share %d%%\n" % a.share + "\n".join(shares) + "\n")
    print("\n".join(shares))


if __name__ == "__main__":
    main()
