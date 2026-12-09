---
title: LuciadLightspeed Knowledge MCP
status: final
created: 2026-08-20
updated: 2026-11-02
planning_application: applied
implementation_application: not-applied
---

# PRD: LuciadLightspeed Knowledge MCP

## 0. Document Purpose

This file defines product requirements. The [roadmap](../../../../docs/roadmap.md) tracks current
capabilities, corpus scope and delivery order. The [approved first-proof change](../../../initiative-luciad-mcp/change-evidence-backed-first-proof/change-evidence-backed-first-proof.md)
sets the first-proof interface and evidence requirements. The approved shared internal-host
deployment remains binding. The [original implementation brief](../../../../docs/luciad-knowledge-mcp-implementation-brief.md)
records the earlier design.

FR-37 remains reserved. The [sprint tracker](../../../implementation-artifacts/sprint-status.yaml)
records individual Work Item states.

## Approved contextual-ingestion amendment — 2026-11-02

The owner approved [the contextual-ingestion proposal](../../sprint-change-proposal-2026-11-02.md),
including batch review before publication. The current coding agent prepares drafts. Automated
provider integrations are parked. The deterministic Java compiler and serving runtime remain
offline. See the roadmap for delivery status and the [contract approvals](../../../../docs/contracts/sign-offs.json)
for technical decisions.

## 1. Vision

A Luciad-first knowledge layer gives coding agents version-scoped SDK facts, cited examples, application context, source-grounded concept and implementation explanations, approved practices and recipes. Knowledge preparation may use an operator-selected paid coding agent or local/self-hosted LLM. Frozen inputs compile into immutable builds; serving remains offline and never invokes an analysis provider. The agent searches knowledge, resolves exact symbols, fetches records/relationships, generates code, batch-checks Luciad symbols, and compiles/tests in its own environment before repair. The service proves catalog membership and supplied evidence; it does not prove compilation, runtime behavior, rendering or non-Luciad dependencies. It must never report an unknown or ambiguous symbol as verified.

## 2. Target User

### 2.1 Jobs To Be Done
- **Developer** integrating LuciadLightspeed: "When I ask my coding agent for a Luciad task, give it authoritative API/context so the generated code uses real, current symbols — not hallucinations." `→ brief §1`
- **Coding agent** (the direct API consumer): "Find workflows/examples, resolve exact symbols and overloads, traverse documented type relationships, and validate all proposed symbols before finalizing code." `→ brief §1, §11`
- **Release operator / corpus owner** (offline ops): "Build, validate, activate, and roll back immutable per-SDK-version indexes inside an air gap without internet access." `→ brief §12, §14`

### 2.2 Non-Users (v1)
- Public, cross-org, or authenticated multi-tenant deployments (deferred to a later authenticated-TLS profile). A single trusted internal team (≤ ~5 developers) on a shared host is served in v1. `→ brief §3`
- Anyone expecting the appliance to generate answers itself — generation stays in the developer's agent. `→ brief §2`
- Public or cross-org consumers — v1 serves a small trusted internal team from a shared host on the internal network, not the public internet. `→ brief §3`

### 2.3 Key User Journeys
The only "UI" is the MCP tool surface consumed by an agent; journeys are tool sequences, not screens.

- **UJ-1. Agent builds a Luciad feature.** `search_knowledge` → `resolve_symbol` → `get_record` / `get_relationships` → generate → `check_symbols` → external compile/test → repair. Cite evidence, check applicability, and report unresolved or untested outcomes. `index_status` establishes build/version/coverage before relying on results.
- **UJ-2. Operator prepares and activates knowledge.** Convert PDF/PPTX with existing Docling where needed → extract source/application/document context → analyze with the configured provider → validate and review the frozen explanations → compile/index offline → validate and atomically activate → serve offline. This is one resumable guide/sample workflow; review waits and analysis failures are explicit. Javadoc-only ingestion remains model-free.

## 3. Glossary

- Record type identifies content structure; knowledge kind identifies its epistemic/governance role. They are separate fields. A Workflow is the existing procedure record carrying `RECIPE` knowledge, rather than a parallel recipe runtime store.
- A symbol coordinate is a domain-owned versioned structure containing SDK/product, version, language, namespace, owner, member, parameter types and element kind. Wire serialization is frozen under 2.8; display names and normalized aliases cannot become alternate identities.
- A stable record ID identifies any content record, including symbol-less content. Symbol coordinates identify API elements and their links. Neither depends on engine row/document IDs or absolute host paths.
- Exact plus BM25 is a supported primary retrieval mode requiring no model. Vector/hybrid mode is a deferred capability with explicit compatibility/failure behavior if later enabled.
- Proof facts record exact membership, ambiguity, unresolved evidence, version and source separately; relevance scores never prove correctness.
- Four knowledge kinds are `AUTHORITATIVE_FACT`, `EXPERT_APPROVED_PRACTICE`, `RECIPE`, `CANDIDATE_LEARNING`. Candidates stay outside active builds. Provenance can establish a vendor fact, but cannot automatically establish practice approval.
- Citations use typed source locators: HTML page/anchor, source range, curated document/section, and later deck/slide. Source identity, SDK scope and stable record ID remain mandatory for primary content; canonical symbol is optional when absent. Missing anchors are represented truthfully; never synthesize a source locator and call it verified.

- **Catalog:** canonical SQLite store for version-scoped records and evidence.
- **Index build:** sealed immutable SDK/build directory; serving is read-only.
- **Manifest:** versioned profile, assets, schema, SDK/build identities, recipe/runtime fingerprints and coverage. Absent capabilities are explicit.
- **Documented SDK universe:** indexed SDK symbols; traversal reports scope and bounds.
- **Quality label:** governance-supplied official, validated, best-practice, illustrative or legacy; independent of practice approval.
- **Technique tag:** deferred grouping metadata; does not gate symbol-less discovery or the first proof.
- **Training:** retired record type (2026-10-29). PDF and slide-deck content is converted to markdown and stored as `Guide` records (FR-39/40).

## 4. Features

Provenance pointers cite the governing brief section. Each FR's *Consequences* are the testable conditions downstream stories must satisfy.

### F1. Context-aware preparation and offline corpus compilation
**Description:** The normal guide/sample workflow includes provider-backed preparation, followed by deterministic offline compilation and offline serving. Preparation may contact only the explicitly configured paid-agent or local/self-hosted endpoint; there is no silent provider fallback. Docling keeps its existing offline conversion boundary. Provider settings and credentials are operator-owned, never MCP inputs. Javadoc-only ingestion and lexical serving need no model.

#### FR-1: File-only first-proof inputs

