# Roadmap — the whole picture on one page

Start here. This page replaces reading `sprint-status.yaml`, `epics.md`, the deferred-work log and
the old proposals for status. Those files still exist because the BMAD tooling reads them; this
page is the plain version. **Update it whenever a Work Item changes state.**
Last documentation refresh: 2026-11-06. Guides (3.5), Docling conversion (9.1), and sample context preparation (3.7) are complete. Story 3.8 implements a current-agent draft handoff and offline acceptance. Story 3.9 adds guides to context bundles, an offline grounding check (`check-analysis`) and per-unit coverage (`analysis-status`), verified on a real 8-application + 1-deck slice (in review). The Lightspeed sample catalogue covers all 2,038 Java files; contextual publication and the full workflow (3.10–3.11) remain backlog. Automated provider adapters are deferred.

## What it is

A local server that gives a coding agent the Luciad SDK's own documentation, code samples and
guidance, with citations, so it stops inventing APIs. No network at serve time.

## Working now

- **Javadoc** is ingested: classes, methods, overloads, package text, relationships.
- **Java sample code** is ingested and linked to the API symbols it uses.
- **Allowlisted HTML guides and converted Markdown** are ingested and linked to APIs. Converted PDFs and slide decks are served as Guide records with original page/slide citations (9.2).
- **Sample context preparation** freezes retained source evidence and application/package structure in self-contained bundles. Grouping can be partial; it does not yet run model analysis.
- **Docling conversion** runs separately before ingest, converting PDF/PPTX to Markdown with local models. Offline worker packaging remains 9.3.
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

Decided 2026-11-02:

- Ingestion should retain what guides teach and how sample applications implement concepts across files and APIs.
- The original folder-based grouping decision is superseded by the verified 2026-11-04 import-reachability prerequisite. Launch roots seed application identities; imports, same-package peers and supported source/configuration references determine membership. The 2026-11-06 grouping fix retains Lucy defaults within the existing sample-preparation boundary. The analysis model explains the retained structure.
- The original paid-agent and LiteLLM/Ollama adapter requirements are retained as deferred work. On 2026-11-04 the owner chose the current coding agent directly for the initial handoff; 3.8 provides common draft instructions and offline `accept-analysis` instead of automated adapters.
- Generated explanations are reviewed in a batch before publication. Their source evidence and derived status remain visible.
- Preparation may use the selected provider. Deterministic compilation and serving stay offline and need no model/provider credentials.
- The contextual-ingestion amendment excludes webpage work. The owner subsequently restored the webpage as a separate deferred feature (11), without changing pipeline delivery. Docling conversion (9.1) remains done.

The `context/1` and `analysis-package/1` technical formats were owner-ratified on 2026-11-03. Story 3.7 is complete, including Gradle-host verification. Existing contract approvals remain valid.


Noted 2026-11-02:

- **3.8 pre-start check satisfied 2026-11-04:** the owner counted existing agent comparisons as the initial check and directed proceeding. Formal evaluation (10.1) remains incomplete. The owner also approved the current-agent handoff scope; automated provider requirements remain deferred.

## Next, in this order

The current grouping deliverable is the [unified Lightspeed 2024.0.07 catalogue](../_bmad-output/implementation-artifacts/analysis/lightspeed-2024.0.07-catalogue/catalogue.md): 218 applications, 34 feature/helper groups and 62 shared-helper groups, with purposes, member files and retained dependencies. All 2,038 Java files appear in named groups. The 175 launcher-unassigned files remain visible as that separate ownership status. This catalogue is validated preparation data; MCP serving does not consume it yet.

1. **Guides, PDFs and slide decks** (3.5 and Feature 9). A docling step converts PDF and PPTX
   files to markdown before ingest, recording the source file and page or slide for citations
   (9.1). The guides ingester (3.5) reads that markdown as guide records and links sections to
   the API symbols they mention, the way samples are linked (9.2). Docling's models are
   downloaded once; conversion then runs offline as its own worker, never in the serving image
   (9.3). Built: the conversion worker (9.1, `tools/docling-convert/`) and the guides ingester
   (3.5, allowlisted HTML and converted markdown) and converted-guide source kind and page/slide
   citations (9.2). Not built: 9.3. Approval metadata (3.3) can proceed alongside this source work.
