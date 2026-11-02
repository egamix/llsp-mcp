# Epic 5 Context: Six-Tool MCP Surface

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Expose authoritative, cited Luciad SDK knowledge and honest symbol verdicts to coding agents through exactly six read-only MCP tools, served from validated immutable builds through shared retrieval services, so agents get useful context without guessing APIs. A Javadoc vertical slice (the Javadoc parts of 5.1/5.3/5.5/5.6/5.8 plus 5.7) is already built and accepted as the delivery method; the remaining work finishes the six-tool surface (5.2, 5.4, and the rest of 5.1/5.3/5.6/5.7) so every supported record kind is served, before Java examples (3.1/3.2) and the serving image (8.1).

## Stories

- Story 5.1: Knowledge search and symbol resolution
- Story 5.2: Bounded typed relationship tool
- Story 5.3: Bounded record fetch across supported content
- Story 5.3b: Guide tools (deferred)
- Story 5.3c: Training tools (retired)
- Story 5.3d: Concept/technique search tool (deferred)
- Story 5.4: Symbol validation and index status
- Story 5.5: Streamable HTTP transport
- Story 5.6: Serve validated immutable build handles
- Story 5.7: Shared six-tool result and error envelope
- Story 5.8: Draft six-tool agent guidance

## Requirements & Constraints

- Expose only `search_knowledge`, `resolve_symbol`, `get_record`, `get_relationships`, `check_symbols`, `index_status`. No placeholder or alias tools: guide aliases and concept/technique search stay deferred; training tools are retired. Guides, examples, workflows and other symbol-less approved content are served through the common search/fetch/relationship tools.
- Search: scoped filters, deterministic filter-only browse, stable IDs and available sections for follow-up fetch. Resolve and batch check return exact / ambiguous-with-candidates / unknown for the bound SDK/build; never report unknown or ambiguous as valid, never silently pick an overload.
- Fetch: bounded ID batches and optional sections, per-ID not-found/oversize outcomes; a method-sized example hit can reach its full parent source via sections/continuation within the response cap. Only eligible records from the pinned active build. Stored content (code, notes, citations) stays servable after the original input files are removed; serving never reparses HTML.
- Relationships: typed/family/direction/depth and implementation/subclass filters within finite cycle-safe budgets; typed evidence and citations; distinguish SDK links from curated dependencies; never claim exhaustiveness beyond evidence or budget.
- Status: active SDK/build/schema/fingerprint versions, counts/coverage, skips/errors, ingestion time, retrieval mode, capabilities. No-model lexical operation reports healthy. Neither checking nor status compiles code.
- Citations: every primary content result carries stable record ID, record type, source identity, actual SDK/build scope and a truthful typed locator (HTML page/anchor, source range, document/section, or page/slide range for converted documents). Canonical symbol only when resolved; missing anchors stay absent, never fabricated. Verdict/status results are never dropped for lacking content citations.
- Converted PDF/PPTX content is stored as `Guide` records with a source kind (`guide`, `pdf`, `slide-deck`) that is shown in results and usable as a search filter.
- Shared envelope on all six: stable error codes, IDs/kinds, proof/ambiguity, matchedBy, governance/applicability, SDK/build, exact/lower-bound/unknown count relation, empty reason, truncation, continuation. Default page 10, hard cap 50, serialized response ≤1 MiB; finite input/query/batch/candidate/traversal/trace/time budgets apply to intermediate work, not just output. Oversized content uses sections/continuation or an explicit size error.
- Agent input schemas accept no credentials, host paths, endpoints, model/device settings or activation controls. Zero external egress; never compile or execute code.
- Each increment must run end to end against a real import; no standalone verification-only stories.
- Performance targets (not yet signed off; need reference hardware/corpus): exact lookup p95 ≤250 ms, warm lexical search p95 ≤2 s, ≥4 concurrent requests with bounded queues, startup ≤30 s, serving RSS ≤8 GiB.

## Technical Decisions

- Contracts identity/1, schema/3 and read-tools/2 are ratified; the dependent-story gate is open. Breaking schema/format changes need a version bump/changelog or a reviewed exemption.
- Shared query/proof/validation services behind domain ports; CLI diagnostics and MCP produce equivalent logical results for the same build/query/scope. Embedded SQLite is the authoritative content store; Lucene BM25 is a projection. CLI/bootstrap wires adapters.
- Transport: Streamable HTTP at `/mcp`, optional stdio, on a shared trusted internal host. Logs redact source bodies by default.
- Source/build selection: pick one configured usable source deterministically within budget, respecting explicit source/build filters, and pin that immutable build for the whole request. Optional target SDK is guidance context only, never an implicit filter; a target/source mismatch alone never yields UNKNOWN_SDK, INAPPLICABLE, automatic UNVERIFIED warnings or negative existence claims. Only concrete cited target-relevant change evidence supports a specific notice.
- Ordering: exact-proof tier first, then declared score, then stable record ID ascending; browse orders by stable ID; join/dedupe by stable record ID. Cursors bind build/source, query, target context, filters and budgets; stale cursors are rejected or explicitly restarted, never mixed.
- Serving lifecycle: one shared BuildValidator on startup/reload; validate a new handle before publishing; invalid replacement keeps the current valid build serving, invalid cold start fails clearly. CLI alone mutates the active pointer.

## UX & Interaction Patterns

Agent-facing only, no human UI. Progressive disclosure: search returns IDs/sections → bounded fetch and relationship context → batch symbol check. Guidance (5.8, completed by 7.1) uses only the six real tool names and the flow retrieve → resolve → fetch → generate → batch-check → external compile/test → repair, reporting unresolved/untested status honestly. The service proves source evidence and catalog membership, not compilation or runtime behavior.

## Cross-Story Dependencies

- 5.7 envelope applies before individual handlers are accepted. 5.1 consumes exact/lexical retrieval (4.1/4.2/4.6); 5.2 consumes bounded traversal (2.7); 5.3 consumes canonical record ports and the stored Javadoc content/fidelity work (2.9–2.11); synthetic eligible records may precede each corpus producer.
- 5.6 requires the shared validator and minimum 6.1/6.2/6.5; fixture handlers or a fixed-pointer bypass do not count as lifecycle proof.
- Full supported-content acceptance needs later producers: examples (3.1/3.2), guides/recipes/practices (3.3–3.6), converted PDF/PPTX guides (Epic 9).
- 5.8 feeds 7.1; citation enforcement continues in 7.2; controlled outcome evaluation is Epic 10 (10.1 precedes any further ranking/tuning work).
- App-managed retention of source documentation with clickable original-page citations is deferred. Before refining 5.5/5.6/5.7, read the retained-source entry in `deferred-work.md` and assess ingestion/build dependencies; it needs its own story and adds no current acceptance criteria.
