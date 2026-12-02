# Roadmap — the whole picture on one page

Start here for ingestion capabilities, corpus coverage, delivery order and parked ideas. Check the
sprint tracker, the relevant Work Item and any unmerged feature branches before reporting progress.
Use the configured build's ingestion report and catalogue to verify what's actually loaded.
**Update this page when ingestion capabilities, corpus coverage, the delivery order or a Work Item's
status changes.** Last refreshed 2026-12-02.

## What it is

A local server that helps a coding agent write correct Luciad code. The goal agreed on 2026-11-06
is to cover the whole SDK and its related documentation, then use a model to explain how the SDK
works. Serve those explanations through MCP with citations to the original files, lines, sections
or slides. Serving runs offline.

## What can be ingested

### Ingest now

- **Luciad Javadoc HTML** goes in directly.
- **Java sample code and training exercises** go in as Java examples.
- **HTML guides and tutorials** go in through the guide allowlist. This includes all 929 Lightspeed
  articles.
- **Markdown guides** go in through the guide allowlist.
- **Sample configuration files** (`.cfg`, `.xml`, `.properties`) are retained during preparation as
  sample-analysis context only.

### Convert first

- **PDFs and PowerPoint decks** go in as guides after Docling converts them to Markdown. Add the
  converted files to the guide allowlist.

### Still to build

- **Team workflow recipes and engineering practices.** Their text can already go in as Markdown
  guides. Import as approved recipes or practices is still pending (3.3, 3.4, 3.6).
- **Generated explanations of whole sample apps.** The app can prepare and check them. Publishing
  them with two-way API links is still pending (3.10).
- **SDK JARs and decompiled classes.** Ingestion is unsupported. Decompiled output is parked as a
  future debugging source.

[Ingest and conversion instructions](server-guide.md)

## What's actually ingested

Snapshot checked 2026-12-02 for the installed LuciadLightspeed 2024.0.07 SDK. The configured index
comes from `application.yaml` (`app/build/story-9-2-index`, build `b-33844215c3cd…`). The separate
comparison index lives at `D:/tmp/luciad-full/luciad-index` (build `b-49ec41e2fdb1…`).

| Material | What the saved builds contain | What's missing |
|---|---|---|
| Javadoc | Both contain 118,012 API records and 858 narrative records. | The report records 4,003 partial and 45 failed pages. Full extraction coverage remains open. |
| Java samples | The configured build has **zero sample records**. The comparison build has examples from **2,028 Java files**, linked to the APIs they use. | The installed sample tree contains **2,038 Java files**. The 10 absent from the comparison build are `package-info.java` files. The application catalogue covers all 2,038 files. |
| HTML developer articles | Both contain **zero of the 929 articles** in `docs/articles`. | Include the article tree in the guide input and update `guides-allowlist.txt`. Work Item 3.5 already supports HTML ingestion and API linking. |
| Training PDFs and decks | Both contain **424 guide sections** from the Lightspeed and Lucy PDFs with notes. The matching plain PDFs were used to identify notes. | The corpus includes all training PDFs and PPTX files as they become available. Offline converter packaging remains 9.3. |
| Team workflows and engineering practices | Planned inputs. | Add approval metadata (3.3) and import Markdown/YAML recipes and practices (3.4, 3.6). |
| Model-written SDK explanations | An eight-app, one-deck pilot produced saved explanations and evidence checks. | Publish reviewed explanations to the index (3.10), then run the full corpus through the resumable workflow (3.11). |

The two small training exercise projects were inventoried as low-value examples. Docling runs
before ingestion and converts training PDFs and PPTX to Markdown. Guide records retain citations
to the original page or slide. [Source inventory](../_bmad-output/implementation-artifacts/spike-9-1-docling-conversion.md) · [Deck verification](../_bmad-output/implementation-artifacts/verification/STORY-9-2-REAL-DECK-VERIFICATION.md) · [Guide input setup](server-guide.md)

The Claude Code and Codex plugin uses six read-only MCP tools over HTTP or stdio. Exact and
keyword search, record fetch, API checks and relationship lookup work on the active build. New
builds are validated before switching the active pointer. [Plugin setup](../README.md)

## What the app should produce

- **Capability guides** for things such as clustering, expression styling and editing. Explain when
  to use the capability, which classes and methods to call, the order of operations, common
  pitfalls, and which articles and samples show it. Cite the evidence for each explanation.
- **Pages for all 218 sample applications.** Explain what each demonstrates, which files work
  together, and which helpers or configuration it borrows from elsewhere. For example, the
  Lightspeed clustering sample uses `CountryClassifier` from the GXY clustering sample.
- **A browsable SDK capability map.** Let someone find a capability using their own terms and
  follow it to a guide, a working sample and the exact Javadoc. Links work both ways. Starting from
  an API class or method also finds the explanations and sample implementations that use it.

