# docling conversion worker (Story 9.1)

Converts PDF and PPTX files into markdown that the guides ingester reads. It runs before
`cli ingest`, outside the Java build, and is never part of the serving image.

## Install

Python 3.13. Keep the virtual environment outside the repository.

```bash
uv venv --python 3.13 D:/tmp/docling-venv
uv pip install --python D:/tmp/docling-venv/Scripts/python.exe -r tools/docling-convert/requirements.txt
```

## Download the models once

This is the only step that uses the network. Run it on a machine with internet access and copy
the folder (about 730 MB) to the machine that converts.

```bash
D:/tmp/docling-venv/Scripts/python.exe tools/docling-convert/convert.py download-models --models D:/tmp/docling-models
```

## Convert

```bash
D:/tmp/docling-venv/Scripts/python.exe tools/docling-convert/convert.py convert --in "D:/luciad training/2. Presentation" --out D:/tmp/guides-converted --models D:/tmp/docling-models
```

- Network access is blocked inside the process. A missing model exits with code 2 and prints the
  download command.
- `X (with notes).pdf` next to `X.pdf`: only the notes version is converted. Text that is not on the
  plain page goes into a `<!-- notes -->` … `<!-- /notes -->` block for that page.
- One markdown file per source, with a YAML header (source, SHA-256, source kind, converter, model
  hashes) and a `<!-- page: N -->` or `<!-- slide: N -->` marker before each page.
- Pictures on a page (Story 9.4) are saved as PNG files in `<name>.pictures/` beside the markdown,
  named by page or slide (`page-0011-1.png`), and referenced by a `![caption](<file>)` line under
  that page's marker, placed by height on the page. A picture at the same place on at least half
  the pages (a logo) and one whose larger side is at most 64 points are left out. The text lines are
  the same as without pictures. `conversion-report.json` counts kept, repeated and icon pictures.
- Rerunning skips files whose source, notes baseline and converter are unchanged and leaves their
  markdown byte-identical.
- `conversion-report.json` in the output folder lists each file as `CONVERTED`, `UNCHANGED` or
  `FAILED` with a reason. Exit code 1 if any file failed; the others are still converted.
- Do not commit the output. The training decks are confidential and for internal use only.

## Tests

```bash
D:/tmp/docling-venv/Scripts/python.exe -m unittest discover -s tools/docling-convert
```

Set `DOCLING_MODELS` to the models folder to also run the PDF pipeline test.
