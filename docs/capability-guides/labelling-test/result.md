# Labelling guide test, 2026-12-03

One task, one run per arm, three fresh Sonnet 5.5 agents running at the same time.
Build `b-a8f8520e…` (keyword search, not the hybrid branch). Compile only: the development licence has expired.
The 21-item checklist was written before any run, by the author of the guide. The author also scored it, not blind.
The guide arm read the guide as a file; finding it through search was not tested.
The prompts told all runs not to use other skills, so neither app run loaded the Luciad skill. This does not
show how the app performs with it.
The tested guide draft is kept on the branch `codex/labelling-guide` at `a648f87`; it is unapproved and not merged.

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
