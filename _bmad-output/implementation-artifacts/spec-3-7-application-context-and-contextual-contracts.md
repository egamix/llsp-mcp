---
title: 'Preserve application context and define contextual contracts'
type: 'feature'
created: '2026-11-02'
status: 'done'
route: 'dispatch'
story_key: '3-7-preserve-application-context-and-freeze-contextual-contracts'
baseline_commit: '3299ef514dd93ccf6d8735afb385b8efa20fac66'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** File-level examples lack durable application context. Upcoming analyzers need a common format for explanations backed by multiple code or guide locations.

**Approach:** Add a reusable offline context-preparation operation, with `prepare-context --samples DIR --out DIR --sdk-version VERSION [--layout FILE]` as its thin CLI entry point. Save context and resolvable frozen source content for bounded backend reads. Define `context/1` and `analysis-package/1`; runtime publication remains 3.10 and workflow integration 3.11.

## Boundaries & Constraints

**Always:** Preserve relative folder/package hierarchy, SDK scope, source hashes and record associations. Inspect the actual sample tree and existing launch/layout metadata before defining a versioned grouping profile; no universal `samples/<family>/<sample>` or shared-directory rule is assumed. Retain nested packages and test shared-helper boundaries. Explicit JSON root/shared overrides handle unclear layouts; otherwise report unassigned/partial context. Entry points are hints; shared imports never merge applications. Record real-layout verification or its absence honestly.

Analysis contracts retain concepts, explanations, typed contextual associations, provider/recipe metadata and multiple source-ID/hash/locator references. Each context bundle is self-contained: a versioned manifest plus frozen source files named by their content hashes, deduplicated within that bundle. Importing already retained content still makes the bundle independent of the original installation/store. References resolve to hash-verified content inside the bundle; metadata-only snapshots are insufficient. Reopen it without original folders and read cited content/ranges within bounds. Guide descriptors retain hierarchy, page/slide/section and notes distinctions; guide extraction stays 3.5/9.2. Keep candidate interpretations distinct from structural facts and exact API proof.

Analysis results are separate immutable artifacts bound to the context digest; different providers consume the same frozen evidence. Later, 3.10 compiles approved results into existing SQLite/Lucene storage. Preparation introduces no additional database, service or global content store.

Approval is a separate artifact bound to output digest. Here, validate its structure and binding, rejecting approval fields inside generated output. Syntax alone cannot prove human authorship: only the trusted operator transition in 3.3/3.11 may authorize publication. A forged but well-formed approval file confers no authority through this preparation API.

Frame preparation identities separately from active contracts; freeze input/layout/recipe/output digests. Replaying frozen data or relocating roots preserves IDs. Bound snapshots before parsing: 16 MiB, JSON depth 32, 10,000 units; stable-ID keyset reads max50/1 MiB, bound to inventory digest. Reuse source admission, reject escaping links/output inside inputs, write atomically and reject conflicting digest overwrites.

**Never:** Invoke providers/network, compile/run samples, mutate active builds, change schema/3 or read-tools/2, or add MCP tools. New format review is explicit; existing approval is not ratification. No webpage.

## I/O & Edge-Case Matrix

| Input | Expected outcome |
|---|---|
| Two sample roots/nested packages/common helper | Two groups, retained hierarchy/shared evidence |
| Unrecognized layout/package mismatch | Partial/unassigned; explicit override supported |
| Relocated/reopened frozen snapshot | Same IDs/digest; cited content reads work without originals |
| Missing/altered source blob, foreign evidence or invalid range | Typed rejection, never an apparently usable reference |
| Embedded approval, stale binding or forged approval-shaped file | Reject embedded/stale data; no syntax-only publication authority |
| Oversized/deep input, escaping link, stale cursor | Reject before unbounded work/partial write |

</frozen-after-approval>

## Code Map

- `JavaExampleExtractor.extract` retains packages/imports/example IDs; reuse extraction.
- `SourceAdmission` bounds walks/reads; add preparation containment checks.
- `SqliteDocumentationStore.validateAssociation` accepts single-source authoritative records; leave it and `ReadTools` unchanged until 3.10.

