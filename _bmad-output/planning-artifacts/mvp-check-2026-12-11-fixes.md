# MVP check 2026-12-11: what went wrong and the planned fixes

## The run

Task: add an "Observer sites" add-on to Luciad's map-centric Lucy sample base (action-bar entry, point
layer, line-of-sight coverage through Lucy's terrain analysis, dockable list panel, workspace save).
One Sonnet agent, the `luciad-sdk` skill and the live server (build b-832fc279) only; compile-only
because the bundled license expired. Task text, the MCP run's report and how to rebuild the workspace:
[mvp-check-2026-12-11/](../implementation-artifacts/verification/mvp-check-2026-12-11/). The workspace itself is in
`D:/tmp/mvp-check/` (outside the repo; the run's commit is `553d8c6` in `run-mcp`).

Result: compiles after 2 attempts, 475 s, 29 MCP calls, all five points present in the code, not run.

## Mistakes and their causes (from the agent's calls and the server's replies)

| # | Mistake | Cause | Kind |
|---|---|---|---|
| 1 | `TLcdCoverageAltitudeMode.ABOVE_OBJECT` instead of `ABOVE_GROUND_LEVEL` for the observer height | The agent could not list the constants of the type: `get_record` on a type returns its signature and description but no members, and no tool lists members. It guessed five names with `check_symbols`; each came back `UNKNOWN_IN_SCOPE` with no near names, although `ABOVE_GROUND` is a prefix of the real one. Its search ranked the constant 7th; it asked for 6. | Server: missing capability |
| 2 | `TLcdAWTUtil.isEventDispatchThread()` (does not exist), the one compile error | It checked a list of 30 names made before writing, then wrote 547 lines; names added while writing were never checked. The skill says "every name the code uses" but does not say to take them from the finished code. | Skill wording |
| 3 | Model events fired with `FIRE_NOW` inside the write lock | The server has the rule (an approved explanation and the threading guide are the top hits for it). None of the 11 searches asked how to change a model safely; all asked how to call one API. | Skill: no step to look up the rules of an area |
| 4 | Site names set inside a model listener without a lock | Same as 3 | Skill |
| 5 | Coverage recomputed on every spinner step | General UI design, not SDK knowledge | Out of scope |
| 6 | No feedback when line of sight cannot be added (no terrain) | General UI design | Out of scope |
| 7 | `unplugFrom` leaves the workspace delegate and map listener registered | Partly Lucy convention (covered by 3), partly general care | Partly skill |
| 8 | Selected site not saved in the workspace | Not required by the task | None |

## Planned fixes

- **Work Item 5.10, type members, near names and usage rules** (server). See epics.md and the [usage rules measurement](../implementation-artifacts/verification/usage-rules-measurement-2026-12-11.md).
- **Work Item 7.3, check the finished code and look up area rules** (skill). See epics.md.

## Review: do the fixes address the causes, without tuning to this case?

| # | Fixed by | Why it is general |
|---|---|---|
| 1 | 5.10 member list: the agent sees all constants of `TLcdCoverageAltitudeMode` in one `get_record`. 5.10 near names: `ABOVE_GROUND` returns `ABOVE_GROUND_LEVEL` among its suggestions. Either alone would have fixed it. | Works for every type and member in the index, built from data the index already holds (member records and their owner). No per-type, per-topic or per-query rule. Same pattern as the existing overload list for wrong parameter types. |
| 2 | 7.3: check the names in the finished files, after the last edit, before compiling. | Applies to any task. No new tool. |
| 3, 4 | 5.10 usage rules: `check_symbols` returns the Javadoc rule sentences of each confirmed name and its declaring type, so "you must take a write lock" and "external locking must be used" arrive with the names the agent checked. Also 7.3. | The Javadoc's own wording for any API; measured at about 50 sentences for this 550-line task. |
| 7 | Approved practices (3.6, reactivated and folded with technique tags), surfaced by 5.10 and 7.3; until then 7.3 only (the Javadoc has no rule for it): for each SDK area the code changes (models, threads, layers and views, controllers, add-on lifecycle, workspaces), search how to do it correctly, not only which method to call. | The rule is phrased by area of the SDK, not by the locking case. The server already returns these rules; the step only makes the agent ask. |
| 5, 6 | Not addressed | General programming judgment; the server is not the place for it. |

Deliberately not planned (would be tuning to this run):

- Boosting enum constants or "altitude"/"terrain" terms in search. The constant's text ("heights above a
  reference terrain") is found; the ranking was 7th of a crowded field. The member list is the general fix.
- Adding a synonym "terrain = ground".
- A server-side "check this source file" tool. The agent can collect names from its own files; revisit
  only if 7.3 does not stop unchecked names.
- Putting practices into every search hit automatically. Larger responses for all queries, and 5.9 is
  making responses smaller.

How to tell the fixes work without overfitting: re-run this task **and** two coding tasks on other SDK areas that
do not involve these classes (for example the 2026-11-06 clustering comparison task), and count unchecked
names, guessed names and rule violations, not only compile success. A fix that only helps this task
does not count.

Run each task also with plain file reading and with Grounded Docs over the same inputs (owner,
2026-12-12). [Setup](../../docs/compare-luciad-approaches.md#third-arm-grounded-docs-added-2026-12-12)
