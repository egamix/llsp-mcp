# Epic 3 Context: Selected Examples, Recipes, Guides and Practices

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Add the non-Javadoc knowledge kinds the agent needs beyond API facts: structure-aware Java examples linked to catalog symbols, governed workflow recipes, selected guide sections, and approved engineering practices. Scope is deliberately narrow: only content chosen using development tasks goes in, and each kind is served through the existing six tools with complete citations. Broad guide ingestion and the technique-tag vocabulary are deferred. PDF and PPTX content reaches this epic as markdown from the separate docling conversion step (Epic 9), so the guides ingester must accept that markdown.

## Stories

- Story 3.1: Parse Java examples via AST
- Story 3.2: Link examples to catalog symbols
- Story 3.3: Apply governance-supplied quality and approval metadata
- Story 3.4: Compile workflow recipes and required knowledge links
- Story 3.5: Ingest selected guide sections for the proof
- Story 3.6: Compile approved engineering practices

## Requirements & Constraints

- Examples: parse `.java` with JavaParser only. Keep the complete source once; emit whole-example, class/interface and method/constructor records. Children carry a `SourceRange` and parent link. A method-sized hit must be able to fetch its full parent through bounded `get_record`. Never compile, solve against SDK JARs, or execute samples; incomplete projects still yield cited partial records.
- Example linking runs after the Javadoc catalog exists and emits `USES_TYPE`, `CONSTRUCTS` and `CALLS` edges with evidence (source range, original token, candidate symbols, selected symbol only when `EXACT`). Same simple name in two packages, or an overload not resolvable by arity/signature, stays `AMBIGUOUS`; unresolvable stays `UNRESOLVED`. Arity alone never selects an overload when types are unresolved.
- Governance: quality labels (official/validated/best-practice/illustrative/legacy) and practice approval come only from governed input, never inferred from filenames or parsers. Missing metadata means no label and no approval. Practices need approval state, owner, source and SDK applicability. Candidate or invalid approvals are rejected from active builds; candidates are kept separately for human review. Vendor guide facts may be cited with no quality label; practices derived from guides need separate approval.
- Recipes: compile as Workflow records of kind `RECIPE`, preserving prerequisites, ordered steps, limitations, linked examples and version metadata. Required dependencies reference stable knowledge IDs with explicit applicability. An absent, incompatible or candidate required dependency blocks activation of the whole build. Dependency cycles are rejected deterministically. Facts are not duplicated into a competing store.
- Guides: ingest only an explicit allowlist of approved local pages/sections chosen from development tasks. Preserve title, ordered prose/snippets, original source/section locator, content hash, and resolved/unresolved references. Report selected/skipped sections and coverage; never imply the full corpus was ingested. Malformed input follows the classified failure policy. Must accept the Epic 9 markdown header (source file, SHA-256, docling version/models) and page/slide locators, and carry a source kind (`guide`, `pdf`, `slide-deck`).
- Practices: versioned Markdown/YAML authoring (stable ID, kind, SDK applicability, citations, owner/approval, dependencies), compiled deterministically into existing storage and index ports. No new runtime database. Symbol-less approved content must be searchable and fetchable with full citations.
- Every primary-content result needs a typed citation: SDK scope, record type, stable record ID, source identity, truthful locator (source range, document/section, later deck/slide). Never fabricate anchors; canonical symbol is optional.
- Offline always: ingestion makes zero network calls; no Python or docling in ingest.

## Technical Decisions

- Identity is domain-owned: pure versioned recipes for symbol, record and edge IDs; SQLite invokes them and enforces uniqueness. Row IDs, search doc IDs, absolute paths and output roots never feed identity. Content joins use stable record IDs, not symbols or tags.
- Two-pass ingestion: the catalog is built first, then examples, guides and recipes resolve references against it. Unresolved references are recorded explicitly, never guessed or dropped.
- Resolution ladder for examples (and guide/converted-document names): FQN literal, explicit import plus exact match, local/same-package declaration, unique wildcard-import match, owner+name+signature/arity, then ambiguous/unresolved. Only an exact match to the version-scoped catalog becomes a verified symbol.
- Storage: canonical SQLite rows (example/class/method records, typed edges); Lucene holds method-sized projections. Ingesters submit logical records through domain ports and write only to build-scoped staging.
- Curated content (practices, recipes) is authored as schema-validated files and compiled to canonical storage. Record type and knowledge kind are independent. Recipe-dependency edges are a separate type family from the 17 SDK relations (13 Javadoc structural, `WORKFLOW_REQUIRES`, three example edges).
- The governance mechanism built in 3.3 is reused by 3.4 to 3.6.
- Contracts (identity/1, schema/3, read-tools/2) are ratified. The recipe dependency-cycle policy is frozen by the contract freeze.
- Deferred, do not build: field read/write edges, control-flow/data-flow, technique tags and `search_concepts`, vector search, `Training` record type and training tools, dedicated guide tools.

## Cross-Story Dependencies

- 3.2 needs 3.1 records and the finished Javadoc catalog.
- 3.3 is the shared governance mechanism; 3.4, 3.5 and 3.6 depend on it.
- 3.4 resolves required dependencies against facts and approved practices (3.3, 3.6) and links examples (3.1/3.2).
- 3.5 feeds Story 9.2, which ingests converted markdown through the 3.5 guides ingester and adds per-file resolved/unresolved name reporting; 9.1 defines the markdown header 3.5 must accept.
- Curation of recipes, guides and practices (3.4 to 3.6) comes after the evaluation protocol and held-out task reservation (Story 10.1), and examples use development-task sources only.
- Before any work on 3.8 (contextual analysis providers): ask the owner whether to run a small 10.1 real-task round first; do not start 3.8 until answered. See epics.md "Before starting Story 3.8".
- Retrieval and tools (4.x, 5.x) serve this content through existing tools with no new tool names; the build validator (6.1) enforces invalid-recipe-dependency rejection.
