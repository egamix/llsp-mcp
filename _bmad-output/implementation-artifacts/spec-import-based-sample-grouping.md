---
title: 'Group sample sources by import reachability'
type: 'bugfix'
created: '2026-11-04'
status: 'done'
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


## Review Triage Log

- medium, patch — Indexed seeds were admitted from filename/parse success without a declared main type. Added declared type-record identity checks and a wrong-main regression; no model, compiler or new public surface.
- medium, patch — Prefix fallback accepted nonexistent nested imports. Required the imported local type record to exist, retained unresolved issues, and added a Ghost nested-type regression while preserving valid nested imports.
- low, patch — All-shared roots cannot be enumerated through `application` membership fields alone. The retained index and entry hints preserve their root/seed association. Documented this limitation and derivation route, with a two-root regression; no format change or false unique membership.
- medium, patch — Shared hints scanned all eligible files per source outside the traversal budget. Indexed shared peers by package and included hint expansion in the work budget; existing shared-peer tests cover retained behavior.
- medium, patch — The new shared-reference cap also rejected previously admitted explicit overrides under an unchanged profile. Scoped the cap to automatic grouping and added a 102,400-reference override regression under existing snapshot bounds.
- medium, patch — Traversal-work and retained-reference exhaustion lacked distinct fixtures. Added independent stress cases for both typed failures; no partial context can return.
- low, patch — Roadmap and Story 3.8 prose still directed future work to superseded folder grouping. Updated those current statements; historical frozen specs remain unchanged.
- low, patch — Real aggregation/replay measurements lacked a reproducible procedure. Added source-free aggregation and replay commands below the verification record, preserving private SDK artifacts outside Git.

- Review fixes verified: 17 ingest-example tests (12 grouping cases), 150 CLI tests, zero failures, one unrelated existing CLI skip; dependency direction and distribution passed. The documented real-install aggregation/replay procedure ran successfully after the fixes: identical context digest/classifications, 6.920 s first process and 6.931 s replay, unchanged manifest. Five contextual Python checks and 136 contract checks also passed.

- Independent follow-up verified all eight dispositions against current code and tests, with no concrete regression. Implementation commits: `e3a5346ea4aea60bdb7da49d6c60cb9cf84b40ff` and `65266d48506673de6b5f8a6d79c217380f13fc11`. The grouping prerequisite is complete; Story 3.9 semantic analysis remains backlog.