Consume local Javadocs, examples, guide sections, converted PDF/PPTX Markdown, workflow recipes and curated practices. The normal guide/sample workflow includes provider-backed preparation, followed by deterministic offline compilation and offline serving. Preparation may contact only the explicitly configured paid-agent or local/self-hosted endpoint; there is no silent provider fallback. Docling keeps its existing offline conversion boundary. Provider settings and credentials are operator-owned, never MCP inputs. Javadoc-only ingestion and lexical serving need no model. The Training import/type remains retired; Docling output enters as guides (FR-39/40). No crawler or login automation is added. Completed Story 1.2 history is unchanged; the provider boundary is forward work in 3.7–3.11.

#### FR-2: Profile-aware resumable ingestion

The normal guide/sample workflow prepares source material, extracts catalog/content evidence, preserves application/document context, runs configured contextual analysis, validates/freezes and obtains batch approval for the output, then compiles records/links, indexes, validates and activates an immutable build. Each phase has explicit completion and resumable state. Extraction-only diagnostics never claim contextual-ingestion completion. Javadoc-only ingestion remains model-free. Deterministic compilation retains staging-only checkpoints. The exact/lexical manifest and report explicitly skip deferred embedding/vector stages. Resume verifies source/content and build-recipe hashes; changed inputs start a new build. Interrupted/resumed logical output agrees with uninterrupted output. Parsing queues and catalog/index batches are bounded and reported; release each AST after emitting records/evidence. Malformed sources follow fail-fast or collect-and-continue, but BUILD_INVALIDATING always blocks activation.

#### FR-3: Portable identity, content hashes and versioned reports

Freeze distinct purposes for stable record/edge identity, source/content hashes, build-recipe fingerprint and runtime-compatibility fingerprint in Story 2.8. Relevant logical content/recipe changes affect the appropriate digest; absolute source/output locations do not affect portable build identity. Version the report and include profile, coverage, skipped stages, severity/completion, throughput, errors, batch sizes and exact/ambiguous/unresolved resolution counts grouped by type/kind. Do not equate content hashes with identity fields or build recipe with runtime compatibility.

Replaying identical frozen source, analysis and approval artifacts produces identical logical compiled output; fresh LLM generation is not promised byte-identical. Source, analysis-output, recipe and approval digests bind the final build. Changed relevant inputs invalidate cached analysis and approval; preparation outputs are frozen before final build identity is sealed.

### F2. Javadoc structural parsing & canonical symbols
**Description:** Structure-aware parsing of thousands of Javadoc HTML files across modern and legacy doclet layouts, emitting one record per API element. `→ brief §7`

#### FR-4: Search-index-assisted discovery with fallback
Discovery prefers `*-search-index.js` files and falls back to recursive `*.html` scanning; page type is detected by structure, not filename; nav/tree/help/index pages are excluded from member ingestion; overview/package pages are kept as narrative records. `→ brief §7`
**Consequences (testable):**
- Given fixtures with and without search-index files, discovery finds the same API pages.
- Navigation-only pages produce no API-member records.

#### FR-5: Modern + legacy layout parsing
Both `section.class-description`/member-summary/`section.detail` and `ul.blockList`/`li.blockList`/`h3`/`h4` layouts parse into the same extracted fields (module, package, FQ type, kind, modifiers, type params, superclass, interfaces, known subclasses, description, fields, constructors, per-overload methods, param/return/throws, since/deprecated/see-also, source path + anchor). `→ brief §7`
**Consequences (testable):**
- Modern and legacy fixtures of the same class yield equivalent catalog records.
- Broken/incomplete HTML degrades gracefully under the configured policy.

**Forward fidelity clarification (2026-10-21, implementation in 2.9–2.11):** FR-5 extraction must feed durable documentation content, not only identity/location rows. Preserve all owned descriptions, code whitespace, ordered lists/tables, parameter/type-parameter documentation, API/implementation notes and original links. Retain package/overview narratives separately from API symbols. Reopening a built store without input files must retain content and truthful citations. Reconcile discovered-page and emitted-content dispositions; explicitly identify partial, failed, excluded and unsupported sources. Story 2.8 owns the payload/schema/locator/hash/limit contracts and required technical sign-off. This clarifies forward delivery; completed story acceptance is unchanged.

#### FR-6: One record per API element (overloads distinct)
Each semantic API element is exactly one primary retrieval record; unrelated APIs are never merged into fixed token windows; every method overload is a separate record. Long narrative may have secondary chunks that retain full symbol + source metadata. `→ brief §7`
**Consequences (testable):**
- Two overloads of the same method produce two records with distinct canonical symbols.
- No primary record spans more than one semantic API element.

#### FR-7: Domain-owned versioned symbol coordinates

Use one domain-owned versioned coordinate containing SDK/product, SDK version, language, namespace, owner/type, member, parameter types and element kind. Overloads remain distinct. Simple-name, dotted-member, erased-generic and camel-case aliases are lookup aids, never alternate identities. Freeze serialization and known-answer round trips in 2.8; preserve completed 2.3 history.

### F3. Canonical catalog & relationship graph
**Description:** A versioned SQLite catalog plus a typed relationship graph built by a mandatory two-pass process, traversable with bounded recursion. `→ brief §3, §6, §7`

#### FR-8: Versioned canonical storage and stable record identity

SQLite persists unique version-scoped symbols and stable record IDs, including symbol-less content, using domain-owned identity recipes. Record/edge IDs never depend on row IDs, search document IDs, absolute paths or output location. Preserve source locators truthfully, including absent anchors. Story 2.8 freezes schema/build metadata, uniqueness and explicit migration or rebuild-only rejection of provisional stores; completed 2.4 is not reopened.

#### FR-9: Two-pass typed relationships with explicit producer ownership

Pass one builds the catalog and source locator map; pass two resolves references with the two specified inverse pairs reconciled. The eventual 17-type SDK/example/workflow family comprises 13 Javadoc structural types (2.5), WORKFLOW_REQUIRES (3.4), and USES_TYPE/CONSTRUCTS/CALLS (3.2). Test each at its producer. Parameter/return/field/exception types link only when resolvable. Curated-knowledge dependency relations receive a separate versioned typed contract in 2.8; do not append ad-hoc SDK enum values.

#### FR-10: Explicit unresolved and ambiguous evidence

Persist original token/locator, SDK scope, candidate IDs when applicable, status/kind and reason. External/undocumented references remain unresolved; competing matches remain ambiguous with no selected exact target. Evidence remains retrievable and never becomes a guessed edge. Partial records require valid provenance. Invalid required recipe dependencies block activation; ordinary contract-permitted incomplete source evidence does not.

#### FR-11: Bounded typed traversal

Direct/recursive traversal is cycle-safe, version-isolated and deterministically ordered. Enforce finite depth, visited-node/edge, result, execution and continuation budgets frozen in 2.8. Report scope, limits and truncation; bounded results never prove graph completeness. SDK traversal and explicitly requested knowledge-dependency traversal remain distinct. Test cycles, empty graphs and below/above-limit cases.

