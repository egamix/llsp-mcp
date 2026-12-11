# Epic 5 Context: Six-Tool MCP Surface

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Give coding agents cited Luciad SDK knowledge and honest symbol verdicts through exactly six read-only MCP tools (`search_knowledge`, `resolve_symbol`, `get_record`, `get_relationships`, `check_symbols`, `index_status`), served from a validated immutable build through shared retrieval services, so agents stop guessing APIs. The six tools, transport, envelope, validated serving and agent guidance are done (5.1-5.8). Two Work Items remain open, both from measured problems on the live server: 5.9 makes responses smaller in a new contract version, and 5.10 closes the gaps behind the 2026-12-11 MVP check mistakes. In that check, an agent could not list a type's constants, got no near names for a wrong member name, and never saw the Javadoc locking rules of the APIs it used.

## Stories

- Story 5.1: Knowledge search and symbol resolution (done)
- Story 5.2: Bounded typed relationship tool (done)
- Story 5.3: Bounded record fetch across supported content (done)
- Story 5.3b: Guide tools (deferred)
- Story 5.3c: Training tools (retired)
- Story 5.3d: Concept/technique search tool (folded into 3.6)
- Story 5.4: Symbol validation and index status (done)
- Story 5.5: Streamable HTTP transport (done)
- Story 5.6: Serve validated immutable build handles (done)
- Story 5.7: Shared six-tool result and error envelope (done)
- Story 5.8: Draft six-tool agent guidance (done)
- Story 5.9: Compact tool responses (read-tools/5) (backlog)
- Story 5.10: Type members, near names and usage rules (backlog, current)

## Requirements & Constraints

- Exactly six tools. No seventh tool, no alias tools. A technique-tag filter on `search_knowledge` replaces the parked concept tool; a server-side "check this source file" tool is deliberately not planned.
- Content tools (`search_knowledge`, `get_record`, `get_relationships`) require typed citations: stable record ID, record type, source identity, actual SDK/build, a truthful locator. Never fabricate anchors. Verdict/status tools (`resolve_symbol`, `check_symbols`, `index_status`) return verdicts even without content citations.
- Unknown or ambiguous names never become valid. A near-name suggestion keeps the verdict `UNKNOWN_IN_SCOPE`; names that resolve today keep the same verdicts.
- Bounds on every tool: default page 10, cap 50, serialized response at most 1 MiB, finite work/time/batch budgets applied before building large intermediate sets. When a list is cut, say so with a truncation flag or reason.
- Fixes must be general. Build new output only from data the index already holds (member records, owner links, Javadoc text); no rule may name a type, topic or query, and no reingestion. Search boosts, synonyms or ranking tweaks aimed at one failed task are ruled out.
- Usage rules come from the API's own Javadoc and its declaring type's class description. Linked explanations are too broad for this (median 5 per name, up to 109). Measured cost: about 50 sentences for a 550-line task, about half real rules; dropping parameter-value notes and marking implementer-only sentences removes most of the noise.
- Verify on real tasks: re-run the 2026-12-11 MVP task and two coding tasks on other SDK areas. Count unchecked names, guessed names and rule violations, not only compile success. A fix that only helps one task does not count.
- Agent input schemas take no credentials, host paths, endpoints or model settings. No external network access; the server never compiles or runs code.

## Technical Decisions

- Contract versions: new fields may be added inside the current `read-tools/4`; clients ignore unknown fields. Removing, renaming or changing a field's meaning needs a new version. 5.10 is additive and stays in `read-tools/4`. 5.9 is `read-tools/5`, and `read-tools/2` to `/4` must stay byte-for-byte unchanged. Every contract change updates the JSON schemas, `docs/contracts/CHANGELOG.md`, the `luciad-sdk` plugin skill and the schema tests.
- `check_symbols` already follows Java lookup (superclass chain first, then interfaces, nearest first, up to 64 supertypes), resolves inherited and JDK members, lists overloads in `candidateRecordIds` and the reason for wrong parameter types, and computes extra fields (`modifiers`, `toImplement`) from the remaining request budget. Near names and usage rules follow the same pattern.
- Shared query/proof services behind domain ports; CLI and MCP give equivalent results for the same build, query and scope. Embedded SQLite is the content store; Lucene is a projection. Search under `read-tools/4` is hybrid when the build has usable vectors, with exact symbol matches ranked first.
- Each request pins one immutable build. An optional target SDK is context only, never a filter, and a mismatch never produces automatic warnings or absence claims.
- Ordering: exact proof first, then score, then record ID ascending. Cursors bind build, query, filters and budgets; stale cursors are rejected or restarted, never mixed.
- Serving: Streamable HTTP at `/mcp`, optional stdio.

## UX & Interaction Patterns

Agents only, no human UI. Flow: search returns IDs and sections, then bounded fetch and relationships, then batch `check_symbols`, then external compile/test and repair. The skill gets one line each for the member list, near names and usage rules. The matching skill change (check names in the finished code, look up the rules of each SDK area touched) is Work Item 7.3, not part of this epic.

## Cross-Story Dependencies

- 5.10 has no gate and does not depend on 5.9. 5.9 later shortens the IDs and symbols that 5.10 returns, under `read-tools/5`.
- 5.10 usage rules also list approved practices linked to the API once 3.6 (reactivated, folded with technique tags) produces them, within the same cap of 8 per name.
- 7.3 (skill) is the other half of the MVP check fixes; both are verified by the same re-runs. Those re-runs also run plain file reading and a Grounded Docs arm over the same inputs.