## Tasks & Acceptance

Paths use these exact package roots: `D=app/domain/src/main/java/com/luciadmcp/knowledge/domain`, `E=app/ingest-examples/src/main/java/com/luciadmcp/knowledge/ingest/examples`, `C=app/cli/src/main/java/com/luciadmcp/knowledge/cli`.

**Execution:**

- [x] `D/PreparationContext.java`, `D/AnalysisPackage.java`, `D/ContextStore.java` — immutable contracts, framed digests, evidence/approval-binding validation and bounded context/content reads; no approval-authorizing method; domain remains I/O/framework-free.
- [x] `E/SampleContextExtractor.java`, `E/ContextPreparationService.java` — inspect actual layout, document/test supported grouping profiles, preserve root/shared overrides and partial outcomes; expose reusable preparation independently of CLI; reuse `E/JavaExampleExtractor.java`.
- [x] `C/preparation/ContextSnapshotStore.java`, `C/preparation/PrepareContextCommand.java`, `C/CliMain.java` — self-contained manifests and hash-named source files, bundle-local deduplication, bounded JSON/blob reads, digest-named atomic bundles and thin command wiring; no ingest/build activation changes. Expose a service seam for 3.11 instead of a second orchestration implementation.
- [x] `docs/contracts/{context,analysis-package}.schema.json`, `contextual-preparation.md`, `CHANGELOG.md`, `README.md` — exact formats, IDs/classifications/bounds, synthetic fixtures and unknown-version/rebuild policy; record new technical review as pending.
- [x] Corresponding `PreparationContextTest`, `SampleContextExtractorTest`, `PrepareContextCommandTest` under each module's `src/test/java` package, plus `tools/contracts/test_contextual_preparation.py` — matrix, real-layout profile evidence, missing/altered blobs, copied approval files, independent hash expectations, reusable-service/CLI equivalence and unchanged-runtime regressions.
- [x] `docs/server-guide.md`, `docs/roadmap.md`, `_bmad-output/implementation-artifacts/sprint-status.yaml` — usage and truthful state; no later-story completion claims.

**Acceptance Criteria:**

- Given grouped samples, when prepared/reopened without originals, then bounded reads return actual hash-verified cited content and honest grouping without provider/API calls.
- Given multi-source candidate output, when validated, then stale/foreign/missing evidence rejects; structurally valid approval data cannot itself authorize publication or establish semantic truth.
- Given the same source/configuration, when prepared through the service and CLI, then logical results agree and the service is callable by the future coordinator without shelling out.
- Given existing runtime builds, when this lands, then schema/tool/exact-proof behavior remains compatible; new preparation formats have positive/adverse examples and separate review status.

## Implementation Notes

Implemented context/1 and analysis-package/1 domain contracts, reusable source preparation, inspected launch-index and explicit-root grouping, hash-named independent source bundles, bounded backend reads, thin CLI, schemas, independent synthetic fixtures and documentation. Canonical existing sample record IDs are preserved across samples versus samples/src roots; each deduplicated unit validates byte/line metadata. New technical format review is pending; no runtime schemas/tools or active build paths changed.

Cohesive implementation commits: `f81723f147983d40d33fd162ce5f3f993eeee21d` and `511a340bf47da1266d14d540a5d88aa0ec67a41f`; follow-up hardening/docs are recorded separately.

## Spec Change Log

- 2026-11-02 — User accepted Critique and Refine plus Pre-mortem refinements: validate actual layout before fixing grouping profiles; retain accessible frozen content; distinguish approval validation from trusted authorization; expose one reusable preparation operation. Avoids plausible explanations based on wrong/incomplete context and syntax-only approval. Keep source evidence, bounded reads, exact-proof boundaries and existing runtime compatibility.
- 2026-11-02 — User accepted the architecture decision: self-contained versioned context manifest plus bundle-local hash-named source files; separate analysis artifacts bound to the context digest; eventual publication into existing SQLite/Lucene in 3.10. Resolves dependence on mutable original folders and avoids premature runtime storage changes. Keep reusable preparation and existing proof/approval boundaries.