### F4. Example, workflow & guide ingestion and linking
**Description:** JavaParser-based ingestion of examples and workflow docs, plus HTML-article parsing of guide/tutorial pages, preserving complete source/content, extracting Luciad references, and linking to the catalog — never compiling or executing. `→ brief §2, §8`

#### FR-12: Example parsing preserves complete source (no execution)
`.java` examples are parsed with JavaParser AST; complete source is preserved **once**; the ingester emits **three levels of record — whole example, declared class/interface, and method/constructor**. Child (class/method) records are canonical SQLite rows linked to the parent example, each storing a `SourceRange` (relative path, start/end line+column) and the minimum source text needed for search and citation; Lucene holds method-sized projections. Examples are never compiled or run. `→ brief §8` *(Expanded 2026-08-25 Sprint Change Proposal — AD-30.)*
**Consequences (testable):**
- The complete original source is retrievable via bounded `get_record`.
- A method-sized search hit can fetch its complete parent example.
- Every class/method record and every source-derived edge carries a `SourceRange` and citation.
- No build or execution of any sample occurs during ingest (asserted by code review + absence-of-build test).

#### FR-13: Luciad reference extraction & catalog linking
Luciad imports and syntactically identifiable type/member references are resolved against the catalog after Javadocs are indexed, using a **fixed resolution ladder** (FQN literal → explicit import + exact match → local/same-package declaration → unique wildcard-import match → owner+name+signature/arity match → ambiguous/unresolved). Each resolved reference emits a typed edge (`USES_TYPE`/`CONSTRUCTS`/`CALLS`, AD-30) carrying **resolution evidence** (source range, original token, candidate canonical symbols, selected symbol only when status is `EXACT`). Only an `EXACT` match becomes a verified Luciad symbol; `AMBIGUOUS` and `UNRESOLVED` references stay explicit and are never promoted (AD-4, AD-7). `→ brief §8` *(Expanded 2026-08-25 Sprint Change Proposal — AD-30.)*
**Consequences (testable):**
- A symbol can retrieve its linked examples via `search_knowledge` / `get_relationships`.
- Two packages exposing the same simple class name stay `AMBIGUOUS` unless source context selects one exactly.
- Overloaded methods stay `AMBIGUOUS` when parameter info is insufficient.
- An incomplete example project still produces cited partial records without an SDK JAR or build execution.
- An unresolvable reference is recorded as unresolved, never fabricated.

**Forward gate:** Story 2.8 approved contracts precede example implementation; arity uniqueness alone cannot prove an overload when parameter types cannot resolve. Development-task sources only; 10.1 reserves held-out tasks before curation.

#### FR-14: Governance-supplied quality and approval

Retain official/validated/best-practice/illustrative/legacy quality labels from governed input; filenames and parsers never infer quality. Vendor provenance alone establishes official facts, not approved practices. Practices require explicit approval/owner/provenance and SDK applicability. Missing sidecars imply neither label nor approval. Retrieval can prefer current official/validated/best-practice examples without treating quality as practice approval. Candidate and invalid approval records cannot enter active builds. Broad technique vocabulary is deferred and does not gate 3.3–3.6.

#### FR-15: Compile workflow recipes and required dependencies

Preserve prerequisites, ordered steps, limitations, linked examples and version metadata. Compile Workflow records with RECIPE kind, stable required knowledge IDs and explicit applicability. Resolve dependencies against compatible facts/approved practices; absent, incompatible or candidate required dependencies block activation. Freeze cycle policy in 2.8 and reject invalid graphs deterministically. Check applicability before recommendation; no duplicated versioned facts or second runtime recipe database.

#### FR-35: Selected local guide sections

Story 3.5 consumes an explicit allowlist of approved local guide pages/sections selected using development tasks. Preserve title, ordered selected prose/snippets, original source/section locator and content hash. Report selection/skips and coverage without claiming full-corpus ingestion. Malformed content follows the classified failure policy. Broad guide ingestion remains deferred.

#### FR-36: Guide evidence and governance

Resolve selected guide references against the version-bound catalog; retain exact/ambiguous/unresolved evidence and never guess. Vendor facts can be cited without invented quality labels; guide-derived engineering practices require separate human approval. Serve fully cited symbol-less sections through common tools.

**Contextual handoff (2026-11-02):** FR-51–55 extend guide/sample ingestion with application context and source-grounded explanations. Original content, exact API linking and recipe/practice governance remain intact. Directory/package structure supplies application grouping, including nested packages and shared-helper distinctions; the model consumes that grouping. Guide analysis retains document context and procedural caveats; converted guides retain page/slide provenance and notes distinctions. Inferred concept associations use a separately versioned relationship family, not governed technique tags. Source coverage and analyzed/approved/rejected/failed coverage are reported separately.

#### FR-37: (reserved — intentionally unassigned)
No requirement carries this number. The gap is intentional; FR numbering jumps FR-36 → FR-38 across the PRD, architecture spine, and epics, with no lost requirement.

#### FR-42: Cross-cutting technique tags [DEFERRED]

**Disposition (2026-10-02):** Historical intent below is retained for reactivation only, not first-proof acceptance. No placeholder capability is exposed. Reactivation requires a diagnosed task gap, controlled benefit, preserved safety metrics and owner approval; training also requires provenance/governance/version decisions.
*(Added 2026-08-21, Sprint Change Proposal.)* A curated, fixed vocabulary of coding-technique/best-practice labels (e.g. `resource-lifecycle`, `builder-pattern`, `listener-chaining`) is supplied only via the same governance sidecar mechanism as FR-14, attachable to `Example`, `Workflow`, `Guide`, and `Training` records — never `ApiElement`/Javadoc records — independent of whether the record has a resolved canonical-symbol link. Filename/code-shape/prose inference never assigns a technique tag; a tag value outside the published vocabulary is rejected at ingest, not silently accepted or coerced.
**Consequences (testable):**
- A record with no sidecar-supplied technique tags is retrievable with an empty tag set, never a guessed one.
- A record whose sidecar specifies a technique tag outside the curated vocabulary fails ingest validation with a structured error naming the offending value.
- A `Guide` or `Training` record with no resolved canonical-symbol link remains discoverable via its technique tags (see FR-43), closing the symbol-less-content discoverability gap.

### F5. Exact and lexical retrieval with gated semantic enhancement
**Description:** Source-bound exact resolution with optional target context plus BM25 is the supported first-proof mode; vector search and fusion require later evaluation and approval.

### Approved SDK guidance policy — 2026-10-21

Default answers provide useful normal guidance with ordinary citations to the actual source version. A user on 2023.1 can use documentation from 2023.5 without a mandatory SDK prompt, mismatch error, automatic UNVERIFIED/incompatible warning or inferred API absence. Target labels, proximity and missing target documentation are not change evidence. Only concrete, cited introduction/removal/behavior-change evidence relevant to the supplied target may produce a specific notice. GENERAL guidance has explicit unrestricted target applicability while retaining approval/provenance. Exact source identity does not prove tested compatibility in the target. Missing all usable evidence is a source-availability/not-found outcome. Explicit source filters remain possible and are never derived automatically from target context. This policy is approved; technical schema/identity/interface sign-offs remain pending. read-tools/2 implements policy/contracts only; downstream retrieval/MCP integration remains required.

