# Idea links test — 2026-12-04

## What was built

- Two idea claims (shape create/edit; WMS layer) added to the 224 approved claims. Grounding check: 226/226 grounded, new API names EXACT.
- Approval written by `check-analysis --approve-if-grounded` (owner `grounding-check`, owner decision 2026-12-04).
- New `CITES_GUIDE` links from explanations to the guide and training sections they cite: 260 in the build.
- Test build `b-0af7f80c…` in `D:/tmp/ideas/index`, served on port 8772. The live server (8766, `b-f18b8d9f…`) is unchanged.
- Ingest reused saved file hashes and cached vectors: only 11 new passages were embedded; about 48 minutes in total, mostly Javadoc discovery.

## Search check

- "let the user draw and edit polygons on a Lightspeed map": the idea is not a top-5 hit itself. It is linked from two guide hits (the editing sample card and the creation-process guide section).
- "show a WMS layer in a Lightspeed view": the first hit is the WMS idea, linked to the tutorial section, both sample methods and `TLcdWMSDataSource`.

## Coding runs (same model, run at the same time, compile only; the licence has expired)

| Task | Server | Time | MCP calls | Compile attempts | Opened an idea record |
|---|---|---|---|---|---|
| Shape editing | live, no ideas | 186 s | 17 | 1, passed | n/a |
| Shape editing | test, ideas | 125 s | 18 | 1, passed | once, late |
| WMS layer | live, no ideas | 155 s | 22 | 1, passed | n/a |
| WMS layer | test, ideas | 115 s | 18 | 1, passed | no |

Both arms of each task wrote nearly the same code: the same builders, controllers and WMS calls. All four runs relied mainly on the tutorial and guide sections, which both servers have. One run of each pair; timing differences come from different search paths, not from the idea records, which were barely used.

## Conclusion

No measured benefit from the idea links on these two tasks: the tutorials already cover them, and agents read the tutorials directly. Ideas may matter only where the pieces are scattered and no tutorial joins them. These two tasks were chosen because the ideas covered them, so this was a favourable test.

Runs, code and call logs are in `D:/tmp/ideas/compare/`. Four runs wasted 2–9 `get_record` calls guessing argument names (`recordId` instead of `recordIds`, missing `includeContent`).

## Harder task: snapping and undo (2026-12-04)

Draw and edit polygons that snap to country borders and to each other, with Undo/Redo buttons that enable themselves. No tutorial covers all of it: the pieces are in the editing guide, the editing sample's `MainPanel` (snapper) and `LspCreateAction` (undo listener). The shape-editing idea links those pieces.

| Server | Time | MCP calls | Compile attempts | Opened the idea record |
|---|---|---|---|---|
| live, no ideas | 186 s | 15 | 1, passed | n/a |
| test, ideas | 196 s | 27 | 1, passed | no (opened the older sample summary that both servers have) |

The two programs are almost line for line the same: one `TLspPointToPointSnapper` and one `TLcdUndoManager` shared by the edit and create controllers, `snapTarget(true)` on both layers, `TLcdUndoAction`/`TLcdRedoAction` wrapped in `TLcdSWAction`, and `setActionToTriggerAfterCommit` to return to the navigation controller. The run without ideas found `LspCreateAction` as the first search hit and the undo/redo guide through search.

## Conclusion after three tasks

Idea links made no measurable difference. Ordinary hybrid search already returns the samples and guide sections that hold the pieces, and agents never needed the idea record to join them. Not measured: runtime behaviour (the licence has expired), and tasks in areas without a good sample.

## Same task with Sonnet 5.5 (2026-12-04)

Owner question: do weaker models gain more from pre-joined ideas? Four Sonnet runs of the snapping-and-undo task, run at the same time.

| Server | Run | Time | MCP calls | Compile attempts | Opened the idea record |
|---|---|---|---|---|---|
| live, no ideas | 1 | 116 s | 42 | 2, passed | n/a |
| live, no ideas | 2 | 119 s | 38 | 2, passed | n/a |
| test, ideas | 1 | 140 s | 32 | 2, passed | yes |
| test, ideas | 2 | 113 s | 39 | 2, passed | yes |

Unlike Opus, both Sonnet runs with ideas opened the idea. The outcome did not change: all four programs use the same design (shared snapper and undo manager on the edit and create controllers, `snapTarget(true)` on both layers, return to the navigation controller after commit), and every first compile failed on a wrong import package or a guessed method. Sonnet needed more searches than Opus (32–42 calls against 15–27) but finished sooner.

No measured benefit for Sonnet either. Not tested: smaller local models.

## Sonnet 5.5 with the Luciad skill (2026-12-04)

The earlier runs were told not to use skills, so they never saw the skill's rule to check every name. These four runs followed the skill, with calls sent through the same test clients.

| Server | Run | Time | MCP calls | Compile attempts | First-compile errors |
|---|---|---|---|---|---|
| live, no ideas | 1 | 166 s | ~39 | 2 | `TLcdSWAction` package |
| live, no ideas | 2 | 168 s | 56 | 2 | `TLcdSWAction` package; `buildInteractivePaintableLayer()` does not exist |
| test, ideas | 1 | 170 s | ~55 | 2 | `TLcdSWAction` package; `setName` on `TLcdSWAction`; wrong `canceled` override |
| test, ideas | 2 | 150 s | 32 | 3 | `TLspSetControllerAction` package |

With the skill the runs used `check_symbols` more and no longer called methods that do not exist on `TLcdUndoManager`, but every run still put a wrong package in an import. Two causes in `check_symbols`, both reproduced by hand:

1. **It does not tell the agent the package.** `TLcdSWAction` returns EXACT with a record ID only; the agent then writes the import from memory (`com.luciad.gui`). The fully qualified `com.luciad.gui.TLcdSWAction` correctly returns UNKNOWN_IN_SCOPE, but agents check simple names.
2. **It misses inherited members.** `TLspCreateController#appendController(ILspController)` and `TLcdVectorModel#setModelReference(ILcdModelReference)` return UNKNOWN_IN_SCOPE although javac accepts both. Agents then learn to ignore UNKNOWN.

Ideas still made no difference.

## Limits (review, 2026-12-09)

Read every "no measured benefit" above as inconclusive, not as proof of no benefit. One or two runs per
arm, compile only (the licence had expired), tasks picked because the ideas covered them, and the test
build differs from the live build in more than the idea records. The `check_symbols` defects found here
are fixed on master (`codex/check-symbols-fixes`). The code for guide links and auto-approval was not adopted;
its branch `codex/idea-links` was deleted 2026-12-09; the review is in `D:/tmp/branch-review/REVIEW.md`. The claims file
for approval was not carried over because it quotes training-deck text.
