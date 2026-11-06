---
title: 'Connect Lucy samples through retained configuration'
type: 'bugfix'
created: '2026-11-06'
status: 'done'
route: 'dispatch'
baseline_commit: '230da26eb309c2d99d5381f1001004aa07f70c79'
context: ['{project-root}/AGENTS.md', '{project-root}/_bmad-output/implementation-artifacts/verification/LIGHTSPEED-2024.0.07-RESIDUAL-AUDIT.md']
---

<frozen-after-approval reason="human-owned intent -- do not modify unless human renegotiates">

## Intent

**Problem:** Lightspeed 2024.0.07 has 296 unassigned Java sources, including 200 Lucy components. Omitted addon XML/CFG inputs disconnect declared application context.

**Approach:** Freeze configuration and follow source references per application. Verify on `D:/Luciad Training/1. Installation/LuciadLightspeed_2024.0.07/samples`; never substitute Fusion.

## Boundaries & Constraints

**Always:** Preserve context/1, identities, Java dependencies and layout overrides. Retain configuration under the existing samples/resources/samples tree as METADATA with hashes/line evidence. Keep the existing CLI and service signatures. No extra input root or implicit sibling reads. Resolve classpath resource names through the admitted resources directory, not an including file's parent. Missing SDK-level configuration stays partial. Version the automatic profile/recipe without absolute-path identity.

Contexts describe defaults, not runtime activation. XML local entries override included same-class entries; exclusions remove configuration edges. CFG local values override included values. Apply source-proven subclass replacement; unknown inheritance, sibling conflicts, duplicate entries and unsupported structures remain partial. Keep overrides per application. Java references may independently retain excluded source.

**Never:** Load/compile/execute SDK classes, solve against JARs, fetch schemas/entities, call models/network, publish, change ratified formats, or force every residual into an application. Provider/servlet/example context models and Story 3.9 analysis remain separate.

## I/O & Edge-Case Matrix

| Input/state | Behavior |
|---|---|
| Literal/default configuration and exact local type | Retain and traverse evidenced resources/source dependencies. |
| Includes, overrides, exclusions | Apply supported precedence per application; no excluded configuration edge. |
| Two applications reuse components | Preserve application identities and shared membership. |
| Dynamic/missing/ambiguous reference, cycles, malformed/unsupported branch | Bounded partial issue; withhold uncertain edges. |
| Comments, unrelated strings, runtime options | No inferred activation or exact API proof. |
| DTD/entity, escaping roots/output, namespace collision, exhausted bounds | Reject before saving; no external resolution or successful partial result. |
| Replay, relocation, changed configuration | Stable logical identities; changed bytes/options invalidate context digest. |

</frozen-after-approval>

## Code Map

Exact repository-relative directory aliases:
- `E`: `app/ingest-examples/src/main/java/com/luciadmcp/knowledge/ingest/examples`
- `C`: `app/cli/src/main/java/com/luciadmcp/knowledge/cli/preparation`
- `ET`: `app/ingest-examples/src/test/java/com/luciadmcp/knowledge/ingest/examples`
- `CT`: `app/cli/src/test/java/com/luciadmcp/knowledge/cli`

`E/ContextPreparationService.java:14`: source admission. `E/SampleContextExtractor.java:104`: bounded traversal. `C/PrepareContextCommand.java:11` and `C/ContextSnapshotStore.java:46`: reuse unchanged CLI/output containment. Reuse SourceAdmission and existing metadata contracts.

## Tasks & Acceptance

**Execution:**
- [x] `E/ContextPreparationService.java` -- retain bounded XML/CFG/properties under resources/samples; preserve the existing service API.
- [x] `E/LucyConfigurationResolver.java`, `E/SampleJavaConfigurationReferences.java` -- add secure internal parsers and AST resource/local-type references; no SDK execution.
- [x] `E/SampleContextExtractor.java` -- integrate per-application configuration traversal, metadata membership, diagnostics and profile/recipe versioning.
- [x] `ET/LucyConfigurationResolverTest.java`, `ET/SampleContextExtractorTest.java`, `CT/PrepareContextCommandTest.java` -- test the matrix, shadowing, bounds, IO and CLI/service equivalence.
- [x] `docs/server-guide.md`, `docs/roadmap.md`, `_bmad-output/implementation-artifacts/verification/PRE-3-9-LUCY-CONFIGURATION.md` -- document supported rules, reproducible correct-install counts, every changed membership and remaining limits.

