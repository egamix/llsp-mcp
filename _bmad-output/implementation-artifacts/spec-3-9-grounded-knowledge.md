---
title: 'Produce grounded concept and implementation knowledge'
type: 'feature'
created: '2026-11-06'
status: 'in-progress'
baseline_commit: 'e8be8db23690ed6b5605da2f6d912ff3c727e900'
route: 'dispatch'
story_key: '3-9-produce-grounded-concept-and-implementation-knowledge'
review_loop_iteration: 0
context: ['{project-root}/AGENTS.md', '{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md', '{project-root}/docs/contracts/contextual-preparation.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** 3.8 accepts agent-written analysis that is structurally valid, but nothing checks what it says: API names are never resolved, usage claims without APIs pass silently, guides cannot enter a context bundle from the CLI, and there is no per-unit coverage or resume. No real SDK analysis exists yet.

**Approach:** Add guides (converted Markdown decks and allowlisted HTML articles) to `prepare-context`; add an offline `check-analysis` command that grades a saved candidate against its bundle and a published catalog, writing a digest-bound grounding report; add a unit ledger so `analysis-status` lists covered, missing and stale applications/guides; extend the agent instructions for application explanations, component roles, interaction order and guide procedures; prove grounding with a synthetic rubric including negative cases; then analyze a real slice of the 2024.0.07 SDK.

## Boundaries & Constraints

**Always:** Ratified `context/1`, `analysis-package/1` and `analysis-draft/1` formats, digests and fixture known answers stay unchanged; grading results live in a separate report keyed by package digest. API mentions resolve only through the deterministic catalog path (`ExactSymbolResolver` over `SqliteSymbolSource`, with `GuideLinker`-equivalent type-name fallback): EXACT, AMBIGUOUS, UNRESOLVED and INCOMPLETE stay distinct. A mention whose token does not occur in its cited lines is UNSUPPORTED. A claim classified as API usage with no mentions is INCOMPLETE. A claim with any invented location or unsupported mention is WITHHELD in the report. Grouping comes from the bundle; analysis may report uncertainty only. Everything runs offline; no model call from Java.

**Decision (owner, 2026-11-06):** The real-SDK run in this Work Item is a slice of about 8 Lightspeed applications plus one converted deck; the full-SDK run belongs to 3.11. Full spec kept despite ~1,900 tokens.

**Never:** Change the six MCP tools, serve analysis, add approval (3.3/3.10), add automated provider adapters, compile/run samples, or analyze the held-out evaluation samples (`samples/lightspeed/clustering`, `samples/gxy/clustering`, `samples/lightspeed/style/expressions`) in this Work Item.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|---|---|---|---|
| Grounded draft | Mentions occur in cited lines and resolve | Claims GROUNDED; mentions EXACT | N/A |
| Ambiguous/unknown API | `bodyEditable` without owner, `FooBar` | AMBIGUOUS / UNRESOLVED kept explicit; claim not withheld | N/A |
| Mention not in evidence | Token absent from cited lines | Mention UNSUPPORTED; claim WITHHELD | Reported, exit 0 |
| Usage claim, no mentions | `apiMentions: []` on usage claim | Claim INCOMPLETE | Reported |
| Stale unit | Source hash/recipe/model changed after analysis | `analysis-status` lists unit STALE | Reanalysis only of that unit |
| Wrong catalog | Catalog SDK version differs from bundle | Typed rejection, no report | Exit nonzero |

</frozen-after-approval>

## Code Map

Project root for this Work Item is the git worktree `D:/workspace/luciad-mcp-3-9` (branch `story/3-9-grounded-knowledge`); all paths below are relative to it. Never edit `D:/workspace/luciad-mcp` (another agent uses it). Real inputs: SDK `D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07`, converted decks `D:/tmp/guides-converted-9-2`, published catalog build `D:/tmp/luciad-full/luciad-index` (2024.0, active build). Commit cohesive verified changes on the branch; no push.

- `app/cli/src/main/java/com/luciadmcp/knowledge/cli/preparation/PrepareContextCommand.java:10-30` -- add `--guides <dir>`; samples path unchanged.
- `app/cli/.../preparation/GuideContextPreparationService.java:12-25` -- reads allowlisted `.md` only; extend to HTML via `ingest-guides` `HtmlGuideExtractor`; one GUIDE unit per file, membership UNASSIGNED, sections from `GuideContextExtractor.sections()`.
- `app/cli/.../preparation/AnalysisAcceptanceService.java:82` -- after `analysis.validate(store)`; reuse its bundle/package loading for `check-analysis`, do not change acceptance output.
- `app/domain/.../AnalysisPackage.java:22-35,57-87` -- `Claim.classification`, `ApiMention(token,evidence)`; read only.
- `app/retrieval/.../ExactSymbolResolver.java:15-111` -- primary resolver; owner-less member -> UNKNOWN_IN_SCOPE, member without parens -> INCOMPLETE_EVIDENCE; map to report statuses.
- `app/catalog-sqlite/.../SqliteSymbolSource.java:28-35` and `cli/BundleRepository.java:108` -- open a published build read-only.
- `app/ingest-guides/.../GuideLinker.java:56-93` -- type simple-name/FQN fallback logic (private; replicate minimal mapping, do not widen ingest-guides API).
- `app/cli/.../CliMain.java` -- register `check-analysis`, `analysis-status`.
- `docs/agent-analysis-instructions.md`, `docs/contracts/contextual-preparation.md` -- instructions and report/ledger format.
- `docs/contracts/fixtures/contextual/` -- synthetic fixtures; keep existing known answers.
- `build.gradle.kts:13-26` -- `cli` may depend on retrieval/catalog-sqlite; keep `checkDependencyDirection` green.

## Tasks & Acceptance

**Execution:**
- [ ] `cli/preparation/{PrepareContextCommand,GuideContextPreparationService}.java` -- guide inputs (MD + HTML) into the bundle -- AC2 needs guides in context.
- [ ] `cli/preparation/{GroundingCheckService,CheckAnalysisCommand}.java` -- resolve mentions, evidence-token check, INCOMPLETE/WITHHELD verdicts, per-claim and summary counts, report saved atomically next to the package -- AC4.
- [ ] `cli/preparation/{AnalysisLedger,AnalysisStatusCommand}.java` -- units = applications + guides; COVERED/MISSING/STALE from package scope, source hashes, recipe and provider/model -- AC6.
- [ ] `T/preparation/{CheckAnalysisCommandTest,AnalysisStatusCommandTest,GuidePreparationTest}.java` + `docs/contracts/fixtures/contextual/rubric/` -- every matrix row; synthetic rubric (2 apps, 1 guide, expected concepts/evidence; negatives: invented location, foreign mention, misattributed app, usage-without-mention) scored on grounding, not JSON validity -- AC5.
- [ ] `docs/agent-analysis-instructions.md` -- application explanation, component roles, interaction order, guide procedures/prerequisites/caveats, page/slide context, apiMentions rules, uncertainty -- AC1-3.
- [ ] Real slice: prepare 2024.0.07 bundle with guides, agent-written drafts, accept, check, status; record results in `_bmad-output/implementation-artifacts/verification/STORY-3-9-VERIFICATION.md`.
- [ ] `docs/{server-guide,roadmap}.md`, `sprint-status.yaml` -- document commands; 3.9 status.

**Acceptance Criteria:**
- Given a multi-file sample application, when analyzed and checked, then the report shows an application explanation, concept implementations, component roles and ordered interaction, each with verified evidence.
- Given a deck and an HTML article, when prepared and analyzed, then claims cite section context and page/slide where present, and a concept may link guide and sample only with evidence from both.
- Given the rubric fixtures, when graded, then every negative case is WITHHELD or INCOMPLETE and every positive is GROUNDED.
- Given the real slice, when `analysis-status` runs, then covered/missing/stale counts are truthful and rerunning skips unchanged covered units.

## Design Notes

Report shape (sidecar, not part of the package): `{version:"grounding-report/1", packageDigest, contextDigest, catalogBuildId, claims:[{id, verdict, mentions:[{token, status, recordKey?}]}], summary:{grounded, withheld, incomplete, mentionsByStatus}}`.

## Verification

**Commands:**
- From `app/` with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`: `./gradlew :domain:test :cli:test checkDependencyDirection` -- all pass.
- `uv run --no-project --with jsonschema python tools/contracts/verify_contracts.py` and contextual Python tests -- pass, known answers unchanged.
- Real slice commands in the verification file -- reports and status produced.
