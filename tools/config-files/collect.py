"""Copy the SDK's configuration files into one folder for `cli ingest --config <folder>`.

Usage: python -I tools/config-files/collect.py <sdk-install> <out-folder>

Each file keeps its path relative to the install, which becomes its citation. The out folder is replaced.
Selected: Lucy and sample configuration (`config/`), sample resources that configure samples, SLD styles,
configuration files attached to the documentation articles, build scripts, `samples/index.xml` and the
launch scripts in the install root. Left out: data sets (GML schemas of data, GeoJSON, DAFIF text,
metadata samples), stylesheets, licence texts and anything over 512 KB.
"""
import pathlib
import shutil
import sys

MAX_BYTES = 512 * 1024

# (folder relative to the install, extensions; "" = the folder itself only, not its subfolders)
RULES = [
    ("config", {".cfg", ".xml", ".properties", ".xsd"}),
    ("samples/resources/samples", {".cfg", ".xml", ".properties", ".xsd", ".sld", ".json"}),
    ("samples/resources", {".sld"}),
    ("samples/src", {".xml", ".properties", ".cfg"}),
    ("docs/articles", {".cfg", ".xml", ".properties"}),
    ("build", {".xml", ".properties"}),
]
SINGLE_FILES = ["samples/index.xml"]
ROOT_EXTENSIONS = {".bat", ".sh"}


def selected(install: pathlib.Path):
    chosen = set()
    for folder, extensions in RULES:
        base = install / folder
        if not base.is_dir():
            continue
        for path in base.rglob("*"):
            if path.is_file() and path.suffix.lower() in extensions:
                chosen.add(path)
    for name in SINGLE_FILES:
        if (install / name).is_file():
            chosen.add(install / name)
    for path in install.iterdir():
        if path.is_file() and path.suffix.lower() in ROOT_EXTENSIONS:
            chosen.add(path)
    return sorted(p for p in chosen if p.stat().st_size <= MAX_BYTES)


def main(install: str, out: str) -> None:
    install_path, out_path = pathlib.Path(install).resolve(), pathlib.Path(out).resolve()
    if install_path in out_path.parents or out_path == install_path:
        sys.exit("the out folder must not be inside the install")
    if out_path.exists():
        shutil.rmtree(out_path)
    files = selected(install_path)
    for path in files:
        target = out_path / path.relative_to(install_path)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(path, target)
    counts = {}
    for path in files:
        counts[path.suffix.lower()] = counts.get(path.suffix.lower(), 0) + 1
    print(f"{len(files)} files copied to {out_path}: " + ", ".join(f"{n} {e}" for e, n in sorted(counts.items())))


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