2. **Contextual understanding** (3.7–3.11). Sample context preparation and frozen contracts (3.7) are complete. The current-agent handoff and offline draft acceptance (3.8) are implemented. Grounded analysis (3.9) adds guide units, an offline grounding report per candidate and a covered/stale/missing unit ledger; a real slice of 8 Lightspeed applications and one deck graded 26 of 41 claims grounded (15 withheld because member mentions do not cite a line naming their owner type) ([verification](../_bmad-output/implementation-artifacts/verification/STORY-3-9-VERIFICATION.md)). Stored retrieval and the complete resumable workflow (3.10–3.11) follow: preserve sample/application and guide context, analyze it, review frozen output, then store concepts and cross-file implementation explanations with code/API/section citations. Search, record fetch and relationships use the existing six tools. Configuration-aware grouping is verified on the owner-confirmed Lightspeed 2024.0.07 samples: 175 of 2,038 Java files remain unassigned, down from the correct 296-file baseline. All Java bytes, source IDs and example IDs are preserved; 195 XML/CFG/properties resources are newly retained (221 metadata total). Literal reflection, exact local type references and supported Lucy defaults contribute source evidence. Every membership change and the missing/ambiguous/unsupported configuration limits are recorded in [the verification](../_bmad-output/implementation-artifacts/verification/PRE-3-9-LUCY-CONFIGURATION.md). Providers, servlets and non-launcher context models remain separate; semantic analysis is still 3.9. Javadoc supplies API facts; the model does not invent verified APIs. This is normal guide/sample ingestion, not an optional detached utility. Partial/failing/review-waiting analysis must remain visible; Javadoc-only ingestion stays model-free.
3. **Approved practices and workflows** (3.3, 3.4, 3.6). "How we do it here" notes, written as
   markdown in git, approved by a person, then ingested with a quality label. Agents never write
   into the live index.
4. **Finish the server basics**, in this order: build checking (6.1, 6.2, 6.5: a build that
   breaks a rule must never report success or go live, including after an interrupted ingest),
   then rollback and keeping old builds (6.3), backups (6.4), and a citation on every result
   (7.2). 6.3 and 6.4 depend on 6.1 and 6.2.
5. **Package it to ship**: one image, a bundle you can carry to an offline machine, a CLI with
   proper exit codes (Feature 8).
6. **Check it on real tasks** (Feature 10): run the same coding tasks with and without the
   server and see what improves. It tells you what content to add next, so it can move earlier.

## Parked on purpose

- **Feature 11 — Local ingestion console and knowledge viewer.** A personal webpage on the same computer as the source folders and database: select/save folders, inspect material types, trigger Docling conversion as a separate step, run ingestion and inspect progress/failures. Browse stored knowledge through a searchable list and a focused, expandable relationship graph sharing item details. It operates the existing pipeline; no visual pipeline designer. Recorded as a deferred epic envelope, to be refined and scheduled separately.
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

- Member anchors are rebuilt from names, not read from the Javadoc `id=`. Citations can point to
  the wrong spot, and it has never been tested against real Luciad pages.
- Enum constants are stored as methods.
- Extraction edge cases: multi-paragraph descriptions are cut to the first, signatures can differ
  between old and new Javadoc layouts, a `<pre>` sample can be taken as a signature.
- Performance still needs real-corpus measurement. Shared catalog/relationship transactions and batched sample writes have been added; whole-file hashing memory remains a review concern.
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
| 3 | Samples, guides, contextual knowledge, workflows, practices | Samples, guides (3.5), and ratified/verified context preparation (3.7) done; 3.8 current-agent handoff implemented; 3.9 grounding check and status in review; 3.10–3.11 remain backlog; automated adapters deferred; next steps 1–3 |
| 4 | Search (exact + keyword) | Done; vector part parked |
| 5 | The MCP tools | Six tools work; some Work Items open for polish |
| 6 | Builds and activation | Minimum slice works; 6.1, 6.2, 6.5 not closed; 6.3, 6.4 left |
| 7 | Agent skill and citations | Skill and plugin shipped; citation guarantee left |
| 8 | Packaging for release | Not started |
| 9 | PDF and slide-deck conversion | 9.1 conversion worker and 9.2 guide citations done; 9.3 left |
| 10 | Measure it on real tasks | Not started |
| 11 | Local ingestion console and knowledge viewer | Separate deferred feature; refine before scheduling |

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
| Contextual-ingestion decision | [Approved proposal](../_bmad-output/planning-artifacts/sprint-change-proposal-2026-11-02.md) |
| Decision history | `_bmad-output/planning-artifacts/sprint-change-proposal-2026-10-02-…` (current), `archive/` (older) |

The dated proposals and reports are history, not competing specifications. `_bmad/` and
`.agents/` hold workflow tooling.

Story 9.2 implements validated converted-Guide provenance, source-kind search/display, lower-weight informal notes, and retained Markdown context for 3.9. Extraction coverage does not establish contextual analysis or enrichment completion. Schema/4 and content/2 require rebuilds; the owner approved the format on 2026-11-06. Current-agent draft acceptance is 3.8; semantic analysis/publication/orchestration remain 3.9-3.11 and automated provider execution is deferred; offline converter packaging remains Story 9.3.
