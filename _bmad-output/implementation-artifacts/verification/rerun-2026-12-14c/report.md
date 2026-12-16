# Re-run 2026-12-14 (c): Observer sites, luciad-mcp with image `41438fe`

Same task text, base workspace, prompt and model (Sonnet 5.5) as [re-run (b)](../rerun-2026-12-14b/report.md);
only the luciad-mcp arm was run again. Server: image `41438fe`, build b-032ba5ca, plugin 0.2.7, `read-tools/5`.
Two server changes since (b):
- `check_symbols` `/5` leaves out what an EXACT verdict repeats (30% smaller on (b)'s calls).
- Search looks up code names inside a sentence query and puts their exact records first.

Transcript in `local/rerun-2026-12-14c/` (git-ignored). Agent's report: [result-mcp.md](result-mcp.md); code:
[run-mcp.diff](run-mcp.diff).

## Results

Counts come from the transcript (unique tool calls). The (b) column is recounted the same way, so it differs from
(b)'s report, which double-counted MCP text.

| | (c) this run | (b) `/5` | first re-run `/4` | File reading |
|---|---|---|---|---|
| Compiles (checked here with the task's command) | yes, 0 errors | yes | yes | yes |
| Compiles until the first pass | 1 | 1 | 2 | 2 |
| Time | 742 s | 909 s | 1052 s | 869 s |
| Context compactions | 1 | 2 | 3 | 1 |
| MCP calls | 53: 20 search, 22 get_record, 10 check_symbols, 1 index_status | 61 | 71 | n/a |
| MCP result text | 0.59 M characters | 0.80 M | 1.30 M | n/a |
| check_symbols text | 109 k (10.9 k per call) | 249 k (19.2 k per call) | | |
| search text | 205 k (10.3 k per call) | 292 k (11.7 k per call) | | |
| get_record text | 275 k (12.5 k per call), 6 spilled to files | 259 k (12.3 k per call), 4 spilled | | |
| Cache-read input tokens | 12.4 M | 12.1 M | 16.9 M | 10.3 M |
| Code | 11 Java files, 1 config, 4 add-on entries | 11 Java files, 2 configs, 3 entries | 12 Java files, 2 configs | 10 Java files, 1 config |

## Names in queries

15 of the 20 searches put 1 or 2 named records first (`matchedBy: COORDINATE`), for example `TLcyLOSManager` and
`TLcyLOSAddOn` for "TLcyLOSManager how to add line-of-sight coverage to a domain object, TLcyLOSAddOn
getLOSManager". The agent made no `resolve_symbol` call ((b): 1) and 5 fewer searches. In (b), 3 searches went
to finding one config key (`toolBar.smallIcon`); this run had none of those.

## Correctness ([rules](../rerun-2026-12-14/rules.md)), pre-check, owner to confirm

- R1: model enumeration under `readLock` (`ObserverSiteModels.sites`, the LOS centre provider). Possible gap: the
  panel's cell renderer, `updateFromController` and the workspace encoder read `getObserverHeight()` and
  `getName()` outside the lock (on the event thread, after the snapshot).
- R2-R4: height and coverage changes under `writeLock` with `elementChanged(..., FIRE_LATER)` and
  `fireCollectedModelChanges()` in `finally`; no `FIRE_NOW`. Workspace decode adds elements with `NO_EVENT` to a
  model no one else sees yet.
- R5: model and layered listeners move work to the event thread with `invokeLater`; workspace events with
  `invokeAndWait`.
- R6: **met this time.** `unplugFrom` removes the pane tool, the map listener, the workspace listener, the
  controller's view and model listeners and the coverage, and removes the create button with
  `TLcyActionBarUtil.removeFromConfiguredActionBars`. In (b) the button stayed. The agent searched for this
  ("remove inserted active settable from action bars when map component removed").
- R7: registered in `map_centric_addons.xml` with its config file.
- Observer height: same design as (b) and the file-reading arm, a `TLcyLOSAddOn` subclass overriding
  `createCenterPointShapeProvider` with `ABOVE_GROUND_LEVEL`, registered under the default add-on's name with
  `TLcyLOSAddOn.cfg`. Not checked at runtime (license expired).
- Every Luciad name in the final code was checked after the last edit: 73 types, 173 names EXACT.

## Verdict

Fastest run of the four so far (742 s, 15% under file reading) and the first MCP run with no more compactions
than file reading (1 each). MCP text down 26% from (b), most of it from `check_symbols`. Cache-read tokens did
not drop (12.4 M vs 12.1 M): the run made fewer calls, but each turn still carries the context. R6 is met; all three earlier runs, file reading included, left the create button in the action bars.
One run each, so hints, not proof.