**Acceptance Criteria:**
- Given synthetic COP/showcase defaults, when preparation runs, then cited configuration/source associations establish deterministic membership with overrides/exclusions, without runtime-activation claims.
- Given the confirmed sample directory through the existing CLI, when preparation/replay runs, then all 2,038 Java hashes/example IDs stay stable, metadata reopens without originals, and measured results explain changes from the 296 residual baseline.
- Given import/reflection/manual/unknown fixtures, when regression tests run, then supported behavior remains valid and no unrelated story/publication status advances.

## Implementation Notes

- Completed the existing grouping bug fix through the unchanged CLI. Implementation/evidence commits were preserved separately; final source commit is 42507f28e9075de9f8fc98ffb090ec6d02889b69. All review findings and follow-up binding variants are resolved with regressions and independently confirmed. No finding was deferred.
- Parent final verification passed 51 ingest-example tests and 151 CLI tests (one existing skip), dependency direction and CLI installation. Post-review preparation reproduced digest 87d9ad1dd23ec4cce473233998c312275b2463b8b4156da4a08d8c71b625a6e5 on the confirmed installation: 992 application, 871 shared, 175 unassigned Java files. All 2,038 Java identities/hashes remain stable. Missing/unsupported configurations remain explicit partial diagnostics; this does not close Story 3.9.

- Parent independently inspected the unified baseline diff, verified all 2,038 Java identities/hashes and all 341 inventory rows against manifests/live sources, and mapped every matrix row to executed passing JUnit tests. Required Gradle and affected Python/contract checks passed; same-root and relocated-input replay evidence is recorded in verification/PRE-3-9-LUCY-CONFIGURATION.md.

- Scope narrowed with owner approval: implement inside existing sample preparation; no new CLI surface, external config root, public format, or new story. Baseline source and audit are fixed to Lightspeed 2024.0.07.

## Spec Change Log

## Review Triage Log

- medium, patch -- Follow-up current-source probes confirmed static-initializer locals and anonymous-class fields can still borrow an outer named type's constant. No callable skips local checks; an anonymous method's callable is not owned by that named type. Withhold constant lookup outside a callable directly owned by the resolved named type, retaining partial diagnostics; regress both boundaries. All previously reported binding cases were confirmed fixed.

- medium, patch -- Follow-up confirmed the constant-binding fix was incomplete: Main's runtime instance FILE passes the owner-field existence guard, then Helper's static FILE supplies the compilation-unit map value. The reviewer compiled current sources and reproduced a definite wrong resource while all existing regressions passed. Require the actual owner declaration to supply a static-final literal; add the cross-type field regression. Array binding and indirect sibling findings were confirmed resolved.

- medium, patch -- Configuration NameExpr arguments ignore parameter/local shadowing and can substitute an unrelated static field. Reviewer reproduced a dynamic argument becoming a definite addon resource. Bind/withhold the existing constant lookup and add a negative regression; no public surface change.
- medium, patch -- COP-style array matching crosses methods/variable bindings and accepts overwritten same-index assignments. Reviewer reproduced a disconnected setup array activating a different launcher argument. Restrict the existing predicate to a demonstrated same-binding ordered option/value pair and regress the failure.
- medium, patch -- Base removal is transitive but replacement-conflict detection only checks immediate parents. Reviewer reproduced two indirect replacements retaining both configuration branches. Reuse bounded ancestry for the configured-base conflict and test indirect siblings, preserving independent addons with unconfigured shared bases.

## Design Notes

User approved continuing as the existing grouping bug fix on 2026-11-06 and rejected treating it as a new feature. No new CLI option/config root. Keep SDK-level missing includes explicit. Commit cohesive verified changes; preserve branch history.

All following SDK documentation paths are relative to D:/Luciad Training/1. Installation/LuciadLightspeed_2024.0.07. Local SDK evidence: `docs/articles/guide/lucy/architecture/addons.html:258-268` (XML precedence), `docs/articles/howto/lucy/setup/customizing_addons.html:259-298` (exclusions/subclasses), `docs/articles/howto/lucy/setup/custom_config_file.html:219-247` (CFG overrides). Unsupported loader/runtime semantics stay partial.

## Verification

From `app/`, use the existing Windows/cached-dependency setup:
`./gradlew.bat --offline :ingest-examples:test :cli:test checkDependencyDirection :cli:installDist --console=plain`.
Run affected contract/Python checks, independent review and real-install replay. Verify associations/exclusions, not just residual counts.
