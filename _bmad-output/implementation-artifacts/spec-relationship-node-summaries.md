---
title: 'get_relationships: summary for each reached node'
type: 'feature'
created: '2026-10-29'
status: 'done'
baseline_commit: '2a8f1b5700db4cb2d450bcf9ef50defbb0555075'
route: 'dispatch'
review_loop_iteration: 0
context: ['{project-root}/docs/contracts/README.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `get_relationships` returns `data.nodes` as bare canonical keys or example record IDs. To learn what a reached node is (its signature, where it is documented, which record to fetch), the agent must call `resolve_symbol` and then `get_record` for every node, which makes graph walks slow and costly.

**Approach:** Each reached node also comes back with a short summary: key, record ID, record type, kind, Javadoc signature (or example display name), first sentence of the description (or example summary), and the citation locator, so the agent can decide what to fetch without extra calls. Own branch off master, with tests, verified live against the 2024.0 build.

**Decisions (owner, 2026-10-29):**
- Contract: additive. New `data.nodeSummaries` array next to an unchanged `data.nodes`; `read-tools/2` stays. Recorded in CHANGELOG and sign-offs.json as an additive exemption pending owner review, like EXAMPLE recordType.
- Depth: signature plus the first sentence of the description (example: its `summary` block), length-capped.

## Boundaries & Constraints

**Always:** Summaries come only from stored records and stored documentation of the pinned build. A node with no stored record still appears in `nodes` and gets a summary with null record fields, never a guessed one. Existing traversal limits, paging, cursors and edge output are unchanged. The response still passes runtime schema validation (`Wire.validate`).

**Never:** No new storage, ingest change or rebuild. No change to edges, request schema, identity or cursor binding. No full documentation bodies in summaries.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| API node | seed `p.U`, `EXTENDS_CLASS` | summary for `p.T`: recordId, `API`, `TYPE`, signature from the `signature` block, locator `p/T.html` | N/A |
| Member node | seed reaches `p.T#run()` | kind `METHOD`, signature text, locator anchor | N/A |
| Example node | seed `p.T`, `IN`, `USES_TYPE` | summary for the example record ID: `EXAMPLE`, kind null, name from type/member, locator with `lines` | N/A |
| Missing doc | node record has no sections | signature null, other fields present | no error |
| Empty result | seed with no edges | `nodes` and summaries both empty | N/A |

</frozen-after-approval>

## Code Map

- `app/mcp/src/main/java/com/luciadmcp/knowledge/mcp/ReadTools.java` -- `relationships` (L169-219) builds `nodes` from `TraversalResult.Item.nodeKey()`; add summaries there. Reuse `symbols.canonical(key)` (StoredCatalogRecord: recordId, kind, relativePath, anchor), `content.knowledgeRecord(id)` (recordType, locator incl. `lines`), `content.sectionPage(id,0,1)` (first section; API block 0 is `signature`, examples have optional `summary`), `locator(SourceLocator)` and `budget.charge()`.
- `docs/contracts/get_relationships.response.schema.json` -- `data` has `additionalProperties:false`; add the summary item definition. Copied into the jar by `app/mcp/build.gradle.kts` processResources; validated at runtime.
- `docs/contracts/get_relationships.example.json`, `tools/contracts/verify_contracts.py` -- example must validate; add a positive and an adverse summary specimen.
- `docs/contracts/CHANGELOG.md`, `docs/contracts/sign-offs.json` -- record the contract change.
- `app/cli/src/test/java/com/luciadmcp/knowledge/cli/pipeline/MvpConnectionTest.java` (L70-98) -- end-to-end relationship calls over MCP; extend with summary assertions.
- `plugins/luciad/skills/luciad-sdk/references/tools.md` (L76-96), `app/mcp/src/main/java/com/luciadmcp/knowledge/mcp/AgentGuidance.java` (L20) -- document the summaries.
- Do not change: `RelationshipStore`/traversal code, `TraversalResult`, SQLite schema.

## Tasks & Acceptance

**Execution:**
- [x] `docs/contracts/get_relationships.response.schema.json` -- add summary items to `data` -- runtime validation would reject them otherwise
- [x] `app/mcp/src/main/java/com/luciadmcp/knowledge/mcp/ReadTools.java` -- build one summary per returned node, charging budget per lookup -- the feature
- [x] `app/cli/src/test/java/com/luciadmcp/knowledge/cli/pipeline/MvpConnectionTest.java` -- assert API, member and example summaries and the empty case -- covers the matrix end to end
- [x] `docs/contracts/get_relationships.example.json`, `tools/contracts/verify_contracts.py` -- example and specimens -- contract check
- [x] `docs/contracts/CHANGELOG.md`, `docs/contracts/sign-offs.json`, `tools.md`, `AgentGuidance.java` -- record and document -- policy and agent use

**Acceptance Criteria:**
- Given any successful `get_relationships` response, when it has N nodes, then it has N summaries in the same order, each keyed by the node key.
- Given the live 2024.0 build, when seeding `TLspIconStyle.Builder#worldSize(double)`, then the `TLspIconStyle.Builder` node's summary carries its record ID and the `TLspIconStyle.Builder.html` locator, and `get_record` on that ID returns FOUND.

## Implementation Notes

- Each node's summary takes three store lookups (catalog row, knowledge record, first section), and each lookup charges one unit of request work. Signature is capped at 512 characters and summary at 300.
- For examples, `signature` is the section title without the "Example " prefix, and `summary` is the first sentence of the `summary` block.
- Records that `get_record` would refuse on governance get no signature or summary.
- `nodeSummaries` is required in the schema, so a client validating strictly against the old schema rejects it. This is the pending additive exemption.
- The first sentence ends at the first period followed by whitespace, the same rule Javadoc uses. Abbreviations such as "e.g." can cut it short.
- Files changed:
  - `ReadTools.java`, `AgentGuidance.java`
  - the get_relationships response schema and example, a new `get_relationships.summaries.example.json`, and `verify_contracts.py`
  - `CHANGELOG.md`, `sign-offs.json`, `tools.md`
  - `MvpConnectionTest.java`, which gains the new test `nodeWithoutStoredSectionsKeepsRecordFields`
  - the verification doc

## Spec Change Log

## Review Triage Log

One review pass (verification-gap layer), 1 finding.

- medium, patch (fixed in `126b013`, test with `limits.work` 1): once the traversal has finished, summary lookups can still hit the request work limit or deadline. When they do, the whole `get_relationships` call becomes a `WORK_LIMIT` or `DEADLINE` error, and the nodes, edges and continuation are lost; before this change those calls succeeded. Confirmed: `Budget.charge()` throws `Limit`, and `call()` turns that into `admittedError`. Covers both the work-limit and the deadline cases, which share one root cause. Fix: degrade the same way `fetch()` does. Summaries the budget can't pay for get null fields, the response is marked `truncated`, and a test sets a small `limits.work`.

## Verification

**Commands:**
- `python tools/contracts/verify_contracts.py` -- expected: passes
- `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk ./app/gradlew -p app check` (bash; without the variable Gradle fails "Unable to establish loopback connection") -- expected: BUILD SUCCESSFUL

**Manual checks (if no CLI):**
- Restart the server on the 2024.0 index and call `get_relationships` for the AC seed plus a `USES_TYPE` IN query; record results in `verification/RELATIONSHIP-NODE-SUMMARIES-VERIFICATION.md`.
