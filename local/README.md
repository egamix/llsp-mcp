# Local inputs (not in git)

Everything in this folder except this file is ignored by git. It holds build inputs that must not be
committed: they are confidential (training decks) or derived from proprietary Luciad documentation.
If a folder below is missing on this machine, the build runs without it.

| Folder | What it is | How it is used |
|---|---|---|
| `picture-descriptions/` | 1,506 written picture descriptions (`batch-01.jsonl` .. `batch-38.jsonl`), one JSON line per picture, keyed by the picture file's SHA-256. Written by Sonnet on 2026-12-09 for Javadoc, article, sample-thumbnail and training-deck pictures. | `cli ingest ... --picture-descriptions local/picture-descriptions`. Each description is added to the picture's block on the page that shows it. See [server guide](../docs/server-guide.md). |
| `config/` | SDK configuration files under their install paths (540 files: Lucy add-on lists and `.cfg`, sample configuration, properties, schemas, SLD styles, build and launch scripts), copied 2026-12-14 by `tools/config-files/collect.py`. | `cli ingest ... --config local/config`. |
| `guides/` | The guide root for `--guides`: copies of the SDK's HTML articles (`articles/`) and sample page with thumbnails (`docs/`), the Lightspeed and Lucy training decks converted by Docling on 2026-12-08 (`.md` with their `.pictures` folders, 130 + 47 slide pictures; confidential), and `guides-allowlist.txt`. 252 MB. | `cli ingest ... --guides local/guides` (and `cli embed ... --guides local/guides` for picture vectors). |
| `idea-groups/` | 3.12 grouping: `work/` (the bundle's `catalog.sqlite` copy, dumped vectors, `units.json`, `pictures.json`, `groups-B.json`) and `groups-to-review.md`, which quotes picture descriptions. Build `b-65e0e2254119…`, 2026-12-09. About 1.3 GB. | `tools/idea-groups/` (see `_bmad-output/implementation-artifacts/verification/3-12-grouping-test/README.md`); accepted groups are input to 3.9. |
| `analysis/` | 3.9: `context/<digest>/` is the frozen bundle of samples and `local/guides` (`cli prepare-context`, 2026-12-09). `ideas/` holds the pilot draft builder `ideas.py`, `carried.json` (224 approved claims re-cited to this bundle), `draft.json`, `selection.json`, `recipe.txt`, `candidates/` and `analysis-approval.json` (owner `grounding-check`). | `cli ingest ... --analysis-context local/analysis/context/<digest> --analysis-package local/analysis/ideas/candidates/<digest>.json --analysis-approval local/analysis/ideas/analysis-approval.json` |
