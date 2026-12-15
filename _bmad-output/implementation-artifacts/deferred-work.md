# Deferred Work

Summary of what is parked and the main known gaps: [docs/roadmap.md](../../docs/roadmap.md). This file is the detailed log.

## Automated analysis-provider adapters (owner rescope 2026-11-04)

- **Status:** Deferred. The owner chose to run their current coding agent directly. Story 3.8 now supplies a frozen-context/source-selection handoff and offline draft acceptance. It does not implement provider invocation, endpoint configuration or orchestration.
- **Preserved scope:** Paid Codex/Claude-style coding-agent execution and local/self-hosted Ollama/LiteLLM adapters, verified invocation/authentication modes, operator endpoint/credential references, bounded execution/retry/concurrency and measurable token/cost controls. Unknown metrics remain unknown, with no claimed spend guarantee. No implicit model/provider/cloud fallback; no provider configuration through MCP.
- **Before resuming:** Explicitly schedule adapter delivery and demonstrate each actual supported mode with synthetic inputs; ordinary verification remains model-free and offline. The former 3.11 paid/local adapter comparison and adapter-mode documentation are deferred with this work, not silently completed by the current-agent handoff.
- **Separate remaining stories:** 3.9 owns semantic grounding and import-reachability grouping; 3.10 owns reviewed publication/retrieval; 3.11 owns resumable workflow orchestration. A saved candidate is not semantic proof or approval.

### Former Story 3.8 adapter requirements (preserved)

**Disposition:** Deferred by owner rescope 2026-11-04; no implementation or scheduling commitment.

As a corpus owner, I want paid coding-agent and local/self-hosted LLM options, so I can choose cost, privacy and hardware without changing the stored knowledge format.

**Acceptance:**

1. A verified paid coding-agent adapter and endpoint adapter configurations for LiteLLM/Ollama emit the same 3.7 contract. Support is demonstrated per adapter, not inferred from a provider name.
2. Operator config selects provider, model/agent, endpoint and credential reference with explicit input scope and finite concurrency/time/retry/output limits. Cost/token ceilings are enforced where measurable; unavailable usage estimates are labeled unknown and cannot be called a guaranteed spend cap.
3. Authentication failure, missing local model, connection failure, invalid structured output, timeout and budget exhaustion yield explicit per-work-item outcomes. No hidden fallback from local to paid or substitution of model/provider.
4. Agent execution reads authorized material and writes only preparation outputs; it cannot compile/run samples, edit the corpus, activate a build or write the live database. Endpoint adapters never accept these settings through MCP.
5. Unit/contract tests use fakes; operator-run integration smoke verifies each supported adapter with synthetic material. Ordinary tests incur no paid calls and do not upload proprietary fixtures.

**Dependencies:** 3.7. **Coverage:** FR-53/54; AD-9/10/16/37.


## Future feature: local ingestion console and knowledge viewer (2026-11-02)

