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

## Default workflow

- **Open work comes first.** `docs/roadmap.md` starts with an "Open work" list of important unfinished tasks the owner wants finished. Read it before planning or picking new work, offer its items before new ideas, and keep it current: a merge that finishes, drops or changes the state of one of its items updates the list. Do not delete a branch the list names. Its "Left for a stronger model" items are not for ordinary sessions: take one only when the owner asks for it by name, or when you are a model newer than Claude Opus 5.5 and the owner agrees.
- For status and planning questions, git history on `master` is the source of truth. Read `git log --first-parent master` first, then `docs/roadmap.md` and the sprint tracker; where they disagree with git, git wins. Use the configured build's ingestion report when asked what is loaded.
- For a routine code change, find the relevant code, make the change, and run the smallest check that verifies the result. Broaden verification when the change affects more behavior or a check reveals a specific problem.
- Treat a failed search query as a regression example. Diagnose the underlying retrieval problem before editing. Fix the general behavior and verify it on several different real queries. Add query-specific or topic-specific rules only when the user explicitly asks for that behavior.
- Run a formal BMAD workflow when the user asks for one. Skip separate specs, review rounds, subagents, progress narration, and routine approval checkpoints on small tasks. Make reversible implementation decisions and keep moving.
- A merge that changes a Work Item's status, including tests and pilots that do part of one, updates `_bmad-output/implementation-artifacts/sprint-status.yaml` (status, note and `last_updated`) in the same merge as the roadmap.
- Embedding runs cost about 45 minutes of GPU for the full SDK. Before `cli embed`, seed the `--out` folder with saved
  vectors (copy the `.vectors` folder of the staging folder the build came from) so only changed passages are embedded.
  Re-embedding everything (`--new-text-vectors`, or a run that `embed` stops with `TEXT_VECTORS_LARGE_RUN`) needs the
  owner's OK first, and so does a different embedding model or Ollama minor or major version. To measure or profile
  `embed`, use a sample of a few thousand passages. A brief for another session or subagent that may run `embed` must
  repeat this rule.
- When a missing or disputed decision affects the answer, check the relevant Codex and Claude project notes. Record confirmed project decisions in `docs/roadmap.md` and link the evidence.

## Story commits

- Work on the story's feature branch and commit each cohesive, substantial change separately as it is completed and verified.
- Keep related tests with their implementation and order commits by dependency. Avoid both a single end-of-story commit and a commit for every tiny edit.
- A build workflow's final commit records only remaining changes. Preserve the story's existing commits; do not squash them unless the user explicitly requests it.