## Review Triage Log

- medium, patch — `SampleContextExtractor.java:55`: raw package-path suffix matching accepts `notsamples/alpha/Main.java` as package `samples.alpha`, incorrectly asserting membership. Reviewer reproduced it; existing mismatch test lacks a suffix collision. Require a directory-segment boundary and add that regression. Frozen intent already requires partial/unassigned mismatch handling.
- medium, patch — `ContextSnapshotStore.java:15–19`: Jackson accepts numeric enum ordinals, admitting analysis JSON rejected by the published schema while preserving the logical digest. Reviewer reproduced numeric classification `1`; existing Java adverse tests omit coercion. Reject numeric enums and test `readAnalysis`; no public surface changes.
- medium, patch — `ContextSnapshotStore.java:15–19`: parent follow-up reproduced string `"false"` for boolean notes and string `"1"` for an evidence line being coerced into a valid digest-bound analysis package. These representations violate the schema. Disable scalar coercion and cover both through `readAnalysis`; grouped with numeric-enum admission under strict-format configuration.

All three findings were patched in `293ff2edc2be639393a85643399ef851151bcbc1` with package-boundary, numeric-enum and scalar-coercion regressions. Parent inspected the patch and reran all 14 story tests, all successful with zero skips/aborts. No review finding was deferred. New format technical ratification remains separate and pending.

## Design Notes

Footprint spans domain, sample parsing, CLI and format docs; nothing irreversible or externally invoked. Preparation snapshots avoid premature runtime migrations. No completed Epic3 spec exists locally; continuity uses extractor/linker code and ratified contracts. Existing untracked forge notes stay outside story commits.

## Verification

From `app/`: `./gradlew :domain:test :ingest-examples:test :cli:test checkDependencyDirection`.
From root: `python tools/contracts/verify_contracts.py`; `python -m unittest discover -s tools/contracts -p test_contextual_preparation.py`.
Synthetic prepare/reopen/source-removal/relocation checks must retain identical IDs/digests and readable cited content. Missing/changed blobs and approval-shaped files must not produce false usable/approved outcomes. Record actual-layout profile verification separately from synthetic schema checks.

### Executed implementation verification (2026-11-02)

All production sources and requested modules' test sources compile directly with Java 21. Focused JUnit: **11/11 passed, zero skipped/aborted**. Python contextual tests: **4/4 passed**; existing contract verifier: **136 checks passed**. Real installed sample preparation succeeded with 1,162 units, 142 application IDs and explicit partial/unassigned outcomes. `graft build` refreshed successfully.

The required Gradle command could not start due the JDK loopback socket error, so neither its test tasks nor `checkDependencyDirection` is claimed as passed. Broader direct runtime regressions had harness/resource issues and one unresolved existing `HTTP_START_FAILED`; an isolated corrected-resource rerun passed the other seven existing runtime cases. No full clean runtime-regression pass is claimed.

Parent final verification after review patches: **14/14 Java story tests passed, zero skipped/aborted**, **4/4 Python tests passed**, and **136 existing contract checks passed**. Independent review completed and all findings were fixed. Temporary build/test/probe artifacts and private real-source smoke bundles were removed; original inputs and unrelated forge notes were preserved. Content-addressed synthetic fixture blobs have `-text` Git attributes to retain exact bytes across checkouts.

Host Gradle verification (2026-11-03): the required command passed with the loopback workaround and forced test re-execution — domain 33, ingest-examples 8, cli 137 tests, zero failures, one Windows symlink-privilege skip; `checkDependencyDirection` passed; the HTTP test that failed in the direct run passed under Gradle.

See [full commands, outcomes, limitations and matrix test audit](verification/STORY-3-7-VERIFICATION.md). The owner ratified the context/1 and analysis-package/1 formats on 2026-11-03 (they include API mentions; the planned import-based grouping needs no format change). The story tracker is `done`. Provider execution/publication/workflow integration are not completed by this story.
