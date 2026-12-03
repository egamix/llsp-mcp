# Luciad Knowledge roadmap

This is the shared status page for Codex and Claude. It covers supported inputs, the configured
development index, and delivery order. The support and Work Item status below refer to `master`. The [sprint tracker](../_bmad-output/implementation-artifacts/sprint-status.yaml)
holds individual Work Item states. If a decision is missing, check the relevant chats and saved
notes from both agents and add the confirmed decision here. Last refreshed 2026-12-03.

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
- **Official sample descriptions and approved explanations.** Their publication and two-way
  retrieval are under development on a separate branch.
- **A resumable analysis run across the full corpus.** Commands prepare sources, accept drafts,
  check grounding, and report coverage. Work Item 3.11 coordinates the full workflow.
- **SDK JARs and decompiled classes.** Ingestion is unsupported. Decompiled output is parked as a
  future debugging source.

[Ingest and conversion instructions](server-guide.md)

## Local development index snapshot

The LuciadLightspeed 2024.0.07 development index was checked on 2026-12-03 against build
`b-a8f8520e8e41…`. This was built and deployed from the separate sample descriptions branch.
Its sample cards and published explanations are development results. For commands supported
on `master`, see the [server guide](server-guide.md).

| Material | What the configured build contains |
|---|---|
| Javadoc | 118,012 API records and 858 narrative records. The report lists 4,003 partial and 45 failed pages. |
| Java samples | 17,663 example records from 2,028 Java files. The other 10 files in the installed tree are `package-info.java` files. The application catalogue covers all 2,038 files. |
| HTML developer articles | All 929 articles in `docs/articles`, stored as 2,095 guide sections. |
| Official sample descriptions | 218 cards from `docs/samples.html`, linked to their Java entry points. |
| Training PDFs and decks | 424 guide sections from the Lightspeed and Lucy training PDFs with notes. The matching plain PDFs helped identify speaker notes. |
| Model-written explanations | 224 approved records, including 218 sample application summaries and six claims from the Lightspeed training guide. Broader capability-guide coverage remains open. |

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
- **Detailed pages for all 218 sample applications.** Build on the published summaries to explain
  which files work together and which helpers or configuration an app borrows from elsewhere.
  For example, the Lightspeed clustering sample uses `CountryClassifier` from the GXY clustering sample.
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
   evidence. The sprint tracker records 3.9 in review. [Pilot results](../_bmad-output/implementation-artifacts/verification/STORY-3-9-VERIFICATION.md)
2. **3.3 — Finish shared governance metadata.** Approval labels and technique tags are needed
   for approved workflows and practices in 3.4 and 3.6.
3. **3.10 — Publish approved explanations and verify two-way retrieval.** The separate development
   build serves an approved batch. Work Item 3.10 remains in the backlog on `master`.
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
release work. The release plan calls for separate serving and Docling worker images. Docling may
download models once before offline use.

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

## Requirements and evidence

- [Product requirements](../_bmad-output/planning-artifacts/prds/prd-luciad-mcp-2026-08-20/prd.md)
  and [Work Items](../_bmad-output/planning-artifacts/epics.md) define the scope and acceptance criteria.
- [Architecture decisions](../_bmad-output/planning-artifacts/architecture/architecture-luciad-mcp-2026-08-20/ARCHITECTURE-SPINE.md)
  and the [approved contextual-ingestion proposal](../_bmad-output/planning-artifacts/sprint-change-proposal-2026-11-02.md)
  record design agreements. See the [architecture diagram](design/architecture.html) for how the system fits together.
- [Verification records](../_bmad-output/implementation-artifacts/verification/) hold the checks and
  findings for individual Work Items.

## Historical material

The [original implementation brief](luciad-knowledge-mcp-implementation-brief.md),
[planning archive](../_bmad-output/planning-artifacts/archive/), and
[earlier module map](archive/luciad-module-map.svg) preserve earlier plans and diagrams. See the
[consolidated October decision record](../_bmad-output/planning-artifacts/sprint-change-proposal-2026-10-02-all-proposals-consolidated.md)
for the earlier first-proof changes.
