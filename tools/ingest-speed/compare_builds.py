"""Compare the output of two ingest runs (spec-ingest-parallel.md, part 0).

usage: python tools/ingest-speed/compare_builds.py <out A> <out B> --cli-lib <cli install>/lib

<out A> and <out B> are ingest --out folders. Compared: every table of the build's catalog.sqlite (rows sorted, so
insert order does not count), the ingest report's counts and failures, the guide and picture reports, and the keyword
index twice with IndexDigest.java: in document order (search ties follow it) and by record ID (content only).
Prints one line per item and exits 1 on any difference in the catalog, the reports or the index content.
A difference in document order only is printed as ORDER and does not fail.
"""
import argparse, glob, hashlib, json, os, sqlite3, subprocess, sys

HERE = os.path.dirname(os.path.abspath(__file__))


def one(pattern):
    found = glob.glob(pattern)
    if len(found) != 1:
        sys.exit("expected one match for %s, found %d" % (pattern, len(found)))
    return found[0]


def build_id(out):
    found = glob.glob(os.path.join(out, "b-*", "ingestion-report.json")) or glob.glob(os.path.join(out, ".staging", "*", "ingestion-report.json"))
    return json.load(open(found[0], encoding="utf-8")).get("buildId") if len(found) == 1 else None


def unbound(text, build):
    """The text with the build ID and its digest replaced, so two builds of other code compare by content."""
    return text.replace(build, "<build>").replace(build[2:], "<digest>") if build else text


def catalog(out):
    build = build_id(out)
    db = one(os.path.join(out, ".staging", "*", "*", "catalog.sqlite"))
    c = sqlite3.connect("file:" + db + "?mode=ro", uri=True)
    lines = {}
    for (t,) in c.execute("select name from sqlite_master where type='table' order by name").fetchall():
        rows = sorted(unbound(repr(r), build) for r in c.execute('select * from "%s"' % t))
        h = hashlib.sha256()
        for r in rows:
            h.update(r.encode("utf-8", "surrogatepass"))
            h.update(b"\n")
        lines["table " + t] = "%d rows %s" % (len(rows), h.hexdigest()[:16])
    c.close()
    return lines


def reports(out):
    lines = {}
    found = glob.glob(os.path.join(out, "b-*", "ingestion-report.json")) or glob.glob(os.path.join(out, ".staging", "*", "ingestion-report.json"))
    if len(found) != 1:
        sys.exit("expected one ingestion-report.json under %s, found %d" % (out, len(found)))
    report = json.load(open(found[0], encoding="utf-8"))
    lines["report buildId"] = report.get("buildId")
    lines["report coverage"] = json.dumps(report.get("coverage"), sort_keys=True)
    build = report.get("buildId")
    lines["report failures"] = hashlib.sha256(json.dumps(sorted(unbound(json.dumps(f, sort_keys=True), build) for f in report.get("failures", []))).encode()).hexdigest()[:16] \
        + " (%d)" % len(report.get("failures", []))
    for name in ("guides-report.json", "javadoc-pictures.json"):
        found = glob.glob(os.path.join(out, ".staging", "*", name))
        lines[name] = hashlib.sha256(open(found[0], "rb").read()).hexdigest()[:16] if found else None
    return lines


def index(out, cli_lib, by_id):
    folder = one(os.path.join(out, ".staging", "*", "*", "lexical-index"))
    cmd = ["java", "-cp", cli_lib + "/*", os.path.join(HERE, "IndexDigest.java"), folder] + (["--by-id"] if by_id else [])
    text = subprocess.run(cmd, capture_output=True, text=True, check=True).stdout
    return dict(line.split("\t", 1) for line in text.splitlines() if "\t" in line)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("a")
    ap.add_argument("b")
    ap.add_argument("--cli-lib", required=True)
    args = ap.parse_args()
    failed = False
    order_only = False
    for title, fn in (("catalog", catalog), ("reports", reports)):
        a, b = fn(args.a), fn(args.b)
        for k in sorted(set(a) | set(b)):
            same = a.get(k) == b.get(k)
            if k == "report buildId":
                print("info", k, a.get(k), b.get(k))
                continue
            failed |= not same
            print("same" if same else "DIFF", k, a.get(k) if same else "%s != %s" % (a.get(k), b.get(k)))
    content_a, content_b = index(args.a, args.cli_lib, True), index(args.b, args.cli_lib, True)
    if build_id(args.a) != build_id(args.b):
        # The commit data names the build; with two build IDs it differs by design.
        for d in (content_a, content_b): d.pop("commit data", None)
        print("info", "index commit data not compared: the builds have different IDs")
    for k in sorted(set(content_a) | set(content_b)):
        same = content_a.get(k) == content_b.get(k)
        failed |= not same
        print("same" if same else "DIFF", "index content", k, "" if same else "%s != %s" % (content_a.get(k), content_b.get(k)))
    ordered_a, ordered_b = index(args.a, args.cli_lib, False), index(args.b, args.cli_lib, False)
    if build_id(args.a) != build_id(args.b):
        for d in (ordered_a, ordered_b): d.pop("commit data", None)
    differ = [k for k in sorted(set(ordered_a) | set(ordered_b)) if ordered_a.get(k) != ordered_b.get(k)]
    if differ:
        order_only = not failed
        print("ORDER", "index document order differs in %d of %d lines (search ties may change)" % (len(differ), len(ordered_a)))
    else:
        print("same", "index document order")
    print("DIFFERENT" if failed else ("SAME CONTENT, DOCUMENT ORDER DIFFERS" if order_only else "IDENTICAL"))
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
