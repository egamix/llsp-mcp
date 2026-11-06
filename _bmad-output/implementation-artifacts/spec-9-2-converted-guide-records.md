---
title: 'Ingest converted documents as cited, linked Guide records'
type: 'feature'
created: '2026-11-03'
status: 'done'
baseline_commit: 'fa19aab87a2c0818e5fbfc4f39afc9bd973aedfd'
route: 'dispatch'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/epic-9-context.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Converted decks enter the guides ingester, but citations identify Markdown instead of the original document, source kind is discarded, and notes score like slide text.

**Approach:** Complete the Guide path with original-document citations, source-kind display/filtering, lower-weight notes and retained-source context for 3.9.

## Boundaries & Constraints

**Always:** Keep Markdown path/lines/hash alongside original PDF/PPTX and page/slide ranges; no invented anchors. Preserve provenance, ordered content, tables/code/notes. Validate 9.1 headers for `pdf`/`slide-deck`; ordinary guides are `guide`. Reuse exact linking, ambiguous/unresolved outcomes and per-source counts. Searchable notes score below equivalent slide text; preserve exact-symbol priority.

Keep identity/1 and guide/1 IDs. Version changed formats; rebuild incompatible indexes without migrating/deleting builds. Record pending technical review. Preparation stays bounded, offline and independent of originals.

**Never:** New record/tool types, converter changes, confidential fixtures, provider execution, generated explanations or 3.11 orchestration. Extraction does not claim enrichment completion.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|---|---|---|---|
| Converted | 9.1 header/markers | Original file/range plus Markdown position | Bad provenance/markers: recoverable file failure |
| Written | HTML/Markdown | `sourceKind: guide`; existing citations | Existing policy |
| Notes | Labelled notes | Informal, preserved, lower weight | Keep unclosed-note warnings |
| Filter | Mixed sources | Matching guides; absent kind for non-guides | Reject invalid kind |
| Sections | Empty/repeated headings | No empty records; stable distinct IDs/ranges | No guessed positions |
| Reopen | Inputs removed | Stored content/context readable | Reject altered/missing blobs |

</frozen-after-approval>

## Code Map

Java paths expand from `app/<module>/src/main/java/com/luciadmcp/knowledge/`; tests use corresponding packages. Aliases: D=`domain/domain`, G=`ingest-guides/ingest/guides`, C=`cli/cli`, S=`catalog-sqlite/catalog/sqlite`.

Reuse parser sections/mentions (`G/MarkdownGuideExtractor.java:49-178`) and stage linking/counts (`C/pipeline/GuidesStage.java:79-142`). Store metadata mapping is rigid (`S/SqliteDocumentationStore.java:170-223`). Reuse `C/preparation/ContextSnapshotStore.java:28-80`; preserve context/1 validation and expose section/notes metadata separately.

## Tasks & Acceptance

**Execution:**
- [x] `D/{KnowledgeRecord,SourceLocator,DocumentationPayload,ContractVersions,LexicalIndex}.java` — provenance, hashing, filters/versions.
- [x] `S/{SqliteDocumentationStore,DocumentationCodec,SchemaCompatibility}.java` — validation/storage; schema/4, content/2, updated runtime/index fingerprints.
- [x] `G/{MarkdownGuideExtractor,GuideSection}.java`, `C/pipeline/{GuidesStage,GuidesReport}.java` — validate headers/ranges, preserve provenance, original-source reporting.
- [x] New `G/GuideContextExtractor.java`, `C/preparation/GuideContextPreparationService.java` — bounded retained-Markdown/section/provenance/notes handoff to 3.9.
- [x] `search-lucene/search/lucene/LuceneLexicalIndex.java`, `mcp/mcp/ReadTools.java` — source-kind filtering/display, lower-weight notes and truthful excerpts.
- [x] Corresponding `GuideExtractorTest`, `DocumentationStoreTest`, `LuceneLexicalIndexTest`, `GuidesRoundtripTest`, new `GuideContextPreparationTest` — matrix/hashes/corruption/determinism.
- [x] `docs/contracts/{common,search_knowledge.request,get_relationships.response,ingestion-report}.schema.json`, `docs/contracts/{CHANGELOG.md,sign-offs.json}`, `tools/contracts/portable_fixture.py`, `ApplicationPortabilitySnapshotTest` — contracts/fixtures/versions.
- [x] `docs/{server-guide,roadmap}.md`, `docs/contracts/contextual-preparation.md`, `plugins/luciad/skills/luciad-sdk/references/tools.md`, colocated `sprint-status.yaml` — usage/rebuild/status; refresh graph.

