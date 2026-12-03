<!-- graft:start -->
## Graft — repo context graph

This repo is indexed in `graft/`: small linked markdown nodes that explain each
system and carry exact file:line spans, kept in sync with the code through git.

For ANY task here — understanding how something works, finding where code lives,
or scoping a change — get context from the graph before grepping or opening
source files. Re-ask freely (it's cheap) and reuse literal identifiers you
already have (symbol, error string, file name) as the query. New to this repo?
Run `graft map` first — a token-budgeted orientation (dir clusters, hubs,
hotspots), no LLM, no key.

- Run `graft ask "<your question>" --source` → ranked nodes with the relevant
  code spans inlined (each hit's ≤8-line crux by default; `--full` for whole
  definitions when the crux isn't enough). Match the tool to the task shape:
  for understanding or editing, the top node IS the answer — cite its
  `covers:` file:line spans and edit straight from `--source`. For
  exhaustive tasks ("every occurrence / every caller of this pattern"), ranked
  results are top-N, not complete — run `graft grep "<literal>"` instead
  (exhaustive over indexed files, grouped by enclosing symbol), falling back
  to raw `grep -rn` only for unindexed files.
- `graft skeleton <file>` → every definition's signature + span, ~10× cheaper
  than reading the file; use it to skim an API surface.
- `graft callers <symbol>` gives precomputed, exact edges — who calls this.
  Add `--direction out` for what it calls, or `--depth N` to walk
  transitively for the full blast radius. For structural questions, skip
  ranking and use this directly.
- Or browse: `graft/INDEX.md` lists every node; follow the links.
- Monorepos and folders of multiple repos rank fairly across sub-projects —
  hits carry `[scope/]` labels naming which one they're from. Narrow with
  `graft ask "<task>" --in <scope>/` once you know where you're working.

If a returned span is truncated ("+N more lines"), open the file at that exact
range before finalizing. Only open source files when a node genuinely lacks a
needed detail, and then at the exact file:line the node points to — never
re-read whole files.

After big code changes, refresh the graph with `graft build` (deterministic,
no API key, $0).
<!-- graft:end -->

## Project status and decisions

- Read `docs/roadmap.md` before answering questions about ingestion, scope, current work, planned work or parked ideas. It covers both ingestion capabilities and the saved index snapshot.
- Check `_bmad-output/implementation-artifacts/sprint-status.yaml` and unmerged branches for current Work Item status. Use the configured build's ingestion report for actual coverage.
- When an agreed decision is missing or sources disagree, check the relevant Codex and Claude project notes before answering. Record the confirmed decision in the existing roadmap and link its evidence there. Use the roadmap for project summaries in either agent.

## Search changes

- Treat a failed search query as a regression example. Diagnose the underlying retrieval problem before editing. Fix the general behavior and verify it on several different real queries. Add query-specific or topic-specific rules only when the user explicitly asks for that behavior.

## Story commits

- Work on the story's feature branch and commit each cohesive, substantial change separately as it is completed and verified.
- Keep related tests with their implementation and order commits by dependency. Avoid both a single end-of-story commit and a commit for every tiny edit.
- A build workflow's final commit records only remaining changes. Preserve the story's existing commits; do not squash them unless the user explicitly requests it.
