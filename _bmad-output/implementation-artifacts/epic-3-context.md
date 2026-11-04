# Epic 3 Context: Selected Examples, Recipes, Guides and Practices

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Give coding agents cited examples, guides, governed practices and recipes, plus explanations of concepts and implementations across related files and APIs. Normal guide/sample ingestion preserves source evidence and application/document context, performs configurable analysis, and stores reviewed explanations for retrieval. The approved contextual-ingestion amendment expands the content pipeline; the separate operator webpage remains deferred.

## Stories

- Story 3.1: Parse Java examples via AST
- Story 3.2: Link examples to catalog symbols
- Story 3.3: Apply governance-supplied quality and approval metadata
- Story 3.4: Compile workflow recipes and required knowledge links
- Story 3.5: Ingest selected guide sections for the proof
- Story 3.6: Compile approved engineering practices
- Story 3.7: Preserve application context and freeze contextual contracts
- Story 3.8: Prepare analysis with the current coding agent (current-agent handoff; automated adapters deferred)
- Story 3.9: Produce grounded concept and implementation knowledge
- Story 3.10: Store and retrieve contextual knowledge through the six tools
- Story 3.11: Complete the resumable contextual ingestion workflow

## Requirements & Constraints

- Preserve complete sample source once, with cited parent/class/member context and bounded access to the parent. Retain source separately from generated explanations. Never compile/run samples, invoke their builds, or use SDK JAR symbol solving.
- Derive application membership deterministically from retained structural evidence. Reachable nested packages retain context; folder containment alone does not assign them. Shared helpers do not merge application identities. The model explains established grouping, with exceptional owner overrides and explicit partial/ambiguous membership.
- Analyze written guides, converted PDF/PPTX material and Java samples. Preserve permitted surrounding context, prerequisites, ordered procedures, caveats, original links and typed source/page/slide/line evidence. Distinguish informal notes from slide content. Selected-guide coverage never implies full-corpus coverage.
- Only the version-scoped catalog establishes exact API identity. Preserve ambiguous, unresolved and unindexed third-party references; model assertions cannot select overloads or certify compatibility. Keep API usage, application membership and conceptual associations distinct.
- Every substantive claim needs supporting stable source IDs, hashes and truthful locators, including multiple references where required. Report missing context, unsupported claims, skipped material and partial coverage. Distinguish extracted, analyzed, validated, approved and failed units.
- Generated interpretations remain candidates outside active stores until the corpus owner approves a frozen batch bound to evidence/output digests. Changed sources/output invalidate approval. Preserve derived classification; official source provenance does not confer fact or practice status.
- Practices/recipes need explicit governance and SDK applicability. Missing metadata grants no quality label. Required recipe dependencies must resolve compatibly before activation. Models cannot approve output, confer best-practice status or activate builds.
- Normal guide/sample ingestion includes analysis, review and compilation. Failures, stale/missing analysis and review waits cannot report full completion. Extraction-only diagnostics are explicit; Javadoc-only ingestion and lexical serving remain model-free.

## Technical Decisions

- Reuse domain-owned contracts, canonical SQLite storage, Lucene projections, shared validation and six read-only MCP tools. Expose reviewed explanations and bounded evidence through search/fetch/relationships; add no concept tool, runtime database or graph platform.
- Owner rescope 2026-11-04: the user runs their current coding agent directly with a frozen context bundle and explicit source-ID selection. Story 3.8 provides `analysis-draft/1` instructions and entirely offline `accept-analysis`; Java owns hashes/metadata and retains the ratified `analysis-package/1`. Operator labels are truthful assertions (`unknown` when unavailable), not invocation attestation. Tool restrictions are agent instructions, not an enforced sandbox. Structural acceptance grants no semantic verification, approval or publication.
- Automated paid coding-agent and local/self-hosted endpoint adapters, including Codex/Claude/Ollama/LiteLLM orchestration, endpoint/credential configuration and invocation/budget/failure handling, remain deferred with their former requirements preserved in deferred-work.md. Future adapters must demonstrate actual invocation/authentication support and emit the common frozen contract without implicit provider/cloud fallback.
- Provider access is preparation-only. Compilation/validation, serving and Docling retain offline boundaries. Separate operator preparation config owns provider/model/endpoint/credential references; MCP accepts none. Credentials stay outside prompts, manifests and logs. Analysis reads authorized evidence and writes preparation artifacts only, without corpus/database mutation or activation.
- Freeze source, analysis, recipe, provider and approval metadata before sealing final build identity; avoid circular identities. Identical frozen artifacts replay deterministically without providers. Fresh generation need not be identical; relevant source/recipe/model changes invalidate cache and approval.
- New contextual classifications, multi-source evidence, manifests/reports, identities and relationships need versioned contracts and fresh technical review. Existing ratification does not approve extensions. Keep contextual relationships separate from SDK relationships and governed tags.
- Bound inventories, context windows, queues, output, retries, concurrency and execution time. Enforce measurable token/cost controls where supported; unavailable metrics are unknown, never zero or guaranteed spend caps. Separate preparation costs from compilation/query costs.
- Published knowledge is immutable and source/build scoped. Shared validation rejects unsupported formats, invalid identity/evidence/approval and stale required artifacts on activation/load. Serving needs saved records alone. Preserve bounded reads/traversals, honest truncation and exact-proof safeguards.

## Cross-Story Dependencies

- Preserve completed sample extraction/linking and Docling conversion. Guides and converted-guide integration supply contextual input; offline converter packaging remains separate.
- Context/contracts precede current-agent draft acceptance, then grounded analysis (3.9), stored retrieval/publication (3.10), and the complete resumable workflow (3.11). Import-reachability grouping is verified as a separate prerequisite; semantic quality remains 3.9. Approval metadata uses contextual contracts; practices/recipes consume explicitly reviewed drafts. Full workflow acceptance needs representative multi-file sample and guide/converted-document paths using the handoff; automated adapter options are separately deferred.
- The pre-3.9 grouping fix is implemented and verified (2026-11-04). Launch roots seed transitive non-static sample imports, exact-package wildcards and implicit same-package references. Multiple reaching applications imply shared evidence; no special common-folder rule. Real 2024.1.10 after literal reflection support: 485 unique members, 544 shared and 112 unassigned Java files of 1,141, plus 46 missing main sources and one computed reflective name. AST-inspected literal Class.forName references participate in the bounded graph; profile/recipe is luciad-import-reachability/2. Preserve remaining static/fully-qualified/resource/computed-reflection gaps. Profile/recipe changes require repreparation, not a new context format. Semantic analysis and Story 3.9 as a whole are not completed by this fix.
- The planning pre-start check requires an owner choice between an initial real-task round and proceeding to 3.8. On 2026-11-04 the owner counted the existing agent comparisons as the initial check and instructed proceeding to 3.8. This does not mark formal evaluation complete.
- Reuse retrieval, tool-envelope and minimum lifecycle foundations. Content precedes remaining hardening; invalid builds cannot bypass lifecycle checks.
- Freeze evaluation controls before tuning or outcome claims. Synthetic implementation can proceed independently. Protect held-out answers and compare extraction-only/enriched builds with grounding, coverage, failure and preparation-cost reporting.
- The operator webpage, vectors, broad tags, multi-SDK infrastructure and extra tool aliases remain separately deferred.
