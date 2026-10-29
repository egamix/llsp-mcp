# Roadmap — where the project is

The plain version of `sprint-status.yaml` and `epics.md`. Those two files are still the
machine records the BMAD tooling reads; this page is the one to read. Last checked against
the code: 2026-10-29.

## What it is

A local server that gives a coding agent the Luciad SDK's own documentation, code samples and
guidance, with citations, so it stops inventing APIs. No network at serve time.

## Working now

- **Javadoc** is ingested: classes, methods, overloads, package text, relationships.
- **Java sample code** is ingested and linked to the API symbols it uses.
- **Six tools** over HTTP or stdio: `search_knowledge`, `resolve_symbol`, `get_record`,
  `get_relationships`, `check_symbols`, `index_status`.
- **Builds** are immutable. A new build is checked, then switched on in one step. A bad build
  never replaces a good one.
- **Plugin** for Claude Code and Codex, with a skill that tells the agent how to use the tools.
- **Docs** are cleaned up: README, `docs/server-guide.md`, `docs/contracts/` for the tool schemas.

## Next, in this order

1. **Guides, PDFs and slide decks** (Work Items 3.5, and the old Feature 9 in a simpler form).
   Convert the files to markdown with docling on a machine with internet, drop the markdown in
   a folder, and the ingester reads it. Section text gets linked to the API symbols it mentions,
   the same way samples are. Not built: the guides ingester is an empty stub.
2. **Approved practices and workflows** (3.3, 3.4, 3.6). "How we do it here" notes, written as
   markdown in git, approved by a person, then ingested with a quality label. Agents never
   write into the live index.
3. **Finish the server basics**, in this order: close out build checking (6.1, 6.2, 6.5: a
   build that breaks a rule must never report success or go live, including after an
   interrupted ingest), then roll back to the previous build and keep old ones (6.3), backups
   (6.4), and a citation on every result (7.2). 6.3 and 6.4 depend on 6.1 and 6.2. If the
   server goes onto the shared team host soon, move this step first.
4. **Package it to ship**: one image, a bundle you can carry to an offline machine, a CLI
   with proper exit codes (Feature 8).
5. **Check it on real tasks** (Feature 10): run the same coding tasks with and without the
   server and see what actually improves. This tells you what content to add next, so it can
   move earlier if you want.

## Parked on purpose

- **Vector / semantic search** (4.3–4.5). Keyword search plus exact symbol match works. Revisit
  only if real tasks show it misses things.
- **Extra tool names** for guides, training and concepts (5.3b, 5.3c, 5.3d). The six existing
  tools already cover them.
- **A separate network-enabled image for decks** (8.4) and the formal docling feature (9.1–9.3).
  Replaced by step 1 above if you agree.
- **Decompiled SDK classes as debugging evidence.** An idea, not planned. Needs a pilot, a new
  record class kept apart from supported-API knowledge, and a licence check. Details in
  `_bmad-output/implementation-artifacts/deferred-work.md`.

## Decoding the old numbering

| Feature | What it is | State |
|---|---|---|
| 1 | Project skeleton, ingest command | Done |
| 2 | Javadoc extraction and storage | Done |
| 3 | Samples, guides, workflows, practices | Samples done; rest is step 1 and 2 above |
| 4 | Search (exact + keyword) | Done; vector part parked |
| 5 | The MCP tools | Six tools work; some Work Items are still open for polish |
| 6 | Builds and activation | Minimum slice works; build checking (6.1, 6.2, 6.5) not fully closed; rollback and backup (6.3, 6.4) left |
| 7 | Agent skill and citations | Skill and plugin shipped; citation guarantee left |
| 8 | Packaging for release | Not started |
| 9 | Training decks | Parked; folded into step 1 |
| 10 | Measure it on real tasks | Not started |
