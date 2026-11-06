---
title: 'Follow literal reflective sample dependencies'
type: 'bugfix'
created: '2026-11-04'
status: 'done'
route: 'oneshot'
baseline_commit: 'e1034cc7351c12132e6ffd2dc2e72781818b927f'
context: ['{project-root}/AGENTS.md', '{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

Extend automatic sample grouping to follow explicit Java `Class.forName` calls whose class-name
argument is a string literal naming retained sample source. Recognize normal `Class` and explicit
`java.lang.Class` receivers, one-argument and three-argument overload shapes, binary nested names
and sample object-array names. Use AST syntax and existing local declared-type identities; ignore
comments, plain strings, unrelated receiver names and locally known shadowed Class bindings.
Computed/unsupported class names and missing local targets remain explicit issues, not guessed
links. Follow resolved targets through the existing bounded transitive traversal and shared-source
hint rules. Do not execute code, load classes, call models/network, solve against SDK JARs or
change the current explicit-override/unknown profiles, public extraction result or ratified formats.

Version the changed automatic profile/recipe. Keep source IDs, retained bytes and existing example
associations stable. Test real AST references, nested/array names, transitive/shared targets,
unresolved/dynamic targets, false positives/shadowing, input ordering and preserved overrides.
Reprepare the installed 2024.1.10 samples and report actual changes from the 117 unassigned
baseline, including remaining causes/limits and deterministic replay. This is the first residual
grouping extension; framework/configuration entry points and full Story 3.9 analysis remain separate.
Commit verified implementation and follow-up evidence separately on the feature branch, review
independently, and preserve existing commits.

</frozen-after-approval>

## Implementation Notes

- Localized, reversible extension of the approved grouping prerequisite, with no unresolved intent
  choices. Implement directly using the one-shot workflow; Story 3.9 itself remains backlog.

- Implemented AST-only reflective reference collection and exact local binary-name indexing. All
  top-level/member types are indexed, including secondary top-level types; ambiguous binary names
  remain unresolved. Local/anonymous compiler-generated class names are not invented.
- Receiver checks use call-local lexical scope, common Java 21 pattern branches/guards/switches,
  resource scopes and named/anonymous/enum/record fields. Name validation and per-file references,
  declared types and global work/edge budgets remain bounded; no class loading is performed.
- Final affected Java verification passed: 32 ingest-example tests, 150 CLI tests, zero failures,
  one unrelated existing CLI symlink skip; dependency direction and distribution build passed.

## Review Triage Log

- medium, patch — Whole-unit shadow scans suppressed unrelated valid calls. Scoped declarations,
  parameters, imports, fields and local statements to each call; unrelated/sibling/later-declaration
  regressions pass.
- medium, patch — Java 21 pattern variables could create false links. Added branch/condition/guard
  and switch-entry binding checks with explicit positive and negative scope regressions.
- medium, patch — Dotted canonical nested names incorrectly matched binary names. Exact AST-derived
  binary identities now require `$` for member types; invalid dotted targets remain unresolved.
- medium, patch — Filename-only indexing missed secondary declared types. Index every retained
  top-level/member type through existing declared record IDs; test secondary, `$` identifiers and
  ambiguous binary collisions without selecting a source arbitrarily.
- medium, patch — Malformed sample array descriptors disappeared without issues. Emit bounded
  INVALID_ARRAY_DESCRIPTOR problems while still omitting valid primitive arrays.
- medium, patch — Follow-up found lost resource-variable bindings. Account for preceding resources
  and try body without leaking into catch/finally/after statements; regression passed.
- medium, patch — Follow-up found lost anonymous-body fields. Inspect applicable anonymous bodies,
  enum-constant bodies and record components without leaking into constructor arguments or outer
  scopes; regressions passed. Independent follow-up verified both final fixes without a new defect.

- Final real-install replay after all fixes preserved context `f048bd30f627fb8bd2d34077afcf56d0430cdcf1f1a0b1325ad64f7b80878d3a`, raw source/example identities, 485 unique members, 544 shared and 112 unassigned Java files; elapsed 8.529 s. Implementation/test commit: `0badced024531a2b15b8063f6dc44adc5e2b534e`. Five contextual Python tests and 136 contract checks passed. See [verification](verification/PRE-3-9-LITERAL-REFLECTION.md). Configuration/other reflection support and full Story 3.9 analysis remain separate.
