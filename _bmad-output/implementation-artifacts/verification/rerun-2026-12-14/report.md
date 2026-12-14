# Re-run 2026-12-14: Observer sites, luciad-mcp vs file reading

Task: [Observer sites](../mvp-check-2026-12-11/TASK.md), frozen text, the 2026-12-11 workspace. Two arms (owner,
2026-12-14; Grounded Docs not set up yet). Each arm: one fresh Claude Code session on Sonnet 5.5, own clone of the
base, run at the same time. Server: container image `1d6a927f0667` (commit c5c6750), build b-832fc279. The
file-reading arm had the luciad plugin turned off in its folder and used the `luciad-local` skill, all SDK files
allowed; the luciad-mcp arm used the `luciad-sdk` skill and the server, all record types allowed.

Both sessions hit the account's 5-hour usage limit at 11:39 and were resumed at 12:42; the pause is left out of
the times below. Kept here: each run's `result-*.md` and `run-*.diff`; transcripts are in `local/rerun-2026-12-14/`
(git-ignored: they hold SDK documentation text).

## Results

| | luciad-mcp | File reading |
|---|---|---|
| Compiles (checked here with the task's command) | yes, 0 errors | yes, 0 errors |
| Compiles until the first pass | 2 (1 error: generics on the map listener) | 2 (first: 3 errors, one cause: method references) |
| Time, pause excluded | 1052 s | 869 s |
| Evidence calls | 71 MCP: 21 search, 26 get_record, 19 check_symbols, 2 resolve, 2 relationships, 1 index_status | 49 file reads and searches |
| Context compactions | 3 | 1 |
| Code | 12 Java files, 2 configs, 13 lines in the add-ons file | 10 Java files, 1 config, add-ons file |
| Approved explanations used | 7 | n/a |

**Counts (fixes plan):**

| | luciad-mcp | 2026-12-11 (old server) |
|---|---|---|
| Unchecked names | 0: 8 `check_symbols` calls (265 names) after the last `.java` write, more after the compile fix | at least 1 |
| Guessed names (`UNKNOWN_IN_SCOPE`) | 13, all before writing; none reached the final code | at least 6 |
| Rule violations ([rules](rules.md)), pre-check, owner to confirm | none found | 3 |

**Mistakes 1–4 of 2026-12-11** do not recur in either arm: `ABOVE_GROUND_LEVEL` is used; no compile error from an
unchecked name; model changes use `FIRE_LATER` under a write lock and `fireCollectedModelChanges()` after it;
site names are set when the site is created, not in a listener. `unplugFrom` removes what `plugInto` added in
both (R6).

**Pass rule** for the luciad-mcp arm (compiles, 0 unchecked names, mistakes 1–4 absent): met. One run, so a strong
hint, not proof.

## Where the arms differ

- **Observer height into the coverage.** File reading overrides `TLcyLOSAddOn.createCenterPointShapeProvider`
  and replaces the default add-on with its subclass, using the SDK's `lucy/tea/lineofsight/TLcyLOSAddOn.cfg`.
  This is the way the Luciad FAQ gives. The luciad-mcp arm found that FAQ but could not find the config path
  through the server, so it sets the centre point and altitude mode on the coverage after creating it; the LOS
  add-on may recompute them when the site changes. The file-reading solution is the more reliable one.
- **Workspace.** File reading registers a workspace object codec. luciad-mcp saves through its format's model
  encoder and decoder and assumes the companion file gets the `.obs` extension (unverified).
- **Doubt about loading.** luciad-mcp reported that the LOS add-ons might not be loaded. They are: the SDK's
  `lucy/addons.xml` includes `addons_common.xml`, which includes `addons_data.xml`, which loads `TLcyLOSAddOn`
  and `TLcyLspLOSAddOn`, and the map-centric file does not exclude them. The server could not show this.
- **Risk in the file-reading arm.** Its add-ons entry excludes `TLcyLOSAddOn` and adds the subclass at priority
  4999; the guide says a subclass with the same config file replaces the default without an exclude. Not
  checked at runtime.

## What the run shows about the server

1. **Responses are too large.** A search response is about 25–30k characters; 21 searches and 26 record reads
   compacted the context 3 times (file reading: once). This is Work Item 5.9.
2. **Lucy configuration files are not in the index.** `addons_data.xml` and the add-on `.cfg` files cannot be
   found, so the agent could neither confirm which add-ons load nor take the documented replace-the-add-on route.
3. **One rule is still missed.** `check_symbols` on `ALcyAddOn#unplugFrom` returns an unrelated
   `TLcyXMLAddOnLoader` sentence, not "It removes the functionality previously added" (both arms got R6 right
   anyway).

## Verdict

The 5.10/7.3 fixes work: none of the 2026-12-11 mistakes came back, every name was checked after the last edit,
and no guessed name reached the code. But luciad-mcp did not beat plain file reading on this task: file
reading was 17% faster, compacted less, and chose the more reliable design for the observer height, because it
could read the Lucy configuration files.
