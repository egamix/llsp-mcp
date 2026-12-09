# Local inputs (not in git)

Everything in this folder except this file is ignored by git. It holds build inputs that must not be
committed: they are confidential (training decks) or derived from proprietary Luciad documentation.
If a folder below is missing on this machine, the build runs without it.

| Folder | What it is | How it is used |
|---|---|---|
| `picture-descriptions/` | 1,506 written picture descriptions (`batch-01.jsonl` .. `batch-38.jsonl`), one JSON line per picture, keyed by the picture file's SHA-256. Written by Sonnet on 2026-12-09 for Javadoc, article, sample-thumbnail and training-deck pictures. | `cli ingest ... --picture-descriptions local/picture-descriptions`. Each description is added to the picture's block on the page that shows it. See [server guide](../docs/server-guide.md). |
| `decks/` | The Lightspeed and Lucy training decks (with notes), converted to Markdown by Docling on 2026-12-08, with their `<name>.pictures` folders (130 + 47 slide pictures) and `conversion-report.json`. Confidential. | Copy the `.md` files and their `.pictures` folders into the guide root passed to `--guides`, and allowlist the `.md` files in `guides-allowlist.txt` ([server guide](../docs/server-guide.md#converted-pdf-and-slide-deck-guides)). |