#### FR-16: Source-bound exact resolution with optional target context

Keep optional user target SDK separate from actual source SDK/build. Missing exact-target documentation must not block available-source retrieval, resolution or symbol checks. Known signatures resolve to exact cited-source identity or explicit ambiguity/unresolved state, without asserting tested target compatibility. Exact matches lead ranked candidates; BM25 relevance never proves identity or applicability. Canonical fixtures achieve 100% exact lookup with no foreign-source attribution or silently selected overloads.

#### FR-17: BM25 and scoped knowledge filters

Index canonical/normalized exact, prefix and camel-case fields plus prose, params, returns, exceptions and selected example/workflow/guide/practice text. Support highlighting and SDK version, record type, knowledge kind, applicability, governance/provenance, package/kind/deprecation/quality filters. Stable record IDs identify and deduplicate all content, including symbol-less records. No model or technique vocabulary is required.

#### FR-18: Local ONNX vector search with lexical fallback

**Reactivated by the owner 2026-12-03** (4.3–4.5, 4.7). The disposition below is history.

**Disposition (2026-10-02):** Historical intent below is retained for reactivation only, not first-proof acceptance. No placeholder capability is exposed. Reactivation requires a diagnosed task gap, controlled benefit, preserved safety metrics and owner approval; training also requires provenance/governance/version decisions.
Vector search runs over normalized semantic records using a locally-supplied ONNX model + tokenizer; the service never downloads a model; model-load failure is explicit; fallback to lexical occurs only when configured and is visible in `index_status`. `→ brief §9`
**Consequences (testable):**
- With no model present and fallback disabled, hybrid mode fails explicitly (does not silently degrade).
- `index_status` reports retrieval mode and model status accurately.

#### FR-19: Bounded cited lexical result assembly

Story 4.6 assembles exact/lexical candidates with governance/applicability/content-citation checks, deterministic stable-ID deduplication/order and bounded relationship enrichment. Filter-only browse is deterministic. Bound internal work as well as payload and expose exact/lower-bound/unknown counts, empty reason, truncation and continuation. Vector fusion stays deferred in 4.4, never marked completed by this capability transfer.

#### FR-20: Fingerprint-consistent embedding

**Reactivated by the owner 2026-12-03.** The disposition below is history.

**Disposition (2026-10-02):** Historical intent below is retained for reactivation only, not first-proof acceptance. No placeholder capability is exposed. Reactivation requires a diagnosed task gap, controlled benefit, preserved safety metrics and owner approval; training also requires provenance/governance/version decisions.
The same pinned model, tokenizer, preprocessing, normalization, dimensions, and query instructions are used for indexing and runtime queries; navigation/duplicate/boilerplate/empty content is excluded from embedding. The embedding fingerprint is a schema-level property, not per-record-type — adding the guide record type does not itself change the fingerprint definition (see NFR-14), only what content is embedded under it. `→ brief §9`
**Consequences (testable):**
- An index whose embedding fingerprint differs from the runtime model is rejected (see FR-27).
- Embedded content excludes navigation and empty records.

### F6. MCP tool surface
**Description:** Exactly six read-only tools: `search_knowledge`, `resolve_symbol`, `get_record`, `get_relationships`, `check_symbols`, `index_status`. Earlier 15 → 17 → 19 → 20 tool amendments remain historical; specialized aliases are deferred.

#### FR-21: Knowledge search, symbol resolution and record fetch

Expose search_knowledge, resolve_symbol and get_record. Search all eligible kinds with scoped filters and deterministic filter-only browse, returning stable IDs and available sections. Resolve returns exact/ambiguous/unresolved with version scope. Fetch supports bounded ID batches and optional sections with per-ID not-found/oversize outcomes. Never invent symbols or silently select an overload.

#### FR-22: Typed relationships through one tool

Expose get_relationships with edge-family/type, direction, depth and implementation/subclass filters, including concrete/abstract/deprecated/example-used/recipe-recommended context when supported. Enforce 2.7/2.8 budgets and return typed evidence/citations, scope and truncation. Distinguish SDK links from curated dependencies; no completeness claim beyond evidence or traversal budget.

#### FR-23: Example and workflow capabilities through common tools

Use search_knowledge, get_record and get_relationships for examples/workflows; expose no extra tool names. Preserve quality/provenance, linked symbols, parent/source retrieval and applicability. Full source is requested through bounded get_record; a method-sized hit can fetch its complete parent via sections/continuation within the response cap.

#### FR-24: Bounded symbol checking and index status

Expose check_symbols and index_status. Bounded batches return exact-valid, ambiguous-with-candidates or unknown for the bound SDK/build; neither unknown nor ambiguous is reported valid. Status reports active SDK/build/schema/fingerprint versions, counts/coverage, skips/errors, ingestion time, retrieval mode and available capabilities. No-model lexical operation is healthy. Neither tool compiles code.

#### FR-38: Guide access through common tools; aliases deferred

Selected guide search/fetch acceptance belongs to search_knowledge and get_record under 5.1/5.3. Return complete typed citations and bounded selected content, with not-found on unknown IDs. Dedicated search_guides/get_guide aliases (5.3b) are deferred, not exposed as placeholders.

#### FR-41: Training tools [RETIRED]

**Retired (2026-10-29):** Converted PDF and slide-deck content is served as `Guide` records by the six tools. No training tools will be built.

**Disposition (2026-10-02):** Historical intent below is retained for reactivation only, not first-proof acceptance. No placeholder capability is exposed. Reactivation requires a diagnosed task gap, controlled benefit, preserved safety metrics and owner approval; training also requires provenance/governance/version decisions.
*(Added 2026-08-21, Sprint Change Proposal.)* Implement `search_trainings` (natural-language/keyword query over the training-deck corpus, filterable, citation-bearing per FR-31) and `get_training` (fetch a full training record by stable ID with citation), both following the same structured-response conventions as the other retrieval tools.
**Consequences (testable):**
- `search_trainings` returns citation-complete results ranked by relevance to a conceptual query.
- `get_training` returns the full training record only via this explicit tool, never embedded inline elsewhere.

#### FR-43: Concept/technique search tool [DEFERRED]

