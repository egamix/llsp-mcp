---
title: 'Restore application coverage and freshness in analysis status'
type: 'bugfix'
created: '2026-12-02'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: ['{project-root}/docs/contracts/contextual-preparation.md']
---

<frozen-after-approval reason="human-owned intent">

## Intent

Story 3.9 status can omit applications whose launch files are shared and can miss changes to indirect helpers or shared sources reached through configuration. Enumerate usable indexed launch roots, retain each application's reachable shared sources, and use them in both the fingerprint and the reanalysis selection. Preserve the existing bundle and report formats and frozen older bundles. A shared-only application requires grounded application evidence citing its launch files to become covered.

</frozen-after-approval>

## Implementation Notes

- The ledger reconstructs application IDs from usable indexed launch files. An application with
  only shared sources keeps an empty exclusive member list and uses its launch sources as evidence.
- Indexed profile `/4` saves each application's complete shared-source selection at its first usable
  launcher. Earlier indexed profiles use the closure of their retained direct shared links.
- The unchanged frozen SDK bundle and a fresh `/4` bundle each listed 218 applications and 424
  guide sections. The old reports had 7 stale application units under the corrected fingerprint.
- The full offline Gradle test suite passed. Contract verification passed 136 checks.
- A legacy probe resolved 200 launch roots with the same 100 shared helper sources. A fresh `/4`
  probe prepared and listed 400 launch roots with 120,299 retained shared-source references.

## Review Triage Log

- Medium. The launch set now participates in shared-only fingerprints. Adding an indexed launch
  entry can change the required evidence with identical Java bytes. Regression verified.
- Medium. Grading now attributes an application claim to one application. A normal application can
  cite a shared launch source without covering the other root. Regression verified.
- Medium. Identical legacy seed sets now reuse their shared dependency closure within the existing
  traversal limit.
- Medium. Expanded launch selections now use the work and manifest bounds. The direct edge limit
  still applies to structural links.
- Medium. Agent instructions now describe evidence for shared-only applications and how to find launch files.
- Medium. The contract now explains why an older report can become stale and how to recheck it.
- Medium. The ledger regression now reopens a legacy bundle and exercises its cycle and indirect links.
