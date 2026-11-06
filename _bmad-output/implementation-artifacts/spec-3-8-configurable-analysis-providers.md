---
title: 'Prepare analysis with the current coding agent'
type: 'feature'
created: '2026-11-04'
status: 'done'
route: 'dispatch'
story_key: '3-8-run-configurable-analysis-providers'
baseline_commit: '47932d28cbb5052d5afcd2e2910f02b191ad32d0'
review_loop_iteration: 0
context: ['{project-root}/AGENTS.md', '{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Prepared evidence exists, but a coding agent has no documented handoff for writing candidate analysis that the backend can validate and retain.

**Approach:** The user runs their current coding agent directly. Provide clear instructions and an offline `accept-analysis` command. The agent writes claims, associations and issues; trusted Java code adds identity metadata and saves the existing `analysis-package/1` artifact.

**Owner decision (2026-11-04):** The user approved this smaller workflow after choosing to use the coding agent itself. Automated Codex/Claude/Ollama/LiteLLM adapters, endpoint config and provider orchestration are deferred. This replaces 3.8's immediate delivery scope; retain the former adapter requirements as deferred work. Existing comparisons satisfy the initial pre-3.8 check, without completing formal evaluation.

## Boundaries & Constraints

**Always:** Use the frozen context bundle and an explicit source-ID selection. Agent instructions explain reading the manifest and selected hash-named sources, preserving application/document context, and citing inclusive lines/hash/exact descriptors. Grouping uncertainty stays visible. Tool restrictions are instructions to the user-controlled agent, not an enforced process sandbox.

`accept-analysis --context DIR --draft FILE --sources FILE --provider NAME --model NAME --recipe FILE --out DIR` runs entirely offline. Selection JSON is `{"sourceIds":[...]}`. Draft JSON has exactly `version:"analysis-draft/1"`, `claims`, `associations`, `issues`; nested fields reuse the ratified analysis contract. Strictly validate types, duplicate/unknown/missing fields, versions, nonempty claims and selection, unique valid selected IDs and all referenced evidence/association targets. Selected sources must exist in the admitted bundle. Return bounded typed failures, never partial artifacts.

The operator supplies truthful provider/model labels (explicit `unknown` when unavailable) and the instruction recipe file. The command hashes the recipe bytes, deterministically frames a configuration digest from operator labels and sorted source IDs, and uses `AnalysisPackage.create/validate`. The agent never computes hashes or grants approval. Save immutable digest-named output atomically; validate replay. Reject output inside the context, escaping links and conflicting existing output. A saved candidate is neither semantically verified nor approved/published knowledge.

**Never:** Invoke a provider/network, compile/run samples, modify retained evidence or live stores, activate builds, change ratified formats or add MCP inputs/tools. Semantic quality and import-based grouping remain 3.9; publication and pipeline orchestration remain 3.10/3.11. Unknown usage/cost stays unknown.

## I/O & Edge-Case Matrix

| Input/state | Expected behavior |
|---|---|
| Valid synthetic multi-source draft | Save candidate; reopen offline with actual evidence |
| Identical replay/relocated paths | Same logical package/digest; no overwrite |
| Corrupt/missing source or stale/foreign/out-of-selection reference | Typed rejection; no saved candidate |
| Invalid JSON, coercion, duplicate fields, unknown version, approvals or metadata in draft | Strict rejection |
| Empty claims/selection, invalid ranges/descriptors, oversized/deep input | Reject within bounds |
| Output inside context, escaping link, conflicting existing output | Reject; input remains unchanged |

</frozen-after-approval>

## Code Map

Java paths use `C=app/cli/src/main/java/com/luciadmcp/knowledge/cli`, `T=app/cli/src/test/java/com/luciadmcp/knowledge/cli`.

- `C/preparation/ContextSnapshotStore.java:84-183` — reuse strict `open/read/readAnalysis/writeAnalysis` and canonical paths. Guard command-specific scope/containment before writes. Do not widen existing runtime boundaries.
- `app/domain/src/main/java/com/luciadmcp/knowledge/domain/{AnalysisPackage,PreparationContext,ContentHashes}.java` — ratified claims/evidence and framed digests.
- `C/{CliMain,preparation/PrepareContextCommand}.java` — thin command pattern; keep reusable acceptance operation independent of argument parsing.
- `tools/contracts/test_contextual_preparation.py`, `docs/contracts/fixtures/contextual/` — synthetic evidence and independent hash expectations.
- `T/{IngestEgressTest,pipeline/PipelineEgressTest}.java` — offline boundary tests.

## Tasks & Acceptance

- [x] `C/preparation/{AnalysisAcceptanceService,AcceptAnalysisCommand}.java`, `C/CliMain.java` — bounded draft/selection/recipe parsing, metadata assembly, evidence/scope validation and immutable acceptance.
- [x] `T/preparation/AcceptAnalysisCommandTest.java` — every matrix row, service/CLI equivalence, independently calculated digest and armed egress guard; no proprietary input or paid calls.
- [x] `docs/contracts/{analysis-draft.schema.json,contextual-preparation.md}`, `docs/agent-analysis-instructions.md` — common draft schema, executable synthetic example and copyable instructions for any agent; explain no approval/semantic-proof authority and the new draft authoring format.
- [x] `docs/{server-guide,development-guide,roadmap}.md`, `_bmad-output/planning-artifacts/epics.md`, `_bmad-output/implementation-artifacts/{sprint-status.yaml,deferred-work.md,epic-3-context.md}` — reconcile owner rescope, preserve automated-adapter requirements and distinguish later stories.
- [x] `_bmad-output/implementation-artifacts/verification/STORY-3-8-VERIFICATION.md` — measured synthetic draft-to-candidate CLI demonstration, tests and limitations.

Given a selected frozen bundle, when an agent's valid draft is accepted, then it reopens offline with scope-checked evidence and deterministic metadata. Given malformed or ungrounded input, when acceptance runs, then it fails without modifying sources or publishing knowledge. Given ordinary verification, when tests run, then no model/network/download is needed.

## Implementation Notes

- Implemented the reusable offline acceptance service and thin CLI adapter with strict draft/selection admission, selected-source checks, recipe/configuration identity, immutable atomic persistence and validated replay. Ratified output formats and runtime/MCP boundaries are unchanged.
- Added synthetic fixtures, independent known answers, the draft authoring schema, 11 acceptance tests, copyable current-agent instructions and the approved planning/deferred-work reconciliation.
- Implementation/test commit: `0fe14af0aa0d45c27b2044628c426aa2615b7c26`. Documentation/planning commit: `81fbfbc77ae536a09be0c0cf5eddf7e512798c00`. Parent acceptance and matrix audit passed; independent review found no high-confidence defects.

## Spec Change Log

- 2026-11-04 — Owner chose current-agent analysis instead of automated providers and approved proceeding. Replaced the unapproved adapter draft with this scope; preserve frozen source/evidence contracts and publication boundaries.

## Review Triage Log

- 2026-11-04 — Independent focused review traced parsing, scope/evidence validation, metadata, containment, locking, atomic persistence and replay. No high-confidence findings; no review fixes or additional deferrals. Parent inspected the diff and confirmed all 11 matrix tests ran successfully without skips.

## Verification

From `app/`: `./gradlew :domain:test :cli:test checkDependencyDirection` using host loopback settings from existing story verification. Run contextual Python checks and contract verifier. Demonstrate documented commands against synthetic fixtures. Review independently, fix findings, commit cohesive verified changes on the current feature branch (no squash/push), and refresh with `graft build`.

Implementation verification: required offline Java checks passed (33 domain; 150 CLI, one preexisting skip), new acceptance suite 11/11 with no skips, contextual Python 5/5, contract checks 136/136, and measured synthetic CLI/replay passed. See [STORY-3-8-VERIFICATION.md](verification/STORY-3-8-VERIFICATION.md) for commands, matrix, identities and limitations. Parent acceptance audit and independent review passed. Automated adapters remain deferred by the owner-approved scope; no feature-owned finding remains open.
