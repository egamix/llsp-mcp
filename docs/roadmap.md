# Roadmap — the whole picture on one page

Start here. This page replaces reading `sprint-status.yaml`, `epics.md`, the deferred-work log and
the old proposals for status. Those files still exist because the BMAD tooling reads them; this
page is the plain version. **Update it whenever a Work Item changes state.**
Last checked against the code: 2026-10-29.

## What it is

A local server that gives a coding agent the Luciad SDK's own documentation, code samples and
guidance, with citations, so it stops inventing APIs. No network at serve time.

## Working now

- **Javadoc** is ingested: classes, methods, overloads, package text, relationships.
- **Java sample code** is ingested and linked to the API symbols it uses.
- **Six tools** over HTTP or stdio: `search_knowledge`, `resolve_symbol`, `get_record`,
  `get_relationships`, `check_symbols`, `index_status`.
- **Builds** are immutable. A new build is checked, then switched on in one step. A bad reload
  keeps the old build; a bad cold start fails clearly.
- **Plugin** for Claude Code and Codex, with a skill that tells the agent how to use the tools.

## Owner decisions

Decided 2026-10-29:

- New content comes before server hardening.
- Feature 9 is rewritten: docling converts PDF and PPTX files to markdown before ingest, and the
  result is stored as guides. The separate `Training` record type, training tools (5.3c) and the
  network-enabled ingest image (8.4) are dropped.
- All PDF and PPTX material goes in. Docling may download its models once on a machine with
  internet.

Noted 2026-11-02:

- **Before starting 3.8** (contextual analysis with a model, on branch
  `codex/story-3-7-application-context`): ask the owner whether to run a small first round of the
  real-task check (10.1) first. 3.8–3.11 are the expensive part, and nobody has measured yet
  whether the ingested guides and samples help agents. Details: `epics.md`, "Before starting
  Story 3.8".

## Next, in this order

1. **Guides, PDFs and slide decks** (3.5 and Feature 9). A docling step converts PDF and PPTX
   files to markdown before ingest, recording the source file and page or slide for citations
   (9.1). The guides ingester (3.5) reads that markdown as guide records and links sections to
   the API symbols they mention, the way samples are linked (9.2). Docling's models are
   downloaded once; conversion then runs offline as its own worker, never in the serving image
   (9.3). Built: the conversion worker (9.1, `tools/docling-convert/`). Not built: the guides
   ingester is an empty stub.
2. **Approved practices and workflows** (3.3, 3.4, 3.6). "How we do it here" notes, written as
   markdown in git, approved by a person, then ingested with a quality label. Agents never write
   into the live index.
3. **Finish the server basics**, in this order: build checking (6.1, 6.2, 6.5: a build that
   breaks a rule must never report success or go live, including after an interrupted ingest),
   then rollback and keeping old builds (6.3), backups (6.4), and a citation on every result
   (7.2). 6.3 and 6.4 depend on 6.1 and 6.2.
4. **Package it to ship**: one image, a bundle you can carry to an offline machine, a CLI with
   proper exit codes (Feature 8).
5. **Check it on real tasks** (Feature 10): run the same coding tasks with and without the
   server and see what improves. It tells you what content to add next, so it can move earlier.

## Parked on purpose

- **Vector / semantic search** (4.3–4.5). Exact match plus keyword search works. Revisit only if
  real tasks show it misses things.
- **Extra tool names** for guides and concepts (5.3b, 5.3d). The six tools cover them. Training
  tools (5.3c) are retired.
- **A broad tag vocabulary, cross-version migration tools, a multi-SDK plugin framework,
  conversation mining and automatic promotion of learnings.** Each needs a measured need first.
- **Clickable citations** that open a retained copy of the original page and anchor.
- **Decompiled SDK classes as debugging evidence.** An idea, not planned. Needs a pilot, a
  separate record class kept apart from supported-API knowledge, an AD-10 amendment and a
  licence check.

Details for the last two: `_bmad-output/implementation-artifacts/deferred-work.md`.

## Known gaps

Recorded in code reviews and not rechecked since, so some may be fixed.

- Checkpoint files can be torn by a crash, and two simultaneous ingests are not guarded.
- Member anchors are rebuilt from names, not read from the Javadoc `id=`. Citations can point to
  the wrong spot, and it has never been tested against real Luciad pages.
- Enum constants are stored as methods.
- Extraction edge cases: multi-paragraph descriptions are cut to the first, signatures can differ
  between old and new Javadoc layouts, a `<pre>` sample can be taken as a signature.
- Unmeasured performance: one SQLite write per record, whole files held in memory when hashing.
- Every CLI failure returns the same exit code (Work Item 8.3).

## Open decisions (the B items)

- **B1** Which hardware and corpus performance is measured on.
- **B2** What retrieval quality counts as good enough.
- **B3** Legal sign-off on distributing the corpus and index.
- **B4** Who approves practices.
- **B5** JDK 21 or 25.
- **B6** The test protocol for the real-task check (10.1).

## Decoding the old numbering

| Feature | What it is | State |
|---|---|---|
| 1 | Project skeleton, ingest command | Done |
| 2 | Javadoc extraction and storage | Done |
| 3 | Samples, guides, workflows, practices | Samples done; rest is steps 1 and 2 |
| 4 | Search (exact + keyword) | Done; vector part parked |
| 5 | The MCP tools | Six tools work; some Work Items open for polish |
| 6 | Builds and activation | Minimum slice works; 6.1, 6.2, 6.5 not closed; 6.3, 6.4 left |
| 7 | Agent skill and citations | Skill and plugin shipped; citation guarantee left |
| 8 | Packaging for release | Not started |
| 9 | PDF and slide-deck conversion | 9.1 conversion worker done; 9.2 and 9.3 left |
| 10 | Measure it on real tasks | Not started |

## Where the detail lives

| What | Where |
|---|---|
| Install the plugin | [README](../README.md) |
| Build, ingest, run the server | [server-guide.md](server-guide.md) |
| How agents use the six tools | `plugins/luciad/skills/luciad-sdk/` (skill and `references/tools.md`) |
| Build and contribute | [development-guide.md](development-guide.md) |
| Tool schemas, examples, contract changes | [contracts/](contracts/README.md) and its `CHANGELOG.md` |
| Diagrams | [diagrams/](diagrams/what-luciad-mcp-does.svg), [design/architecture.html](design/architecture.html), [design/architecture.md](design/architecture.md) |
| Requirements | `_bmad-output/planning-artifacts/prds/…/prd.md` |
| Architecture decisions (the Spine) | `_bmad-output/planning-artifacts/architecture/…/ARCHITECTURE-SPINE.md` |
| Full epic and story text | `_bmad-output/planning-artifacts/epics.md` |
| Machine-readable status | `_bmad-output/implementation-artifacts/sprint-status.yaml` |
| Deferred work and review findings | `_bmad-output/implementation-artifacts/deferred-work.md` |
| Per-story evidence logs | `_bmad-output/implementation-artifacts/verification/` |
| Original briefs | [implementation brief](luciad-knowledge-mcp-implementation-brief.md), `_bmad-output/planning-artifacts/briefs/` |
| Decision history | `_bmad-output/planning-artifacts/sprint-change-proposal-2026-10-02-…` (current), `archive/` (older) |

The dated proposals and reports are history, not competing specifications. `_bmad/` and
`.agents/` hold workflow tooling.
