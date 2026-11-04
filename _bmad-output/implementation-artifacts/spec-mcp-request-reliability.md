---
title: 'Make normal MCP coding requests reliable without retries'
type: 'bugfix'
created: '2026-11-04'
status: 'done'
baseline_commit: '52d723d492665982cfd9046532fb6eb7d02348f3'
route: 'dispatch'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** The coding comparison hit admission rejections, a broad-search deadline and an incomplete 21-symbol batch. Simple-name queries repeatedly scan the SDK partition without a matching index.

**Approach:** Build a bounded lookup from validated records, absorb small bursts with bounded waiting, improve default time budgets and streamline agent guidance.

## Boundaries & Constraints

**Always:** Preserve source/build pinning, exact/ambiguous/unknown proof, candidate/work/payload limits, explicit caller budgets and cancellation. Keep four executing requests plus at most two FIFO waiters, shared by HTTP/stdio. Wait at most two seconds for admission; execution timing begins afterward. Queue full/expired returns WORK_LIMIT; interrupted/closed admission returns CANCELLED without dispatch. Release all reservations on every exit and wake waiters before shutdown.

Default omitted executionMillis to 5000 for search_knowledge/check_symbols; retain 1000 for other tools and the 5000 maximum. Explicit shorter budgets still apply. No new tool/request field.

The alias lookup uses only the admitted immutable catalog, with deterministic record-ID order and existing result limits. It must not retain query-dependent unbounded state or keep serving after source close. Preserve invalid-build rejection and read-only catalog bytes. No schema, hash, stored-index or contract-version change; no reingestion required. Deploy only after verification, using the existing published index.

**Never:** Disable overload protection/security, silently extend explicit limits, invent complete proofs, migrate/rewrite catalogs, or repeat PDF conversion/full ingestion.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|---|---|---|---|
| Burst | Four active calls plus two quick arrivals | Both wait and complete after slots free; at most four execute | Seventh rejects WORK_LIMIT while queue full |
| Wait expiry | Active work remains occupied | Expired waiter never dispatches | WORK_LIMIT within admission bound |
| Interrupt/close | Caller queued or endpoint shutting down | Prompt unblock, no dispatch or leaked capacity | CANCELLED; preserve interrupt flag |
| Lookup | Same name shared by overloads/types | Same sorted bounded candidates/proofs as before, without partition scans | Closed/invalid source still rejects |
| Batch | Comparison's 21 symbols; representative 50 known types | Complete per-input verification with omitted budgets | Explicit tiny work/time still gives honest incomplete outcomes |
| Search | Original broad coding query, cold and warm server | Useful cited results without default DEADLINE | Explicit tight budgets retain bounded/typed outcomes |

</frozen-after-approval>

## Code Map

Java paths below expand from `app/<module>/src/main/java/com/luciadmcp/knowledge/`; tests use corresponding module/package roots.

- `mcp/mcp/McpEndpoint.java:18,27-33,54`: immediate semaphore rejection; HTTP/stdio share specs. Preserve Host/Origin/body limits and bounded Jetty pool. SDK requestTimeout is not an inbound admission deadline.
- `catalog-sqlite/catalog/sqlite/SqliteSymbolSource.java:16-43,63-80`: constructor already loads validated records; bySimpleName currently queries sdk_version/simple_name without a matching index. Derive lookup here; retain original snapshot/close semantics.
- `retrieval/retrieval/ExactSymbolResolver.java:15-67`: preserve candidate order, work and ambiguity.
- `mcp/mcp/ReadTools.java:34-84,345-382`: omitted-budget defaults and ordered batch handling. Preserve incomplete verdicts under actual resource exhaustion.
- `app/build/comparison-2026-11-04/mcp/result.json`: original batch and pilot outcomes.

## Tasks & Acceptance

**Execution:**
- [x] `catalog-sqlite/.../SqliteSymbolSource.java`, corresponding `SqliteSymbolSourceTest.java` — derive immutable name lookup from admitted records; test candidate parity, limits, pinned WAL snapshot, closed source and unchanged database bytes.
- [x] `mcp/.../McpEndpoint.java`, new package-private `ToolAdmission.java`, corresponding `McpEndpointAdmissionTest.java` and `ToolAdmissionTest.java` — bounded FIFO waiting; latch-driven burst/full/expiry/interrupt/close/dispatcher-failure tests; retain security/framing tests.
- [x] `mcp/.../ReadTools.java`, `cli/src/test/java/com/luciadmcp/knowledge/cli/pipeline/ReadToolsBoundaryTest.java` — tool-specific defaults; verify explicit lower budgets, batch completion and honest exhaustion.
- [x] `docs/contracts/{README,CHANGELOG}.md`, `docs/server-guide.md`, `plugins/luciad/skills/luciad-sdk/{SKILL.md,references/tools.md}` — document defaults/waiting; batch fetch/check calls, resolve only when signature discovery/disambiguation is needed; sync installed luciad guidance.
- [x] Colocated `verification/MCP-REQUEST-RELIABILITY.md` — replay original broad query and 21-symbol batch plus six-call bursts on existing real index; record before/after latency, errors, source/build IDs, memory/startup impact and explicit-budget results. Refresh graph; preserve cohesive commits.

**Acceptance Criteria:**
- Given the existing published SDK build, when the fixed server starts and comparison requests run, then six-call bursts, broad search and 21/representative-50 symbol checks complete without retries at defaults; citations/proofs remain valid.
- Given saturation, interruption, shutdown or explicit exhausted budgets, when requests execute, then bounded typed errors/incomplete evidence remain truthful and capacity recovers.
- Given existing catalog/index files, when serving and lookup tests run, then their bytes and version fingerprints remain unchanged and no rebuild is required.

## Implementation Notes

Approved on 2026-11-04. Parent handles the final live-server restart after independent review. Candidate replay must execute the changed classes on an isolated port/process or direct candidate harness, not the still-running baseline MCP connector. Preserve the currently running server and installed distribution until parent deployment.

Operational facts: published index is app/build/story-9-2-index (SDK 2024.0); its build is b-33844215c3cd503c1554b33c82c051d3e330b6d0f9ceaa451da3d7c23f15a1de. Set GRADLE_USER_HOME=C:/Users/UserAdmin/.gradle and JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk; Gradle needs escalation for cache writes. JAVA_HOME is C:/Program Files/Microsoft/jdk-21.0.5.11-hotspot. Skill validation can use D:/tmp/docling-venv/Scripts/python.exe -X utf8 (system Python lacks PyYAML). Installed skill is C:/Users/UserAdmin/.agents/skills/luciad; preserve its name and connection metadata when syncing. Do not use parallel implementation agents; commit cohesive verified changes on this branch.

## Spec Change Log

## Review Triage Log

Independent verification-gap review completed with no high-confidence findings. Parent
audited the diff, confirmed all 212 selected tests passed (one existing skip), checked replay
evidence and deployed the verified distribution against the unchanged published build.
No runtime issue was deferred. Existing admission/budget commits must be cherry-picked
together because a test in the former uses a helper introduced in the latter.

## Verification

- Gradle: `:catalog-sqlite:test :retrieval:test :mcp:test :cli:test checkDependencyDirection` with the established Gradle cache and Windows JDK temporary-socket option.
- `python tools/contracts/verify_contracts.py`; skill frontmatter/link validation after guidance edits.
