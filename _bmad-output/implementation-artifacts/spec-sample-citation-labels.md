---
title: 'Correct sample citation labels'
type: 'bugfix'
created: '2026-12-03'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent">

## Intent

Use the official card's extracted line range to label its citation. Refresh the live approved batch and check the label and line range on all 218 sample summaries. Preserve the approved text, citations, record IDs, and relationship edges.

</frozen-after-approval>

## Implementation Notes

- The live audit found 217 wrong labels. All cited ranges matched the intended cards.
- The fix uses explicit card ranges in `GroundingCheckService.GuideIndex`. The publisher verifies the new payloads and still recognizes the precise legacy payloads for rollback.
- The deployment reuses the validated SDK bundle and the same approved package.
- The CLI suite passed. The corrected build `b-a8f8520e8e41bf76bb610d5e1d23b23bfa7a4fa77ec2702ae9d63242fed3dd24` served all 218 correct card labels. The live audit checked each source range, citation section, and inline link. The staged catalog preserved every record and edge ID from the previous build.

## Review Triage Log

- Fixed the build identity for approved sample-page builds so the renderer change creates a fresh build.
- A citation gets the card title only when exactly one card encloses its full range. The regression test covers two cards and a range that spans both.
- Publication requires the corrected payloads. Reading an earlier published bundle permits its exact legacy rendering and still verifies the full payload and edges.
