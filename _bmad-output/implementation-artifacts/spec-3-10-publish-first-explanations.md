---
title: 'Publish the first cited Luciad explanation batch'
type: 'feature'
created: '2026-12-02'
status: 'in-progress'
route: 'dispatch'
story_key: '3-10-store-and-retrieve-contextual-knowledge'
baseline_commit: 'cf2a36fbc1ba862cdcf06c871872b001f9e4b6ba'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md']
---

<frozen-after-approval reason="human-owned intent">

## Intent

Today the configured index lacks SDK samples, HTML tutorials and AI-written explanations. A coding agent should find approved explanations in the running MCP app, then follow citations to sources and API links in either direction.

Load LuciadLightspeed 2024.0.07 samples and HTML tutorials with the existing Javadoc and converted decks. Publish the selected batch through the existing immutable build and activation flow. Write the operator's approval against the frozen package, context and evidence digests. Human review of the batch is required for publication.

## Boundaries & Constraints

Keep this pass to one batch and the existing six tools. Use the existing 3.9 grounding rules, deterministic exact API resolution, original source citations, and offline serving. Represent explanations as derived content with approval provenance. Preserve existing lookup behavior and evidence for ambiguous or unresolved mentions. Use versioned storage and tool contracts for the new content and relationship family. Defer test runs and the real coding task at the user's request. The normal build and activation validators still run as part of publishing.

## I/O & Edge-Case Matrix

| Input | Expected result |
|---|---|
| Approved grounded batch with matching source bytes | Search by topic, fetch bounded explanation and citations, traverse exact links from API to explanation and back. |
| Missing approval, changed evidence, unsupported claim or incompatible format | Reject publication and keep the previous active build available. |

</frozen-after-approval>

## First Batch

`b6f815d33830c6eab98cbb080f125bdfaa8b530d438f60d2641eb7f7d90531da` contains seven claims that passed 3.9 grounding. It covers decoding data and adding layers, layer factories, custom stylers and style-collector submission. Two claims connect the training deck to thematic and animated styling or to the geoid and thematic layer factories. [Candidate package](analysis/lightspeed-2024.0.07-grounded-slice/b6f815d33830c6eab98cbb080f125bdfaa8b530d438f60d2641eb7f7d90531da.json) · [Readable draft](analysis/lightspeed-2024.0.07-grounded-slice/draft-deck.json)

## Code Map

- `app/cli` `IngestCommand`, `IngestArguments`, `pipeline/BuildContext` and `IngestPipelineRunner.withCatalogStage` admit inputs, freeze their identity and stage records before `LexicalIndexStage`. `RuntimeCommands` and `BundleRepository` publish and activate.
- `app/cli` `preparation/ContextSnapshotStore.readAnalysis/readApproval` and `GroundingCheckService.grade` read frozen evidence, bind approval and resolve claims against staged SDK symbols.
- `app/domain` `KnowledgeRecord`, `DocumentationPayload`, `SourceLocator` and `RelationshipType` own record identity and evidence. `app/catalog-sqlite` `SqliteDocumentationStore`, `SqliteRelationshipStore` and `BoundedRelationshipTraversal` persist and traverse them.
- `app/retrieval` `CitedRetrieval`, `app/mcp` `ReadTools`, and `docs/contracts` serve, bound and version the new record and relationship family. `IndexManifest`, `BuildValidator`, and `BundleRepository` enforce activation and load compatibility.
- Use the installed SDK at `D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07`, the prepared guides at `D:/workspace/luciad-mcp/build/mvp-explanations-inputs/guides`, and the frozen context `d25356b8f2aa194d1f235562526d637814983d016fe39814fe0b5e4355660313` under `D:/tmp/story39/contexts`.

## Tasks & Acceptance

- [x] Wire explicit frozen context, package and owner approval inputs through `IngestCommand` and `BuildContext`. Record the human decision in `analysis-approval/1`.
- [x] Add staged compilation in `IngestPipelineRunner` before Lucene indexing. Match cited source hashes and ranges to the staged inputs, including Java paths relative to `samples/src`. Persist derived records, per-source citations, exact API mentions and exact sample edges supported by the cited ranges.
- [x] Extend the record, relationship and validation contracts and `ReadTools`. Expose the explanation via search, record fetch and family-scoped traversal with compatible bounds and versioning. Update `docs/contracts/CHANGELOG.md` and `docs/server-guide.md`.
- [x] Load the installed SDK `samples/src`, stage `docs/articles` with the converted decks under one allowlisted guide root, and publish a compatible build for the configured MCP app after approval. Preserve the deck paths used by the frozen evidence. Use the new runtime when its build format requires it.

Given the approved batch and current SDK inputs, when the app serves the activated build, then coding agents can find the explanations by topic and API and open the retained citations. Given stale, unapproved or incompatible input, when publishing, then the active build stays available and the rejected batch stays out of search.

## Implementation Notes

- The operator approved the implementation with “build it” and delegated content evaluation. Worktree and project root are `D:/workspace/luciad-mcp/build/mvp-explanations`. The existing running app and its config are in `D:/workspace/luciad-mcp`.
- Implement the code in the worktree and report the commands for normal publishing. The parent handles the evaluated batch, approval record, runtime build, and activation. Keep application verification deferred as requested.
- The independent source review retained five claims as written, corrected the custom-styling citation to pages 142–143, and excluded the informal claim that could mislead readers about public `ILspLayerFactory`. The six-claim package accepted through the existing CLI has digest `58f6f3125a5ab284d713d966b2d2c8ffff9dba9df93967a76af78ac018eac537` under `D:/workspace/luciad-mcp/build/mvp-explanations-inputs/batch`.
- The operator explicitly approved publication of that six-claim batch. Its `analysis-approval/1` record is saved alongside the package as `58f6f3125a5ab284d713d966b2d2c8ffff9dba9df93967a76af78ac018eac537.approval.json`.
- The schema-5 build `b-38c4f8f3761059edd414a76508d3aa1a512c0e285c7edb8acf96a24afa459982` passed the normal publication and activation validators and became the configured active build. It includes Java samples, all 929 HTML tutorials, both converted decks and the six approved explanations. The former index and runtime were retained.
- The first SDK run exposed a SQLite read/write lock. The next run exposed the report writer's source-only capability fingerprint. Both are fixed in code. The activated build's report was reissued with the fingerprint from its sealed catalog before normal publication validation. The original report is retained in the local MVP input directory.
- Automated acceptance and the real coding task are deferred at the operator's request. The story stays in progress until verification.

## Spec Change Log

## Review Triage Log
