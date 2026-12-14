# Re-run 2026-12-14 (b): Observer sites, luciad-mcp with `read-tools/5`

Same task text, same base workspace, same prompt and model (Sonnet 5.5) as the
[first re-run of the day](../rerun-2026-12-14/report.md); only the luciad-mcp arm was run again. Server: image
`14f0a54`, build b-032ba5ca (adds the SDK configuration files), plugin 0.2.4 with `read-tools/5` (compact
responses, search about 9.2 KB instead of 18.3 KB). Transcript in `local/rerun-2026-12-14b/` (git-ignored).

So two things changed against the first re-run: smaller responses and the configuration files in the index.

## Results

| | luciad-mcp `/5` (this run) | luciad-mcp `/4` (first re-run) | File reading (first re-run) |
|---|---|---|---|
| Compiles (checked here with the task's command) | yes, 0 errors | yes | yes |
| Compiles until the first pass | 1 | 2 | 2 |
| Time | 909 s | 1052 s | 869 s |
| Evidence calls | 61 MCP: 25 search, 21 get_record, 13 check_symbols, 1 resolve, 1 index_status | 71 MCP | 49 file reads and searches |
| MCP result text in the transcript | 1.10 M characters | 1.82 M characters | n/a |
| Context compactions | 2 | 3 | 1 |
| Code | 11 Java files, 2 configs, 3 add-on entries | 12 Java files, 2 configs | 10 Java files, 1 config |

Call counts are the agent's own `result.md` table; the transcript holds a few more tool calls (30 search,
23 get_record, 17 check_symbols) because some were repeated after compactions.

## Correctness ([rules](../rerun-2026-12-14/rules.md)), pre-check, owner to confirm

- R1-R4: reads under `readLock`; changes under `writeLock` with `elementChanged(..., FIRE_LATER)` and
  `fireCollectedModelChanges()` after the lock; no `FIRE_NOW`.
- R5: model listener work goes to the event thread with `invokeLater`.
- R6: `unplugFrom` removes the panel tool, the map listener and the controller's model listeners and coverage,
  but **not** the create-site button that `setUpMap` inserts into each map's action bars
  (`TLcyActionBarUtil.insertInConfiguredActionBars`). Possible violation.
- R7: registered in `map_centric_addons.xml` with its config files.
- Mistakes 1-4 of 2026-12-11 do not recur (`ABOVE_GROUND_LEVEL`, no unchecked names in the final code, locking,
  names set on creation). Every import and member was checked after the last edit (72 classes, 153 members EXACT);
  first-pass `check_symbols` returned 8 `UNKNOWN_IN_SCOPE`, none reached the final code.

## Observer height: the configuration files made the difference

The first re-run's luciad-mcp arm could not find `TLcyLOSAddOn.cfg` or `addons_data.xml` and set the coverage
centre after creating it. This run searched for `addons_common.xml`, found the config records (21 MCP results
mention them) and took the same route as the file-reading arm and the Luciad FAQ: a `TLcyLOSAddOn` subclass
overriding `createCenterPointShapeProvider`, registered with `lucy/tea/lineofsight/TLcyLOSAddOn.cfg`, without
excluding the default add-on (as the guide says). Not checked at runtime.

## Verdict

Smaller responses: one compaction fewer (2 vs 3), 39% less MCP text in the context, 14% faster than the `/4`
run. Configuration files: the agent now chose the documented design for the observer height. It is still 4%
slower than file reading and compacts once more. One run each, so hints, not proof.
