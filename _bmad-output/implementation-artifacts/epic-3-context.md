# Epic 3 Context: Selected Examples, Recipes, Guides and Practices

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Give coding agents cited examples, guide content, governed practices and recipes, plus explanations of concepts and implementations across related files and APIs. Normal guide/sample ingestion must preserve original evidence and application/document context, perform configurable contextual analysis, and store reviewed explanations for retrieval. The owner-approved 2026-11-02 amendment expands the content pipeline; it does not implement that work or include the separate deferred operator webpage.

## Stories

- Story 3.1: Parse Java examples via AST
- Story 3.2: Link examples to catalog symbols
- Story 3.3: Apply governance-supplied quality and approval metadata
- Story 3.4: Compile workflow recipes and required knowledge links
- Story 3.5: Ingest selected guide sections for the proof
- Story 3.6: Compile approved engineering practices
- Story 3.7: Preserve application context and freeze contextual contracts
- Story 3.8: Run configurable analysis providers
- Story 3.9: Produce grounded concept and implementation knowledge
- Story 3.10: Store and retrieve contextual knowledge through the six tools
- Story 3.11: Complete the resumable contextual ingestion workflow

## Requirements & Constraints

- Preserve complete sample source once, with cited parent/class/member context and bounded access to the complete parent. Keep source content separately from generated explanations. Never compile or execute ingested samples, invoke their builds, or use SDK JAR symbol solving.
- Existing sample roots and nested directory/package layout normally establish application grouping deterministically. Nested packages remain within their application; shared helpers do not merge applications. The model explains established grouping instead of inventing it. Allow overrides only for unclear layouts and retain ambiguous or incomplete membership explicitly.
- Analyze written guides and Docling-converted PDF/PPTX content as well as Java sample applications. Retain permitted surrounding document context, prerequisites, ordered procedures, caveats, original links and source/page/slide/line evidence. Informal notes retain their distinction from slide content. Selected-guide coverage must not imply full-corpus ingestion.
- Only deterministic resolution against the version-scoped catalog establishes exact API identity. Keep ambiguous, unresolved and unindexed third-party references explicit; a model cannot select an overload or certify compatibility by assertion. API usage, application membership and conceptual explanations are different evidence relationships.
- Each substantive generated claim needs multiple supporting source references where appropriate, with stable IDs, source hashes and truthful typed locators. Missing context, unsupported claims, skipped material and partial coverage remain visible. Source coverage and analyzed/validated/approved/failed coverage are reported separately.
- Generated explanations begin as candidates outside active stores. The corpus owner approves a frozen batch with owner, evidence and output digest before publication. Changed source or output invalidates approval. Retain an explicit derived classification; official source provenance does not turn a generated interpretation into an authoritative fact or approved practice.
- Practices and recipes require explicit governance and SDK applicability. Missing sidecars confer no quality label or approval. Required recipe dependencies must resolve to compatible eligible knowledge; invalid dependencies block activation. The model cannot approve its output, assign best-practice status or activate a build.
- Normal guide/sample ingestion includes analysis, review and compilation. Provider errors, missing analysis, stale output and review waits cannot report full completion. Extraction-only diagnostics are explicit; Javadoc-only ingestion and lexical serving stay model-free.

## Technical Decisions

- Extend the existing domain-owned contracts, canonical SQLite store, Lucene projections, shared validation and six read-only MCP tools. Search, fetch and relationship traversal must expose reviewed explanations and their bounded source evidence without adding a concept tool, runtime database or graph platform.
- Paid coding-agent execution and local/self-hosted LLM endpoints, including LiteLLM/Ollama configurations, share a versioned frozen output contract. Their execution adapters may differ. Verify concrete authentication/invocation support; a provider name or paid account is not proof of unattended API access. No implicit provider or cloud fallback.
- Provider access belongs only to preparation. Deterministic Java compilation/validation, serving and Docling conversion retain offline boundaries. Provider/model/endpoint/credential references are operator configuration, never MCP inputs. Analysis reads authorized evidence and writes preparation artifacts only; it cannot modify the corpus or live database.
- Freeze source, analysis-output, recipe, provider and approval metadata before final build identity is sealed. Avoid circular package/build identities. Identical frozen artifacts replay deterministically without a provider; fresh model generation need not be byte-identical. Relevant source/recipe/model changes invalidate cached work and approval.
- New application/concept/explanation classifications, multi-source evidence, analysis manifests/reports, stable identities and contextual relationships require versioned contracts and fresh technical review. Existing contract ratification remains valid but does not approve the extensions. Keep contextual links separate from the established SDK relationship family and governed technique tags.
- Bound inventories, context windows, work queues, output, retries, concurrency and execution time. Enforce measurable token/cost controls where supported; unavailable metrics are unknown, not zero or guaranteed spend caps. Record preparation resources and cost separately from compilation and query costs.
- Published knowledge remains immutable and source/build scoped. Shared validation rejects unsupported schemas, invalid identity/evidence/approval and stale required artifacts before activation and on supported load paths. Serving uses saved records without model availability or credentials. Preserve bounded sections/traversal, honest truncation and existing exact-proof safeguards.

## Cross-Story Dependencies

- Preserve completed 3.1/3.2 and completed Docling conversion 9.1. Guide ingestion 3.5 and converted-guide integration 9.2 supply contextual inputs; 9.3 remains separate Docling packaging.
- Begin 3.7 context/contracts alongside guide-source work. New approval metadata in 3.3 uses those contracts; 3.4/3.6 consume explicitly reviewed recipe/practice drafts rather than auto-promoted analysis.
- Before 3.9: replace 3.7's folder-based sample grouping with import-based grouping (files reached by 2+ applications are shared); the folder rule leaves `lightspeed/common`, `gxy/common` etc. unassigned. See epics.md "Before starting Story 3.8".
- Provider adapters 3.8 precede analysis 3.9, then stored retrieval 3.10 and complete workflow 3.11. Sample-only analysis can start before guide integration; full acceptance needs a representative multi-file sample and guide/converted-document path plus required provider options.
- Before any work on 3.8: ask the owner whether to run a small 10.1 real-task round first; do not start 3.8 until answered. See epics.md "Before starting Story 3.8".
- Reuse existing retrieval, tool-envelope and minimum lifecycle foundations. Content remains prioritized before remaining hardening, but invalid builds cannot bypass lifecycle checks.
- Define evaluation controls before tuning against evaluation material or claiming outcome improvement. Synthetic implementation can proceed independently; keep held-out answers inaccessible to the analyzer. Compare extraction-only and enriched builds with frozen recipes and report grounding, failures, coverage and cost.
- Feature 11 is a separate deferred local webpage, not a dependency of this pipeline work. Vectors, broad tag vocabulary, multi-SDK infrastructure and extra tool aliases remain deferred.