The Lightspeed [sample catalogue](../_bmad-output/implementation-artifacts/analysis/lightspeed-2024.0.07-catalogue/catalogue.md)
is preparation data for those pages. It lists 218 applications, 34 feature/helper groups and 62
shared-helper groups. All 2,038 Java files appear in named groups. Of these, 175 have no assigned
launcher and remain marked accordingly. Launchers, imports and supported Lucy configuration
establish membership before analysis. [Grouping evidence](../_bmad-output/implementation-artifacts/verification/PRE-3-9-LUCY-CONFIGURATION.md) · [Two-way linking requirement](../_bmad-output/planning-artifacts/epics.md#story-310-store-and-retrieve-contextual-knowledge-through-the-six-tools)

## Agreed order

The guide ingester (3.5), conversion and guide citations (9.1–9.2), application preparation (3.7)
and current-agent handoff (3.8) are complete. Loading the full article and sample inputs uses the
existing ingestion path. The order for the model-written explanations is **3.9 → 3.3 → 3.10 → 3.11**.

1. **3.9 — Finish checking explanations against the source.** The merged pilot checked eight
   Lightspeed apps and one deck. It accepted 26 of 41 statements and held back 15 with insufficient
   evidence. The sprint tracker records 3.9 in review. The follow-up branch now counts applications
   made entirely of shared files and tracks stale reports after indirect helper or configuration
   changes. Its SDK checks listed 218 applications and 424 guide sections. [Pilot results](../_bmad-output/implementation-artifacts/verification/STORY-3-9-VERIFICATION.md) · [Follow-up verification](../_bmad-output/implementation-artifacts/spec-3-9-analysis-status-fixes.md)
2. **3.3 — Record human approval.** Attach approval to reviewed batches before publication. This
   also enables the approved workflows and practices in 3.4 and 3.6.
3. **3.10 — Publish explanations and two-way links.** Make approved explanations searchable,
   fetchable and linked to evidence through the six existing MCP tools. This is the agreed
   publishing path. Importing model-written Markdown through `--guides` was a proposed shortcut.
4. **3.11 — Run and resume the full workflow.** Prepare sources, analyze, check evidence, pause for
   review and publish. Reuse unchanged analysis and report anything missing or stale. The current
   coding agent writes drafts. Compilation, serving and Javadoc-only ingestion stay model-free.

**Prove the benefit on real coding tasks (Feature 10).** Compare the same weaker model, such as
Haiku, with MCP and with local files, using the same tasks, SDK and Gradle build loop. Check actual
behavior, correctness, effort and time. Keep clustering and expression styling as evaluation cases
with the shipped solutions withheld. The saved pilots did not establish a clear MCP advantage.
In expression styling, the local agent found the HTML tutorial missing from the index and used the
requested mechanism. Some held-out snippets surfaced in earlier search results, so the comparison
needs a clean rerun. The November 6 results are saved in `D:/tmp/clustering-compare`. Formal
evaluation (10.1–10.4) remains open. [Comparison setup and earlier pilots](compare-luciad-approaches.md) · [Held-out paths](../_bmad-output/implementation-artifacts/spec-3-9-grounded-knowledge.md)

**Content and demonstrated value come before remaining hardening.** Build validation (6.1, 6.2,
6.5) precedes rollback/retention (6.3) and backups (6.4). Citation coverage (7.2), offline server
packaging and CLI exit codes (Feature 8), and packaging the Docling worker and models (9.3) remain
release work. Docling may download models once before offline use.

## Parked on purpose

- **Decompiled SDK classes for debugging.** Import externally decompiled files alongside a manifest
  identifying the original JAR. Retrieve them as secondary evidence for stack traces and behavior
  the docs leave unclear. Use the documented API catalogue to choose APIs for generated code.
  Parked pending a licence check, an AD-10 amendment, an evidence format and a small pilot.
- **Clickable source citations.** Keep imported original documents and their assets so a citation
  can open the exact original page or section, even after the input folder moves.
- **Feature 11 — Local ingestion console and knowledge viewer.** A separate webpage for choosing
  source folders, running conversion and ingestion, seeing progress and failures, and browsing
  stored knowledge in a searchable list and expandable relationship graph.
- **Automated analysis providers.** Paid-agent execution and local LiteLLM/Ollama adapters are
  deferred. The current agent writes drafts through the 3.8 handoff.
- **Vector / semantic search** (4.3–4.5). Exact match plus keyword search works. Revisit only if
  real tasks show it misses things.
- **Other ideas.** Broader technique tags, specialized guide/concept tools, cross-version lookup
  and migration, a multi-SDK plugin framework, conversation mining and automatic promotion of
  learnings remain deferred. Reviewed corrections from failed coding tasks belong to 10.4.
- **Retired training design.** The separate `Training` record type, dedicated training tools
  (5.3c) and network-enabled ingest image (8.4) were replaced by conversion into guides.

[Deferred-work log](../_bmad-output/implementation-artifacts/deferred-work.md)

## Known gaps

- The November review recorded short PDFs losing text, invalid converter paths reporting success,
  qualified guide-to-Javadoc links losing the exact overload, and a test that misses periodic
  database commits.
- Older extraction findings are in the deferred-work log. The current coverage baseline comes
  from the saved index report above. Real-corpus performance, complete citations and consistent
  CLI exit codes remain open.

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
| 3 | Samples, guides, SDK explanations, workflows, practices | Importers and preparation work. Full article load pending. 3.9 in review, then 3.3, 3.10 and 3.11. Team recipes and practices remain in backlog. |
| 4 | Search (exact + keyword) | Done; vector part parked |
| 5 | The MCP tools | Six tools work; some Work Items open for polish |
| 6 | Builds and activation | Minimum slice works; 6.1, 6.2, 6.5 not closed; 6.3, 6.4 left |
| 7 | Agent skill and citations | Skill and plugin shipped; citation guarantee left |
| 8 | Packaging for release | Not started |
| 9 | PDF and slide-deck conversion | 9.1 conversion worker and 9.2 guide citations done; 9.3 left |
| 10 | Measure it on real tasks | Local-file comparison pilots ran. Formal evaluation remains open. |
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
