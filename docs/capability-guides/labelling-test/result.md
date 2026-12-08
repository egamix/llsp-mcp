# Labelling guide test, 2026-12-03

One task, one run per arm, three fresh Sonnet 5.5 agents running at the same time.
Build `b-a8f8520e…` (keyword search, not the hybrid branch). Compile only: the development licence has expired.
The 21-item checklist was written before any run, by the author of the guide. The author also scored it, not blind.
The guide arm read the guide as a file; finding it through search was not tested.

| | Files only | App | App + guide |
|---|---|---|---|
| Time | 327 s | 259 s | 119 s |
| Tokens | 203,185 | 341,696 | 173,196 |
| Tool calls | 36 | 52 | 23 |
| Compile attempts (errors) | 1 (0) | 2 (1) | 2 (0) |
| Pass | 20 | 19 | 12 |
| Fail | 0 | 1 | 7 |
| Unsure without running | 1 | 1 | 2 |

Per item (P pass, F fail, U unsure):

| Arm | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 12 | 13 | 14 | 15 | 16 | 17 | 18 | 19 | 20 | 21 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Files | P | P | P | P | P | P | P | P | P | P | P | U | P | P | P | P | P | P | P | P | P |
| App | P | P | P | P | P | P | P | P | P | P | P | P | P | U | P | P | P | P | P | F | P |
| App + guide | P | F | F | F | P | P | P | U | P | F | F | F | F | U | P | P | P | P | P | P | P |

## Why the guide arm failed

1. It set the algorithm and group once, then submitted three labels. `submit()` clears both, so
   the data block and comment got the default algorithm and the default group. `Probe.java` run
   against the SDK collector shows this: first submit has the group, the next two have null.
   This one mistake accounts for items 2, 3, 4, 12 and 13. The guide never says it.
2. It drew the track icon as a label and added no obstacle provider (items 10 and 11). The guide
   presents "icons that must not overlap are labels" as a general pattern. It does not say when
   to use that and when to use obstacles, although it describes obstacles elsewhere.
   The task did not ask for moving icons. Icons are now also hidden with the labels when zoomed out.

The guide arm made 16 evidence calls to the app; the app arm made 45.

## Other findings

- The app arm hit the non-existent `invalidate` call from the API docs, which the guide lists.
- The app arm places the comment 45 px to the side of the data block: it uses the track offset for
  a label anchored to the block. It still follows the block, so item 8 passes.
- Evidence rules were kept: neither app arm read SDK documentation, articles or samples on disk.

Do not fix the guide against this task and then retest with this task.

## Limits and follow-up (review, 2026-12-09)

- One run per arm, one task, three agents at the same time. The guide author wrote the checklist and
  scored it, not blind, and the guide was written with this task's requirements in view.
- The 7 guide-arm failures have 2 root causes (above). Item 11 checks an obstacle provider the guide arm
  did not write, so it is closer to N/A than FAIL.
- The guide arm wrote 211 lines against 386 and 515 and made fewer evidence calls; faster is not the
  same as better here.
- Behavioural items (7, 12, 14, 19) were judged by reading code; nothing was run (licence expired).
- The three arms' TrafficLabels.java files are agent outputs that compile but were never run. They are
  test evidence, not sample code.
- The guide now states the `submit()` reset rule and when to use an obstacle provider instead of an
  icon label. Retest on a different task.