- **Status:** Owner-approved separate deferred Feature/Epic 11, recorded in the existing epics/tracker. No implementation stories or scheduling commitment yet.
- **Purpose:** Personal webpage on the same machine as source folders/database: folder selection and material inventory, explicit Docling conversion, ingestion controls and phase-specific progress/failures, plus searchable knowledge list and focused expandable graph with shared details.
- **Boundary:** Operates existing pipeline/backend services; no visual pipeline designer, administrative writes through MCP, public hosting or new database. It is not a dependency of contextual ingestion (3.7–3.11).
- **Before implementation:** Refine folder-picker access, local operator process/job routes, architecture/access/UX contracts, supported build scope and unavailable-capability reporting; split into stories and explicitly schedule.
- **Canonical scope:** [Epic 11](../planning-artifacts/epics.md#epic-11-local-ingestion-console-and-knowledge-viewer) and deferred FR-56 in the PRD. The earlier “forget about the webpage” decision applied to the pipeline amendment; the owner subsequently retained the page as another feature.

## Future idea: decompiled implementation evidence (2026-10-29)

- **Status:** Idea only, from a separate assessment. Not approved, no commitment, no story. Recorded so it is not lost.
- **Purpose:** Secondary evidence for debugging and explaining behavior the documentation leaves unclear, such as why a documented method throws, delegation and object lifecycle, or tracing a stack trace through library internals. Not for choosing which APIs an application should call.
- **Boundary:** Understand internals, generate code against supported APIs only. The agent must never recommend an internal helper it found in decompiled code as an application dependency.
- **Rules if built:**
  - Store as a separate record class, "decompiled implementation evidence", with the exact JAR hash, library version, class and method identity, and decompiler provenance.
  - Retrieve only for debugging and deeper explanation. Routine code generation starts from documentation and approved examples.
  - Validate recommended calls against the documented API catalog. A Java-public method is not automatically a supported API.
  - Keep "the documentation guarantees this" separate from "this implementation appears to do this", and show conflicts.
  - Citations link to the retained decompiled artifact, labelled as generated. Its line numbers refer to that artifact.
- **Import path:** Decompile outside the application with a deterministic tool and import the output plus a manifest that carries the original JAR identity. The agent does not decompile.
- **Limits:** Obfuscation and optimization may remove names, debug information and structure, so the benefit depends on what survives in the real JARs (not examined). Static inspection cannot establish thread-safety or performance guarantees.
- **Open before any work:** (1) a new contract, because the knowledge model records provenance and version scope but does not distinguish implementation evidence from supported usage; (2) AD-10 forbids class-file and JAR inspection today, so it needs a deliberate amendment; (3) check that the Luciad licence allows decompiling the SDK JARs (reading signatures with `javap` or ASM is a lesser step).
- **First step:** A small pilot. Take several real questions the documentation failed to answer, inspect the relevant classes, and measure whether the extra evidence improves the answer without introducing internal API calls. Do not put decompiled classes into ordinary search.

## Future feature: retained source documentation and clickable citations (2026-10-22)

- **Status:** Backlog only; explicitly deferred by the product owner. No implementation or current-sprint commitment.
- **User outcome:** A user can click an agent's citation and open the exact original documentation page or section without configuring a separate HTTP server.
- **Scope:** Retain an app-managed copy of explicitly imported source material and the assets needed to display it. Serve that copy through the application's HTTP service. Keep extracted, searchable content in the knowledge store and preserve the original material separately.
- **Citation behavior:** Resolve stored source-relative paths and genuine anchors against the retained source set for the cited build/version. Preserve missing-anchor information; never fabricate an exact section link. Return a usable source URL alongside the citation metadata in agent-facing results.
- **Durability:** Citations continue to work after the original input folder is moved or removed and after the app restarts. Retained source and indexed content must identify the same source snapshot.
- **Access:** Default to local access. Remote deployments need a configured user-reachable base URL and the same access policy as the knowledge service. Serve only retained, authorized imports; prevent filesystem traversal and account for active HTML content when designing the serving boundary.
- **BMAD placement:** Refine with the existing Epic 5 HTTP transport and response-envelope work, coordinating source retention with ingestion/build lifecycle and cleanup. This entry does not approve a storage or endpoint contract or alter the current story sequence.
- **Future acceptance evidence:** Import a documentation tree, remove the original, restart, and open an agent citation to the matching retained page and real anchor with working relative assets. Verify version isolation, honest page-level fallback, and rejection of requests outside the retained source set.

## Deferred from: code review of story-1.2 (2026-08-25)

- Mapped network drives / UNC-via-symlink defeat the "local-only, egress-free" guarantee — `requireLocalPath` only rejects literal `\\server\share`/`//` strings, and the DNS-based `EgressGuard` never fires for SMB access via a drive letter. [`IngestArgumentParser.java:146-157`, `IngestCommand.java:77-83`] — reason: revisit in Epic 8 hardening.
- `NoNetworkClasspathTest`'s jar-name-fragment scan cannot catch JDK built-in `java.net.http.HttpClient`/raw `Socket` usage (no jar needed) — a structural limitation of the "ban artifact names" approach, not exercised by any code in this diff. [`NoNetworkClasspathTest.java`]
- No check that `--out` is the same as or nested within an input directory (`--javadoc`/`--samples`/`--guides`/`--model`/`--trainings`). [`IngestCommand.java:62-72`] — current pipeline is a no-op so there is no real read/write collision risk yet; revisit once a pipeline stage actually writes into `--out`.

## Deferred from: code review of story-1.3 (2026-08-25)

- `BuildContext.forInputs` hashes normalized path strings (and, per Story 1.4, file content) but never resolves symlinks/junctions or normalizes case; two logically-identical input paths that differ only in casing (Windows/macOS) or via a symlink produce different digests/buildIds, breaking resume matching for that edge case. [`BuildContext.java:90-106,121-123`] — reason: pre-existing path-identity limitation; revisit if/when the five-hash recipe or Epic 6 hardening touches build identity again.
- `CheckpointStore.persist()` writes the checkpoint file directly rather than via a temp-file-then-atomic-move; a crash mid-write could leave a partially written/corrupt file. [`CheckpointStore.java:105-117`] — reason: largely mitigated once the `valueOf` parsing patch lands (a corrupt file then falls back to "start fresh" instead of crashing); a true atomic write is lower-priority hardening.
- No file-locking or other concurrency guard if two `cli ingest` invocations ran against the same inputs simultaneously — both would read/write the same checkpoint file. [`CheckpointStore.java`] — reason: no concurrent-invocation story exists yet and this is out of the stub's scope.
- `sealedInputDigest` deliberately excludes `--failure-policy` (AD-16 keeps it out of `BuildContext`/`IngestArguments`), so resuming a build with a different policy than the original invocation silently changes run behavior with no warning. [`BuildContext.java`, `IngestArgumentParser.java`] — reason: natural consequence of an intentional architecture choice (AD-16), not a defect — worth an operator-facing doc caveat if it comes up again.

## Deferred from: code review of story-1.4 (2026-08-25)

- `BuildContext.hashRootFiles`/`readAll` fully buffers each input file into memory via `Files.readAllBytes` and rehashes every byte of every file on every invocation, including pure resume-checkpoint checks — no streaming digest, no caching. [`BuildContext.java:90-119`] — reason: real for large model/javadoc trees but this story's Dev Notes scope synthetic fixtures only; revisit once input volumes become non-trivial.
- `Files.walk` in `hashRootFiles` doesn't follow symlinks, extending the existing Story-1.3-deferred path-identity limitation (symlinks/junctions never resolved) to file content walking, not just path digesting. [`BuildContext.java:95`] — reason: same root cause as the existing Story-1.3 deferred item on symlink/case handling.
- Neither the outer path-list join in `BuildContext.forInputs` (`String.join("\n", ordered)`) nor `relativeKey`'s backslash-to-slash conversion are length-prefix framed the way `ContentHashes`' multi-field hashes are — a filename containing a literal newline (or a POSIX path segment containing a literal backslash) could theoretically shift entries and collide two distinct input sets onto the same digest. [`BuildContext.java:79,109-111`] — reason: vanishingly unlikely for structured Javadoc/sample/model trees; same hardening technique as `ContentHashes` framing would apply if ever revisited.
- `ContentHashes.relationshipHash`/`toolchainFingerprint` null-tolerance is inconsistent (only `type` is checked; other fields silently accept null) — but there are no real callers yet: records/edges don't exist per this story's own scope boundary, and `toolchainFingerprint` is only ever invoked with hardcoded non-null stub constants today. [`ContentHashes.java:92-105,138-152`] — reason: revisit once Epic 2/3 wires real callers and the actual nullability contract is known.
- No formal `identityFields`-per-entity-type registry (AD-22) — currently just a caller convention. [`ContentHashes.java:65-79`] — reason: out of scope until real entity types exist (Epic 2+).
- `IngestionReport` has no schema/report-version field, and `ResolutionSummary` has no invariant tying its totals to its group sums. [`IngestionReport.java:52-79`] — reason: speculative hardening for a structure that's currently always zero/empty; revisit once Epic 2/3 populates real data.
- TOCTOU race in `hashRootFiles`: a file deleted between being listed by `Files.walk` and read by `Files.readAllBytes` crashes the whole run via an uncaught `UncheckedIOException` rather than a graceful `StageFailure`. [`BuildContext.java:90-106`] — reason: low-likelihood for a single local invocation over a stable input tree; consistent with the rest of the codebase not guarding against concurrent external mutation during a run.

## Deferred from: code review of story-1.4 (2026-08-31)

- A report-write failure (`writeReport`'s catch) is downgraded to a stderr warning with no signal in the returned `PipelineResult`, the report file, or the exit code — the one case where the diagnostic artifact this story exists to provide is missing is itself only diagnosable by reading logs. [`IngestPipelineRunner.java:220-227`] — reason: exit-code/observability granularity for run outcomes is Story 8.3's scope; this story's ACs only require the report be written on success/abort, not that its own write-failure be surfaced distinctly.
- `CliMain` catches `RuntimeException` broadly and maps every non-`CliException` failure (bad flag or internal I/O failure alike) to the same `EXIT_USAGE_ERROR`. [`CliMain.java`] — reason: the class's own documented, deliberate scope — a single usage-error code suffices for this story; the full exit-code table is Story 8.3.
- `CliMain` has no `catch (Error e)` — an `Error` (e.g. `OutOfMemoryError` during hashing) escapes uncaught with a raw stack trace instead of a controlled exit. [`CliMain.java`] — reason: same deliberate single-exit-code scope as above; broadly catching `Error` is also its own anti-pattern and isn't required by any AC here.
- `IngestionReport`'s record constructor has no null validation on any field (contrast `BuildContext`, which does). [`IngestionReport.java:40-43`] — reason: no real external caller yet — its only production caller always supplies non-null values today; same reasoning as the already-deferred `ContentHashes` null-tolerance item.

## Deferred from: code review of story-2.1 (2026-08-31)

- Legacy heading matcher is English-only (`class `, `package `, `uses of `, `hierarchy`, `help`, `deprecated`, …) — localized non-English legacy Javadoc silently misclassifies to UNKNOWN. [`JavadocPageClassifier.java:119-156`] — reason: Luciad corpus is English; revisit if non-English trees are ingested.
- Search-index cross-check ignores the `"u"` URL-override field and modular directory layout, and does no NFC/NFD normalization — produces spurious "type page not classified as TYPE" warnings on modular/relocated/macOS-NFD trees. Warning-only; never alters `pages()`, so AC1 still holds. [`SearchIndex.java:45-64`, `JavadocDiscovery.java:158-185`] — reason: assist/cross-check is refined in Stories 2.2/2.3; revisit when validated against real modular corpora (the gitignored ScratchRealDocsTest harness exists for this).
- `hasMemberBlocks` selector matches legacy `table.memberSummary`/`ul.blockList` and modern `section.class-description` but not the JDK 17+ member container (`.summary-table`) — the DEBUG `members=yes/no` signal reads wrong on real modern pages. Classification is unaffected (modern body-class wins). [`JavadocPageClassifier.java:55-57`] — reason: diagnostic-only today; flagged so Story 2.2 extraction does not reuse this selector as-is and inherit the gap.
- `.gitignore` now pattern-ignores `**/ScratchRealDocsTest.java` rather than resolving Epic-1 retro action item #2 (commit as synthetic-fixture test or delete the stray). [`.gitignore`] — reason: process/retro follow-up, not a code defect; carry into the Epic-1 retro action tracking.

## Deferred from: code review of story-2.2 (2026-08-31)

- Multi-paragraph description split across multiple `.block` elements — `firstNonDeprecationBlock` returns only the first non-empty block; later paragraphs are dropped. [`JavadocFieldExtractor.java:318`] — reason: uncommon (modern puts the whole description in one `.block` with inner `<p>`); concatenating all blocks risks over-grabbing; revisit if real Luciad trees show multi-block descriptions.
- Nameless `@param`/`@throws` (no leading `<code>`/`<a>`, no `" - "` separator) is emitted with empty name and no AD-4 issue recorded. [`JavadocFieldExtractor.java:269`] — reason: real Javadoc always wraps param/exception names in `<code>`, so this malformed shape is not produced by any real generator; low real-world likelihood.
- Enum constants classify as `MemberKind.METHOD` — the detail group ("Enum Constant Detail" / `constant-details`) matches neither constructor nor field, and `MemberKind` has no enum-constant value. [`JavadocFieldExtractor.java:175`] — reason: no enum handling was specified for this story and no enum fixture exists; whether to add an `ENUM_CONSTANT` kind or map to `FIELD` is a model decision owned by Story 2.3.
- Legacy single-block deprecation+description (deprecation label and real description prose in one `.block`, no wrapper element) does not cleanly separate the two. [`JavadocFieldExtractor.java:318`] — reason: mitigated by the deprecation-comment fallback (the combined text lands in the deprecation comment) so nothing is lost; clean separation is ambiguous and low value — revisit if real trees use this form.

## Deferred from: code review of story-2.2 — independent re-review (2026-08-31)

- Broader signature divergence across eras (modifiers/annotations, FQN vs simple param-type rendering, and U+200B word-break that modern doclets insert and `Element.text()` does NOT collapse) is the real cross-era `signature` risk — replaces the refuted U+00A0 finding (JSoup 1.23.1 `text()` collapses U+00A0 to a normal space, so `&nbsp;` is a non-problem). [`JavadocFieldExtractor.java:360`] — reason: needs validation against a real JDK 8 vs 11/17 tree and a signature-normalization decision that belongs with Story 2.3 identity; `signature` is not one of AC-1's listed fields.
- Legacy member whose `<h4>` is not a direct child of `li.blockList` is excluded by `memberBlocks` with no issue recorded (AD-4 silent drop, unlike the modern nameless-member path which does record an issue). [`JavadocFieldExtractor.java:142-147`] — reason: real JDK 8 always emits `<h4>` as a direct child of the member `li.blockList`, so low real-world likelihood; revisit if a wrapped-heading tree appears.
- A `<dd>` with no preceding `<dt>`, or under an empty/unrecognized `<dt>` label, is silently discarded with no issue (only the missing-value direction — a `<dt>` with no `<dd>` — is reported as "truncated"). [`JavadocFieldExtractor.java:241-262`] — reason: malformed-markup edge, low likelihood; AD-4 completeness improvement rather than a real-tree defect.
- `SIGNATURE` group selector `selectFirst(".member-signature, .memberSignature, pre")` returns the document-order first match, so a member missing its signature block whose description contains a `<pre>` code sample captures that `<pre>` as the signature. [`JavadocFieldExtractor.java:50,157`] — reason: uncommon shape; fix (query specific classes first, fall back to `pre` only if none) is easy but low value until a real tree shows it.

- source_spec: `_bmad-output/implementation-artifacts/2-4-persist-the-versioned-canonical-catalog.md`
  summary: Catalog persistence does a SELECT-then-INSERT per record under autocommit with no surrounding transaction or SQLite pragmas; a full pass-one catalog will be slow.
  evidence: SqliteCatalogStore.put commits one row at a time (an fsync per row on default SQLite); no PRAGMA journal_mode/synchronous/busy_timeout and no batching. Real efficiency gap, not required by Story 2.4's AC.
- source_spec: `_bmad-output/implementation-artifacts/2-4-persist-the-versioned-canonical-catalog.md`
  summary: Provisional SQLite catalog file has no schema-version marker (PRAGMA user_version) or producing-build metadata, so a future approved-schema swap cannot detect/migrate an existing provisional file.
  evidence: The records table carries no user_version and no buildId/schema-version row; blocked on the schema governance approval gate anyway. Add the marker when the approved Epic-3 DDL lands.
- source_spec: `_bmad-output/implementation-artifacts/2-4-persist-the-versioned-canonical-catalog.md`
  summary: CatalogStage.anchorFor reconstructs the member anchor from simpleName+erased params instead of reading the real Javadoc id= attribute, so resolvability-to-source can silently diverge for varargs/generics/legacy layouts.
  evidence: The 2.2 ExtractedMember model carries no anchor, so 2.4 derives one; synthetic fixtures happen to match. Capturing the true id= requires extending the 2.2 extraction model (out of proportion to a patch). AC round-trip test passes but does not prove the derived anchor equals the real page anchor.
- source_spec: `_bmad-output/implementation-artifacts/2-4-persist-the-versioned-canonical-catalog.md`
  summary: A real `ingest` that aborts with BUILD_INVALIDATING (e.g. a store-open failure or an identity clash) still returns EXIT_OK because IngestCommand.run discards the PipelineResult.
  evidence: Pre-existing exit-code behavior surfaced by wiring the real CATALOG stage into the default command; no Story 2.4 AC covers CLI exit codes. Exit-code mapping for pipeline aborts should be decided separately. (The missing --sdk-version case no longer aborts as of the 2026-09-01 softening.)

## Approved course correction — planning applied 2026-10-02; findings not fixed

Authority: [Evidence-Backed Luciad First Proof](../initiative-luciad-mcp/change-evidence-backed-first-proof/change-evidence-backed-first-proof.md). All preceding review findings remain historical and unresolved unless independently closed by implementation evidence. This section changes prospective ownership, not completed-story acceptance. Story 2.5 review remains open.

| Existing finding | New owner/gate |
|---|---|
| Build identity includes path strings; delimiter/case/symlink issues | 2.8 portable source/identity contract; distinguish diagnostic absolute paths from hashed logical source identity. |
| No identityFields registry; hash nullability/meaning issues | 2.8 identity recipes and schema validation. |
| Report lacks schema version/invariants | 2.8 report contract; 6.5 diagnostic failure behavior. |
| Provisional catalog lacks schema/build marker | 2.8 approved metadata and rebuild/migration policy; 6.2 rejection. |
| Reconstructed member anchors | 2.8 provenance contract and necessary forward extraction work; never rewrite 2.4's completion. |
| Build-invalidating ingest still reports success | 6.5 non-success outcome plus 6.1 activation guard. |
| Checkpoint torn writes / competing writers | 6.1/6.2 transition tests and lifecycle coordination. |
| Catalog per-record autocommit / large-input buffering | Evaluate under B1; bounded batches remain required, but do not invent a performance result. |

### Scope excluded from scheduling

| Scope / retained IDs | Replacement / owner | Reactivation gate |
|---|---|---|
| `4-3-local-onnx-vector-search-with-explicit-failure-semantics` | Vector benefit requires evaluation after lexical baseline. | Diagnosed task gap + controlled benefit + preserved safety + owner approval; training also needs provenance/governance/version decisions. |
| `4-4-fuse-lexical-and-vector-results-under-exact-priority` | Vector fusion deferred; required bounded lexical enrichment transfers to 4.6, not completion of this story. | Diagnosed task gap + controlled benefit + preserved safety + owner approval; training also needs provenance/governance/version decisions. |
| `4-5-enforce-a-consistent-embedding-fingerprint` | Vector-specific fingerprints deferred; general identity/compatibility remains 2.8/6.2. | Diagnosed task gap + controlled benefit + preserved safety + owner approval; training also needs provenance/governance/version decisions. |
| `5-3b-guide-tools` | Guide aliases deferred; selected-guide capability belongs to 5.1/5.3. | Diagnosed task gap + controlled benefit + preserved safety + owner approval; training also needs provenance/governance/version decisions. |
| `5-3c-training-tools` | Retired 2026-10-29: converted PDF/PPTX content is served as Guide records by the six tools. | Diagnosed task gap + controlled benefit + preserved safety + owner approval; training also needs provenance/governance/version decisions. |
| `5-3d-concept-technique-search-tool` | Broad tags/concept tool deferred; symbol-less common search remains 4.2/4.6/5.1/5.3. | Diagnosed task gap + controlled benefit + preserved safety + owner approval; training also needs provenance/governance/version decisions. |
| `8-4-separate-ingest-time-only-image-for-training-material-ingestion` | Superseded 2026-10-29 by 9.3 (docling conversion worker). | Diagnosed task gap + controlled benefit + preserved safety + owner approval; training also needs provenance/governance/version decisions. |
| Old `9-3-apply-governance-supplied-technique-tags-to-training-records` | Retired 2026-10-29 with the Training record type; broad tags stay under FR-42 below. | Not applicable. |
| Full guide corpus (FR-35/36 extension) | 3.5 selected sections retained | Measured task gap/benefit and owner approval. |
| Broad technique vocabulary (FR-42) | 3.3 approval metadata and common symbol-less search | Measured need; explicit vocabulary/governance approval; no first-proof prerequisite. |
| Specialized aliases and cross-version migration tools | Six-tool surface; isolated version defaults | Controlled benefit and separate schema/compatibility approval. |
| Multi-SDK/plugin framework; external-agent installer | Luciad-first manual operator setup. Product `LuciadLightspeed` hard-coded (2026-12-14): `SymbolCoordinate.java:49`, `KnowledgeRecord.java:37-47` (record ID digests), `StandardBuildValidator.java:28`, `SqliteCatalogStore.java:175,321`, applicability in `JavaExampleExtractor.java:153`, `GuideSection.java:67`, `JavadocDocumentationAssembler.java:23`, `ExplanationCompiler.java:164`. Luciad names: `JavaExampleExtractor.java:47-48` (`com.luciad.` imports), `NameMention.java:24-28` (package, type prefixes, Javadoc path), `SampleJavaConfigurationReferences.java:17` (Lucy launch format). | Diagnosed need, controlled benefit, owner approval. |
| Conversation mining; autonomous promotion/self-repair | 10.4 quarantined candidates and human-governed corrections | Separate approved scope decision; no automatic promotion. |
| Extra databases/graph platforms/runtimes/semantic-web infrastructure | Existing SQLite/Lucene/domain ports | Demonstrated benefit without weakening determinism, provenance, exactness or simplicity. |

Execution statuses remain backlog; `sprint-status.yaml` uses additive `deferred_scope`, never an unsupported deferred execution value. Do not mark moved capabilities done. Story 4.6 owns lexical enrichment transferred from 4.4; 5.1/5.3 own selected-guide access transferred from 5.3b. General compatibility is 2.8/6.2, not deferred with vectors. Invalid-ingest/report outcomes move early to 6.5; 8.3 retains final CLI documentation.

### Open gate ownership

- Product/technical owners: B1 reference hardware/corpus and NFR evidence; no performance result claimed for buffering/autocommit findings.
- Product/corpus/technical owners: B2 provisional retrieval target and B6 predeclared 10.1 task outcome protocol/held-out access controls before curation/trials.
- Security/legal: B3 corpus/index distribution; model licensing remains with deferred vectors.
- Product owner: B4 named governance roles and practice approvals. Technical owner: B5 formal Java 21 pin decision remains open.
- Story 2.5 reviewer: reconcile in-review story vs in-progress tracker; scope is the frozen 13 structural types and two inverse pairs, not the obsolete 17-type epic summary.
- Story 2.8: identity/schema/lexical/tool/finite-limit/report/fingerprint/recipe-cycle/recovery contracts and separate sign-offs. No planning amendment fixes code or grants schema approval.
- Release owner: complete 6.3/6.4, 8.1–8.3 and existing lifecycle/packaging/NFR/legal/release gates after product proof.

## Deferred from: code review of Story 2.5 (2026-10-06)

- AC3 resume is only tested as "rerun a finished pass two"; no test stops mid-stage and resumes from a partial edge table.
- Not run against real modern/legacy Luciad Javadoc; href-anchor vs catalog-anchor matching (esp. legacy `method-int-` anchors) is unverified.
- Qualified parameter types still resolve by simple name (pass one mints erased simple names). Fix with Story 2.6.
- External-link See Also entries become recoverable unresolved failures (noise); filter in Story 2.6.
- First link in a member signature is taken as the return/field type href; an annotation link would misdirect it.

## Deferred from: spec-fix-nested-type-symbol-lookup (2026-10-29)

- source_spec: `_bmad-output/implementation-artifacts/spec-fix-nested-type-symbol-lookup.md`
  summary: `SymbolCoordinate.from` sets a nested type's namespace to its outer type (`com.luciad.view.lightspeed.style.TLspIconStyle` for `TLspIconStyle.Builder`) instead of the package.
  evidence: It takes the owner up to the last dot. The real 2024.0 build has nested owners such as `com.luciad.view.lightspeed.style.TLspIconStyle.Builder` on page `com/luciad/view/lightspeed/style/TLspIconStyle.Builder.html`. Changing it touches the `symbol:1:` wire identity, so it needs a contract decision.
- source_spec: `_bmad-output/implementation-artifacts/spec-fix-nested-type-symbol-lookup.md`
  summary: A qualified parameter type with the wrong package (`icon(com.luciad.wrong.ILcdIcon)`) resolves EXACT against a stored short type (`icon(ILcdIcon)`).
  evidence: Catalog keys store parameter types as Javadoc shows them, without packages, so there is nothing to compare the qualifier against. The owner accepted this on 2026-10-29 and it is documented in `plugins/luciad/skills/luciad-sdk/references/tools.md`. The real fix is minting qualified parameter types at ingest (see the Story 2.5 item "Qualified parameter types still resolve by simple name").
- source_spec: `_bmad-output/implementation-artifacts/spec-5-3-split-record-sections.md`
  summary: An ingest-code change that alters stored output (such as the 5.3 type-section split) keeps the same `buildId` for unchanged inputs, so re-ingesting into an index root that already has that build silently reuses the old bundle.
  evidence: `BuildContext.forInputs` (`BuildContext.java:108-127`) hashes profile, `ContractVersions.RECIPE`, the runtime fingerprint, SDK version and input bytes. `IngestPipelineRunner` skips completed stages and `BundleRepository.publish` returns an existing bundle unchanged (`BundleRepository.java:43`). Bumping RECIPE rejects old builds (`BundleRepository.java:96`). The workaround is a clean index root and staging directory. A real fix needs a decision on an ingest-output version in the build identity.
- source_spec: `_bmad-output/implementation-artifacts/spec-4-8-rerank-hybrid-hits.md`
  summary: When page 1 was fully reranked but the rerank for page 2 stops for time or fails, page 2 is cut from the fused order and can repeat or skip hits relative to page 1 (it carries no further continuation token).
  evidence: `CitedRetrieval.search` re-runs fusion and reranking for every page and the token stores only offset and digest; seen as a remaining gap by the 4.8 review fix. Rare at fp32/256 (no fallback in the 4-client check). Fix would need the token to record the reranked order or page 2 to refuse a fused fallback.

- source_spec: `_bmad-output/implementation-artifacts/spec-5-9-smaller-responses.md`
  summary: Part E — the reranker also scores the keyword top 10 and vector top 10, not only the fused top 30.
  evidence: Split 2026-12-15, folded back 2026-12-15 (owner: "its all the same task"); a ranking change checked against the stage 1 baseline; text in the spec's part, in its build order.
- source_spec: `_bmad-output/implementation-artifacts/spec-5-9-smaller-responses.md`
  summary: Part C — add the direct supertype's first sentence to the search text of a type whose first sentence names it.
  evidence: Split 2026-12-15, folded back 2026-12-15 (owner: "its all the same task"); an index change with an embed run that needs owner confirmation; text in the spec's part, in its build order.
- source_spec: `_bmad-output/implementation-artifacts/spec-5-9-smaller-responses.md`
  summary: Part F — serve sample applications as a unit (file list on the sample card, files link to their application).
  evidence: Split 2026-12-15, folded back 2026-12-15 (owner: "its all the same task"); a new edge type and ingest change; text in the spec's part, in its build order.