**Disposition (2026-10-02):** Historical intent below is retained for reactivation only, not first-proof acceptance. No placeholder capability is exposed. Reactivation requires a diagnosed task gap, controlled benefit, preserved safety metrics and owner approval; training also requires provenance/governance/version decisions.
*(Added 2026-08-21, Sprint Change Proposal.)* Implement `search_concepts` (query by one or more technique tags — FR-42 — across `Example`, `Workflow`, `Guide`, and `Training` records in one federated, deduplicated, citation-complete result list, following the same fused-list convention as hybrid retrieval's FR-19). An unrecognized tag value is rejected with the valid vocabulary listed, never silently ignored.
**Consequences (testable):**
- `search_concepts` returns a single fused list spanning all four taggable record types, each entry citation-complete per FR-31.
- A query naming an unrecognized technique tag returns a structured error listing valid tag values, never an empty or guessed result.

#### FR-25: Six read-only tools with bounded contracts

Streamable HTTP /mcp, optional stdio, shared versioned request/result/error codes and timeouts. Default page 10, hard cap 50, ≤1 MiB serialized response. Story 2.8 freezes finite query/input, ID/symbol batch, candidate, traversal, trace and time caps. Oversized content uses bounded sections/continuation or a structured size error. Cursors bind query/version/build and reject or explicitly restart stale scope. Agent inputs cannot accept credentials, host paths, endpoints, model/device settings or activation controls.

### F7. Index lifecycle: immutable build, validate, activate, roll back
**Description:** Every index is an immutable per-SDK-version build; validation precedes atomic activation; rollback flips only the active pointer; incompatible indexes are rejected. `→ brief §12`

#### FR-26: Shared validation and atomic activation

One BuildValidator checks integrity, schema/version, identities, required dependencies and capability compatibility before publishing a sealed immutable build. BUILD_INVALIDATING outcomes, unknown/stub SDK versions, corrupt data, identity collisions and invalid required recipes reject activation. Legal unresolved/ambiguous source evidence remains explicit. Serialize competing writers and test interrupted staging/activation; active data is never mutated.

#### FR-27: One compatibility policy on every load path

CLI validation/activation and MCP startup/reload/rollback/restore use the same BuildValidator and rejection reasons. Unknown schemas/profiles or mismatched declared assets fail closed. Lexical requires no model; vector assets are checked only for an approved declared capability. A tested migration produces a separately validated new build; no bypass route.

#### FR-28: Reader-safe rollback and isolated versions

Retain current and previous builds where storage allows, preserve an explicit source default and pin each request to one immutable source/build handle. Revalidate current runtime compatibility before rollback; no deletion while readers reference a build. Invalid replacement keeps the valid current handle serving; invalid cold start fails clearly. Optional target SDK context does not restrict source selection. Use one configured usable source within finite budgets unless an explicit source filter is supplied; preserve source isolation and never merge graph evidence across sources. Combined-source/migration engines remain deferred.

#### FR-29: Manifest-complete backup and shared restore validation

Back up manifest, catalog, Lucene, versioned report, configuration, checksums and all profile-declared assets together. Lexical explicitly declares no model and needs none; missing declared assets invalidate backup. Restore uses the shared BuildValidator and never trusts historical validation alone.

### F8. Agent guidance & citations
**Description:** A shipped agent skill file enforcing mandatory retrieval behavior, plus universal citation on primary results. `→ brief §9, §11`

#### FR-30: Six-tool agent guidance and external truth boundary

Ship agent/SKILL.md using only the six actual names: retrieve → resolve → fetch context/relationships → generate → batch-check → external compile/test → repair. Preserve exact constructors/overloads, implementation lookup, cited approved examples and applicability checks, no memory-invented APIs, and honest unresolved/untested reporting. Include one worked display-a-point sequence, build on 5.8 and make guidance usable for 10.2 evaluation. The MCP service proves catalog membership/evidence, not compilation/runtime/rendering/non-Luciad dependencies.

#### FR-31: Typed citations on every primary content result

Require SDK scope, record type, stable record ID, source identity and truthful typed locator: HTML page/anchor, source range, curated document/section, and later deck/slide. Canonical symbol is present only when resolved; missing anchors are represented honestly, never fabricated. Citation completeness is 100%, including symbol-less practices/guides and dependency evidence. Do not filter exact/ambiguous/unknown verdicts for absent content citations; optional diagnostic provenance is separate.

### F9. Packaging, deployment & offline/security posture
**Description:** One Docker image with `ingest`/`validate-index`/`serve` modes, deployable on a shared internal host, air-gap transferable. `→ brief §3, §5, §13, §14`

#### FR-32: Internal-host serving image and offline deployment

One serving image provides ingest/validate-index/serve; Compose separates ingestion and read-only serving, pull_policy: never, non-root, read-only root FS where practical, cap-drop ALL, no-new-privileges and read-only proprietary inputs. Bind the shared internal host for a trusted team of about five or fewer, never public internet. Retain zero egress; no new authentication/TLS/tenant scope. First-proof assets require no ONNX model or Docling/training image; 8.4 is superseded by 9.3 (separate docling conversion worker).

#### FR-33: Capability-complete air-gap release bundle

Bundle serving image tar, SHA256SUMS, SBOM, install documentation, frozen index and exactly the profile-declared assets with licenses. No model or training image is required for lexical. Verify tamper detection and clean networking-disabled load/ingest/serve smoke tests; document prebuilt transfer and approved in-gap rebuild. Existing legal/provenance/NFR/release approvals remain required, not passed by the proof.

#### FR-34: Headless CLI and shared diagnostics

Retain ingest, validate-index, serve and stats with documented flags and exit codes. CLI diagnostics use the same application query/proof services as MCP under operator-owned configuration and bounded output. Freeze diagnostic spelling/CLI transition in 2.8. Story 6.5 delivers non-success for build-invalidating ingest and report-write failure semantics early; 8.3 completes help/headless/release documentation.

### F10. PDF and slide-deck conversion into guides
**Description:** A docling step, run before ingest, converts PDF and PPTX files into markdown that the guides ingester stores as `Guide` records linked to the catalog. Ingest and serve stay offline and contain no Python or docling; docling's models are downloaded once on a machine with internet access. *(Owner decision 2026-10-29; replaces the deferred training-material design from 2026-08-21.)*

#### FR-39: PDF and slide-deck conversion before ingest

**Owner decision (2026-10-29):** Replaces the deferred training-deck design. A docling conversion step, run before ingest and outside the Java ingest and serve paths, converts local PDF and PPTX files into markdown in the guides input folder. Each file records the source file, its SHA-256, the docling version and model identifiers, and a page or slide range per section. That markdown is the frozen source of record. Conversion runs with networking disabled from models downloaded once on a machine with internet access; ingest and serve stay zero-egress (AD-9) and contain no Python or docling. Malformed files are reported and skipped; unchanged files are not converted again.
**Consequences (testable):**
- Conversion with networking disabled succeeds when the models are present and fails with a clear error when they are not.
- Re-running on unchanged files leaves their markdown byte-identical.
- Every ingestion test, including converted guides, still asserts zero egress.

#### FR-40: Converted-document records and catalog linking

**Owner decision (2026-10-29):** Converted sections are stored as `Guide` records; there is no `Training` record type. Each cites its source file and page or slide range (FR-31). Luciad names in section text, tables and code blocks are resolved against the catalog using FR-7's keys after Javadocs are indexed; unresolved names stay explicit per FR-10.
**Consequences (testable):**
- A resolvable name in a converted section links to its catalog record.
- An unresolvable or OCR-damaged name is recorded as unresolved, never guessed.
- The ingestion report counts resolved and unresolved names per source file.
- Every `Guide` record carries a source kind (`guide`, `pdf` or `slide-deck`) set from its input file type, shown in results and usable as a search filter.

### F11. Evidence contracts, governance and evaluation

#### FR-44: Structured SDK identity and frozen portable contracts

Structured SDK identity and frozen portable contracts. Versioned known-answer symbol/record/edge/build recipes; stable IDs unchanged by output-root relocation; unknown SDK version cannot activate.

**Coverage:** 2.8; AD-3/12/17/18/22/32.

#### FR-45: Governed compiled knowledge

Governed compiled knowledge. Four knowledge kinds; schema-validated deterministic authoring; candidates outside active builds; practices require approval; required recipe dependencies resolve compatibly; inapplicable recipes are not recommended.

**Coverage:** 2.8, 3.3/3.4/3.6, 6.1; AD-14/31.

#### FR-46: Shared build validation

Shared build validation. All startup/load/activation/reload/restore routes use one validation policy and return equivalent rejection reasons for the same invalid artifacts.

**Coverage:** 2.8, 5.6, 6.1–6.5; AD-5/6/23/33.

#### FR-47: Honest bounded interface

Honest bounded interface. Six read-only tools share explicit proof, route, coverage, empty reason and continuation semantics; no bounded query claims exhaustive results without proof.

**Coverage:** 2.8, 4.6, 5.1–5.7, 7.2; AD-11/15/19/20/24/35.

#### FR-48: Controlled outcome evaluation and governed improvement

Controlled outcome evaluation and governed improvement. Predeclared paired treatments, held-out protection and cost reporting; every accepted correction has human approval and a permanent regression before activation.

**Coverage:** 10.1–10.4; AD-34.

#### FR-49: Contract-change and verification gates

Contract-change and verification gates. Schema/format changes have version/changelog or reviewed exemption; Windows/Linux known answers and selected mutations demonstrate critical tests can fail.

**Coverage:** 2.8 and affected 6.x/10.x implementation; AD-32/34.

#### FR-50: Shared application services

Shared application services. CLI diagnostics and MCP produce equivalent logical proof/coverage results for identical build/query/scope, excluding transport-specific wrapping. Neither compiles generated code; evaluation does so externally.

**Coverage:** 2.8, 6.5, 7.1, 10.2; AD-1/36.

### F12. Contextual guide and sample knowledge

#### FR-51 — Application/document context

Preserve sample directory/package hierarchy and derive application grouping and file membership from that existing structure by default, without model-generated regrouping. Retain relevant entry points/resources and document hierarchy in a bounded inventory. Do not treat every Java package as a separate application: preserve nested packages within their sample root and distinguish shared utilities. Permit owner overrides only where structure is unclear; report partial or ambiguous membership.

#### FR-52 — Grounded contextual analysis

Normal guide/sample ingestion produces concept descriptions and explanations of implementations/procedures across relevant sections/files and APIs. Each substantive claim links to evidence with stable source IDs, hashes and typed locators. Preserve original material separately; unsupported claims or insufficient context are explicit outcomes.

**Amendment (2026-12-03):** Related article sections, training sections, whole samples and pictures are grouped across sources by vectors and exact links. Cited, checked analysis names each idea, its members' roles and its relations to other ideas and APIs. Summaries form levels up to broad topics. Sample application membership is unchanged.

#### FR-53 — Configurable providers

Support a paid coding-agent execution adapter and local/self-hosted LLM endpoint adapters, including LiteLLM/Ollama configurations. All emit one versioned output contract. Operator settings own provider/model/endpoint, credential references, input scope and bounded concurrency/time/token/cost/retry controls where supported. No implicit provider substitution or runtime provider dependency.

#### FR-54 — Derived-knowledge lifecycle

Retain analysis provenance, evidence associations, scope, review state, input/recipe/output digests and stage outcomes. Validate structural evidence independently of generated text. Candidate interpretations remain outside active stores until explicit approval under the adopted policy. The model cannot declare an API exact, approve a practice or activate a build. Resume/replay uses frozen artifacts and invalidates stale analysis when relevant inputs change.

#### FR-55 — Stored retrieval

Approved contextual knowledge and application/concept/evidence associations are stored in the existing canonical backend and indexed for existing `search_knowledge`, `get_record` and `get_relationships`. Bound multi-source evidence and traversal; expose derived provenance and honest coverage. Serving requires neither credentials nor the original model. Exact API lookup/checking behavior stays unchanged.

**Amendment (2026-12-03):** Links run both ways between an idea and its sources and APIs, and search results return them.

#### FR-57 — Pictures

Keep article pictures, sample thumbnails and training slide pictures as cited evidence of their section or sample, and embed them in the same vector space as text. Javadoc pictures are an open owner decision.

**Publication policy:** Generated explanations begin as candidate interpretations outside active stores. The corpus owner approves a frozen batch before publication, recording owner, evidence and output digest. Changed source or generated output invalidates that approval. Published explanations retain an explicit derived classification and multiple source-evidence references; model output is not authoritative API proof and cannot assign practice approval or activate builds.

**Delivery ownership:** 3.7 context/contracts → 3.8 providers → 3.9 analysis → 3.10 storage/retrieval → 3.11 complete workflow. Guide paths use 3.5/9.2 and existing 9.1 output.

### F13. Local ingestion console and knowledge viewer [DEFERRED]

#### FR-56: Personal local operator webpage

**Owner decision (2026-11-02):** Retain the webpage as a separate future feature, outside the approved contextual-ingestion amendment. A personal webpage on the same machine as source folders/database selects and saves source folders, inventories material types, triggers existing Docling conversion as a separate step, operates ingestion with phase-specific progress/failures, and browses stored knowledge through a searchable list and focused expandable graph with shared details/selection. Reuse existing application/query/pipeline services; no pipeline designer or new backend is implied.

**Disposition:** Feature/Epic 11 is a deferred envelope, not an implementation-ready story or a prerequisite of pipeline delivery. Refine folder access, local operator job/control routes, architecture/access/UX boundaries and capability reporting before explicitly scheduling it. Keep administrative controls separate from the six read-only agent tools. Current MCP-only and no-human-screen statements describe active delivery; no runtime listener or security contract is silently changed.

## 5. Non-Goals (Explicit)

No compilation/execution of generated apps or ingested samples, SDK JAR lookup, sample Maven/Gradle execution, runtime answer generation, package hosting, external vector/graph database or semantic-web platform. Provider-backed analysis is permitted only in preparation, outside deterministic Java compilation and MCP serving. The evaluation harness compiles/tests externally with separately supplied SDK/build prerequisites.

No public or authenticated multi-tenant deployment, no public-base/private-overlay layering, crawler, portal client, cloud embeddings, telemetry, update checks or runtime internet. No Docling/Python/provider access inside deterministic Java compilation or serving; provider preparation follows FR-53 and Docling follows FR-39. No inferred practice approval or autonomous knowledge promotion. Proprietary Luciad inputs are never committed; tests use synthetic fixtures.

## 6. MVP Scope

### 6.1 First product proof

Contract freeze (2.8), source-bound exact/BM25 retrieval with optional target context, the six tools, selected approved task-relevant content, initial guidance, immutable validation/atomic activation and controlled evaluation. Freeze 10.1 protocol and reserve held-out tasks before curation. Finish 2.5 review, then 2.6/2.7 → 2.8 → 4.1/4.2/4.6 + 6.1/6.2/6.5 + 5.7 → tools/content/guidance → 10.2/10.3/10.4. Minimum lifecycle cannot be bypassed for proof acceptance.

**Current forward scope/order (2026-11-02):** Preserve the delivered Javadoc/sample slice and completed-story history. Extend Epic 3 with contextual ingestion before remaining hardening, retaining minimum lifecycle correctness. Start 3.7 and the 3.5/9.2 source path, then 3.8–3.11. Guides/samples are not fully ingested until the required analysis, review and compilation outcomes are complete. Use synthetic fixtures first; 10.1 precedes evaluation-material tuning and outcome claims. Webpage, vectors and additional tool names are not included.

The 2026-12-02 [MVP delivery order](../../../../docs/roadmap.md#agreed-order) puts the configured source build first, followed by a first approved batch of linked explanations and a real development task that uses them. Compare that batch under the agreed evaluation protocol before expanding across the corpus. The existing proof and release requirements apply.

**MVP scope (owner, 2026-12-04):** 3.12–3.14, 4.7, 9.4, 3.11 and 4.4 linked results are in the MVP, in the order of the [change proposal](../../sprint-change-proposal-2026-12-03.md). This replaces the vector exclusions above and below.

**MVP scope (owner, 2026-12-09):** The MVP is the product an agent uses: the six tools over the ingested sources, pictures, idea groups and approved explanations, checked by one real development task through the app. Controlled evaluation (10.1–10.4), the remaining lifecycle work (6.3–6.5), citation guarantees (7.2), packaging (8.1–8.3, 9.3) and team workflows and practices (3.4, 3.6) are parked. This replaces the evaluation and minimum-lifecycle requirements above. [Change proposal](../../sprint-change-proposal-2026-12-09.md)

### 6.2 Production release

**Parked by the owner on 2026-12-09** ([change proposal](../../sprint-change-proposal-2026-12-09.md)).

Complete lifecycle/rollback/backup, offline packaging, approved NFR evidence, corpus/legal/governance and release sign-offs. A successful product proof does not establish production release acceptance.

### 6.3 Gated scope

Vectors/fusion; full guide corpus; training record type/tools (retired); broad technique vocabulary/concept tool; specialized aliases/migration tools; multi-SDK/plugin architecture; external-agent installer; conversation mining; autonomous promotion/self-repair; extra databases/runtimes/graph/semantic-web infrastructure. Reactivate only for a diagnosed gap, controlled benefit, preserved safeguards and owner approval. Task-relevant guide sections/practices/recipes and PDF/PPTX conversion into guides (F10) remain in scope. Authenticated-TLS multi-tenancy and public/private overlays remain outside v1.

## 7. Success Metrics

Derived from brief §15 key measures and §14 targets; each validates the noted FR(s)/NFR(s).

**Primary**
- **SM-1: Exact canonical lookup = 100%** on indexed fixtures (exact/lexical; deferred enhancements must preserve this). Validates FR-16, FR-21. `→ brief §15`
- **SM-2: Unknown-symbol safety = never marked valid.** Validates FR-10, FR-24, FR-30. `→ brief §15`
- **SM-3: Natural-language retrieval ≥ 90%** of approved conceptual gold queries return an expected workflow/example/API record in the top 5 (provisional retrieval diagnostic; per-query results retained; B2 must explicitly reconcile and approve the threshold). Validates FR-16–FR-19. `→ brief §15, §18`
- **SM-4: Citation completeness = 100%** of returned primary records. Validates FR-31. `→ brief §15`
- **SM-5: Source isolation** - no foreign records/edges in a pinned source; optional target context may differ from it. Missing target docs never imply target API absence; combined-source engines remain deferred. Validates FR-28.

**Secondary**
- **SM-6: Overload ambiguity always explicit.** Validates FR-6, FR-21. `→ brief §15`
- **SM-7: Relationship integrity** — all resolvable synthetic links produce correct typed edges. Validates FR-9. `→ brief §15`
- **SM-8: Deferred vector-benefit gate** — a future hybrid configuration must demonstrate benefit over the lexical baseline before activation of that scope. Validates FR-18, FR-19. `→ brief §15`
- **SM-9: Offline operation** — zero external calls during deterministic Java compilation and serving, plus offline Docling conversion; provider preparation is separately labeled and measured. Local-only preparation makes no external calls. Validates NFR-11, FR-1/32/53.

**Counter-metrics (do not optimize)**
- **SM-C1: Do not raise SM-3 by weakening exact-symbol safeguards.** Counterbalances SM-3 against SM-1/SM-2 — if retrieval misses the diagnostic target, diagnose routing/content gaps and compare controlled treatments; never hide the miss by relaxing exact validation. `→ brief §15`

- **SM-10: Agent outcomes.** Story 10.1 predeclares success rubric/improvement rule for 20–30 representative tasks, development/held-out separation, paired treatments, repeat policy and budgets. Report task completion, initial/final compile results, unknown/wrong-version/overload usage, citations/practice adherence, calls/tokens/time/repairs and build/indexing cost separately, including failures and uncertainty. Missing external SDK/build prerequisites are blocked/not-run, never passed.
- **SM-11: Trust and portability.** Zero candidate/unapproved knowledge or invalid required dependencies in active builds; Windows/Linux logical known answers agree; selected critical mutations are detected; every corrupt/incompatible build entry path fails closed. No measured success is claimed by planning approval.

**Contextual evaluation (2026-11-02):** Compare extraction-only and context-enriched builds with frozen source inventory, analysis recipe/provider/output and approval state. Measure cross-file grounding, grouping errors, unsupported claims, coverage, retrieval usefulness, downstream outcomes and preparation tokens/time/cost/retries separately from query costs. Keep held-out answers inaccessible to analysis; valid JSON alone is not evidence of semantic quality.

## Cross-Cutting NFRs

From brief §14. All are *initial v1 targets*; changes require product- and technical-owner approval, not silent relaxation. **All latency/memory/throughput targets are unfalsifiable until B1 (reference hardware + representative corpus) is fixed** — see Open Questions.

| ID | Requirement | Target | Provenance |
|---|---|---|---|
| NFR-1 | Exact lookup latency | p95 ≤ 250 ms | §14 |
| NFR-2 | Lexical first-proof warm search latency | p95 ≤ 2 s; deferred hybrid requires separate approved hardware/corpus evidence | Approved change P07 |
| NFR-3 | Concurrency | ≥ 4 simultaneous MCP requests, no errors / unbounded queue | §14 |
| NFR-4 | Startup | ready to serve a prebuilt index ≤ 30 s including active-profile assets | Approved change P07 |
| NFR-5 | Serving memory | ≤ 8 GiB RSS on reference corpus | §14 |
| NFR-6 | Ingestion memory | ≤ 16 GiB RSS on reference corpus | §14 |
| NFR-7 | Full rebuild | ≤ 8 h on 8-core CPU workstation for reference corpus (throughput recorded) | §14 |
| NFR-8 | Index footprint | ≤ 4× source corpus bytes (exceptions need a recorded trade-off) | §14 |
| NFR-9 | Appliance footprint | serving image + required profile assets ≤ 1.5 GiB (excl. corpus/indexes); lexical requires no model; training image deferred | Approved change P07 |
| NFR-10 | Response bounds | default 10, cap 50 results; ≤ 1 MiB serialized with truncation/continuation metadata | §14 |
| NFR-11 | Offline behavior | zero external egress during deterministic compilation/serving and Docling conversion; explicit configured provider preparation may be online or local-only, with no silent fallback | Approved 2026-11-02 amendment |
| NFR-12 | Security posture | non-root, read-only root FS where practical, cap-drop, internal-host bind (no public exposure), no full-doc/source logging by default | §14 |
| NFR-13 | Reproducibility | deterministic replay from frozen source/analysis/approval artifacts; fresh model generations may differ | Approved 2026-11-02 amendment |
| NFR-14 | Compatibility enforcement | reject unknown/mismatched schema and capability-specific fingerprints; lexical explicitly has no model, deferred vector profiles validate all declared model/dims/tokenizer/preprocessing assets | Approved change P07 |

**Preparation accounting:** NFR-6/7 remain deterministic-compilation targets. Record preparation/model-generation time, peak memory, retries and available cost separately and end-to-end; no eight-hour remote-agent guarantee is inferred. Missing provider usage/cost metrics are unknown, not zero.

## Constraints and Guardrails

Preserve derivative-documentation/proprietary-corpus handling and licensing review (B3), source product/version/provenance and read-only inputs. Five named governance roles remain product owner, technical owner, corpus owner, security/legal reviewer and release operator (B4). No approval is inferred from a quality label or scaffold.

Story 2.8 owns human approval of SQLite, symbol/relationship/identity, lexical Lucene and MCP schemas before dependent work. Breaking contract changes require version/changelog updates or an explicit reviewed exemption. Model/KNN/tokenizer/licensing gates stay with deferred vectors. B1 NFR evidence and release activation approval remain mandatory.

## API Contracts / Public Surface

Exactly six read-only names: `search_knowledge`, `resolve_symbol`, `get_record`, `get_relationships`, `check_symbols`, `index_status`. Final schemas require separate Story 2.8 sign-off.

Keep defaults of 10 results, hard cap 50 and ≤1 MiB; finite ID/symbol batch, query, traversal work and trace limits must be frozen in Story 2.8. Too-large records return explicit bounded sections/continuation or a structured size error, never an unbounded response. Cursors bind build/version/query so stale cursors are rejected or explicitly restarted, never silently mixed with a new build.

Content results include stable ID, record type, knowledge kind, provenance/governance, citation, applicability, proof facts, `matchedBy`, scope/coverage, active build and SDK version. Empty results distinguish not-found, not-indexed, filtered/inapplicable and unavailable capability as applicable. Report total with an exact/lower-bound/unknown relation; never label a bounded ranked set exhaustive.

Do not drop verdicts because a citation is absent. Optional diagnostic provenance may accompany them, but the schema must make absent/not-applicable distinct from a missing required content citation. Public inputs cannot accept credentials, host paths, endpoints, model/device settings or activation controls.

## 8. Open Questions

- **B1 — Reference hardware/corpus.** Product + technical owners define these before NFR sign-off/release; targets are not measured or waived.
- **B2 — Retrieval gold set and provisional 90% top-5.** Product + corpus owners reconcile the diagnostic target under 10.1 before acceptance claims.
- **B3 — Corpus/license/distribution approval.** Security/legal review gates release; model licensing waits with deferred vectors.
- **B4 — Named governance owners.** Product owner assigns people; all human sign-offs remain open until recorded.
- **B5 — Java pin.** Retain Java 21 direction, but technical owner must explicitly resolve formal 21 vs organizational LTS approval; completed scaffolding does not close this gate.
- **B6 — Outcome decision protocol.** Product/technical/corpus owners approve 10.1 success rubric, improvement threshold, task partition/access controls, repeated-trial policy and budgets before trials or corpus tuning.
- **Completed foundations.** Current tracker records 2.5/2.8/3.1/3.2/9.1 done; preserve their historical intent. 9.2/9.3 remain backlog.
- **Contextual contracts.** Existing identity/schema/interfaces are ratified in docs/contracts/sign-offs.json. Story 3.7 must version/review its new context/evidence/classification/provider-output extensions; this planning approval is not technical ratification.
- **Deferred capabilities.** ONNX concurrency/model/KNN settings and broad tag vocabulary require later reactivation decisions, not first-proof work. The docling version pin is set in Story 9.1.

## 9. Assumptions Index

- The interface is agent-facing MCP; there is no human-screen UX contract.
- External evaluation tooling and compile/test are outside the serving runtime.
- Reference hardware/corpus and named owners remain pending B1/B4; no acceptance result is inferred here.
- The 90% top-5 diagnostic is provisional under B2; outcome improvement is predeclared under B6/10.1.
- Story 2.8 freezes and obtains approval for exact contracts; historical brief §10 is provenance, superseded where it conflicts with this six-tool amendment.
- Planning application does not complete Story 2.5 review, authorize immediate source changes, close technical approvals, or pass proof/release gates.


## Amendment provenance

The August 21 guide/training/tag proposals, August 24 shared-host decision and August 25 structure-aware-example amendment remain historical provenance. This approved October 2 change retains shared hosting and structure-aware examples, narrows guides and defers training/tags/vectors. Original dated proposals and completed-story records are unchanged; the approved proposal and companion retain the OLD → NEW rationale. FR-37 remains intentionally unassigned.

The owner approved the 2026-11-02 contextual-ingestion proposal and batch publication review in this chat (“alright lets go”). FR-51–55 and Epic 3.7–3.11 are forward planning; no implementation is claimed.