**Acceptance Criteria:**
- Given converted PDF/PPTX fixtures and a catalog, when ingested/published/reopened without inputs, then search, fetch and relationship summaries expose source kind/original ranges, and links/report counts match stored resolutions.
- Given unchanged frozen Markdown, when rebuilt/prepared twice, then IDs/hashes/context digests agree; analysis changes require no reconversion.
- Given retained context, when reopened/selected without originals, then sections/provenance/notes remain accessible within bounds; missing/altered evidence rejects.

## Implementation Notes

Implemented original provenance as a validated optional `SourceLocator.original` object, preserving Markdown path/line positions. Original metadata participates in content/2 canonical fields and the twentieth documentation metadata field; existing knowledge SQL columns remain intact. Source kind is derived from GUIDE metadata, never inferred for non-guides. Schema/4 and runtime/index fingerprints force rebuilds without migration.

`GuideContextPreparationService` and `GuideContextExtractor` provide the offline retained-Markdown handoff without changing context/1 or adding CLI orchestration. Selected section metadata exposes provenance and NOTE blocks separately; source hashes remain those of frozen raw bytes, including CRLF files. Preparation is limited to 1 MiB per Markdown file and the established aggregate/context limits.


## Spec Change Log

## Review Triage Log

- medium, patch — LuceneLexicalIndex independent notes field statistics can outweigh its 0.2 boost; reviewer reproduced notes above equivalent prose in a 100-document corpus. Use comparable statistics and add corpus-imbalance regression; no new public surface.
- medium, patch — MarkdownGuideExtractor malformed marker guard misses extra whitespace accepted by valid-marker syntax, silently assigning following text the preceding page. Reviewer reproduced it; align whitespace handling and test rejection.

Review fixes recorded in commits 01a39b3d05ed0ea889756fefb7ed5f2e0b9ee38a and e9328b26baabac321a5926dd98a4d56eaef65a89; both findings patched with regressions. No review findings deferred.

## Verification

Implementation verification (2026-11-03): Gradle `test checkDependencyDirection` passed (59 tasks; 371 tests, 2 skipped, no failures/errors). Contract verification passed 136 schema/example/adverse checks; Python unittest discovery passed 22 tests with one existing opt-in integration skip. Synthetic PDF/PPTX fixtures cover malformed provenance/markers, repeated headings, original range citations, source-kind filtering, notes ordering/ranking, exact/ambiguous/unresolved linking and report counts, deletion/reopen, deterministic portability snapshots and corrupted retained evidence.

Follow-up verification on 2026-11-03 passed against both actual training decks and the full installed Javadoc: 424 sections, 97 notes blocks, 103 code blocks, 543 exact links and 11 explicit unresolved references. All original hashes/page ranges and read-tool checks passed. See [actual-deck verification](verification/STORY-9-2-REAL-DECK-VERIFICATION.md). No proprietary content was committed. Owner approved the contract exemption on 2026-11-06 in `docs/contracts/sign-offs.json`.


- `./app/gradlew -p app test checkDependencyDirection` — module/regression checks pass.
- `python tools/contracts/verify_contracts.py`; `python -m unittest discover -s tools/contracts` — contracts/fixtures pass.
- Existing local converted-deck smoke — truthful citations/notes/report counts; proprietary material stays outside Git.
