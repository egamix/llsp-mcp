---
title: 'Group sample sources by import reachability'
type: 'bugfix'
created: '2026-11-04'
status: 'in-progress'
route: 'oneshot'
baseline_commit: '54ee821ab91299a0857f46774dd05485dfb5f485'
context: ['{project-root}/AGENTS.md', '{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

Replace the launch-index profile's folder-membership heuristic in `SampleContextExtractor` with deterministic import reachability, the approved prerequisite for Story 3.9. Start from every retained indexed main class, retaining one application identity per launch package/root (multiple entry classes in that root remain one application). Follow the already parsed non-static `samples.*` imports transitively; wildcard imports cover their exact package, imported nested types resolve to their retained outer source, and implicit same-package references include peers. Sources reached by one application belong to it; sources reached by two or more are shared; unreached or invalid/partially parsed sources remain unassigned with honest issues. No special treatment of a folder named `common`. Preserve manual root/shared overrides and unknown-layout behavior. Keep source/record identities and frozen bytes, use a new profile/recipe identity for the changed grouping, and retain source-evidenced shared-helper hints. Bound traversal and retained dependencies; unsupported static-only, fully-qualified-only, reflection and resource dependencies remain explicit limitations rather than proof of complete application context.

Verify cycles, transitive helpers outside application folders, wildcard/same-package/nested imports, helpers reached by only one application, orphan/invalid/missing sources, deterministic replay, manual overrides and context reopening. Rerun preparation on the installed 2024.1.10 samples, record measured membership/shared/unassigned counts and remaining gaps, and leave the rest of Story 3.9 incomplete. Update grouping instructions/planning evidence without changing ratified formats, compiling/running samples, calling models, publishing, or modifying the installed SDK. Commit cohesive verified changes on the current feature branch, then review independently.

</frozen-after-approval>

## Implementation Notes

- Localized prerequisite, with known approved import rules, no unresolved intent choices and no irreversible operation. The parent implements directly using the one-shot workflow; Story 3.9 as a whole remains backlog.

- Implemented deterministic launch-root reachability, exact-package wildcard and same-package expansion, nested-type ownership, duplicate-type rejection, finite edge/work budgets and shared references. Explicit overrides retain the previous profile and recipe.
- Initial verification: `:ingest-examples:test :cli:test checkDependencyDirection :cli:installDist` passed; 13 ingest-example tests and 150 CLI tests, zero failures, one unrelated existing CLI symlink skip. Real installed-layout verification and independent review follow.
