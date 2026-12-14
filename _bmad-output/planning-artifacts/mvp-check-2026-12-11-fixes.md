# MVP check 2026-12-11: what went wrong and the fixes

Status (2026-12-14): Work Items 5.10 and 7.3 were built and merged on 2026-12-12 and are in review. A
plan review on 2026-12-14 found gaps in the built fixes and in the planned re-run. See
[Before the re-run](#before-the-re-run). [Verification](../implementation-artifacts/verification/5-10-7-3.md)

## The run

Task: add an "Observer sites" add-on to Luciad's map-centric Lucy sample base (action-bar entry, point
layer, line-of-sight coverage through Lucy's terrain analysis, dockable list panel, workspace save).
One Sonnet agent used only the `luciad-sdk` skill and the live server (build b-832fc279). The code was
compiled but not run, because the bundled license expired. The task text, the run's report, its diff
(`run-mcp.diff`) and how to rebuild the workspace are in
[mvp-check-2026-12-11/](../implementation-artifacts/verification/mvp-check-2026-12-11/). The workspace itself is in
`D:/tmp/mvp-check/` (outside the repo; the run's commit is `553d8c6` in `run-mcp`).

Result: compiles after 2 attempts, 475 s, 29 MCP calls, all five parts present in the code, not run.

## Mistakes and their causes (from the agent's calls, the server's replies and the run's report)

| # | Mistake | Cause | Kind |
|---|---|---|---|
| 1 | `TLcdCoverageAltitudeMode.ABOVE_OBJECT` instead of `ABOVE_GROUND_LEVEL` for the observer height | The agent could not list the constants of the type: `get_record` on a type returned its signature and description but no members, and no tool listed members. It guessed five names with `check_symbols`; each came back `UNKNOWN_IN_SCOPE` with no near names, although `ABOVE_GROUND` is a prefix of the correct name. Its search asked for 6 hits; the constant ranked 7th. | Server: missing capability |
| 2 | `TLcdAWTUtil.isEventDispatchThread()` (does not exist), the one compile error | It checked a list of 30 names made before writing, then wrote 547 lines; names added while writing were never checked. The skill says "every name the code uses" but does not say to take them from the finished code. | Skill wording |
| 3 | Model events fired with `FIRE_NOW` inside the write lock | The agent had part of the rule: it took the write-lock pattern, including `fireCollectedModelChanges`, from guide `29df1174` (report lines 39 and 42). It never got the whole rule where it used the API: `check_symbols` returned verdicts only, so the `FIRE_NOW` Javadoc ("Don't use this event mode") and the `ILcdModel` rule to fire outside the lock were not shown. None of the 11 searches asked how to change a model safely; all asked how to call one API. | Server: rules not returned with names; skill: no step to look up the rules of an area |
| 4 | Site names set inside a model listener without a lock | The `TLcdLonLatHeightPoint` rule ("external locking must be used") is in the class description, which the agent never fetched. | Same as 3 |
| 5 | Coverage recomputed on every spinner step | General UI design, not SDK knowledge | Out of scope |
| 6 | No feedback when line of sight cannot be added (no terrain) | General UI design | Out of scope |
| 7 | `unplugFrom` leaves the workspace delegate and map listener registered | The `ALcyAddOn#unplugFrom` Javadoc states the rule in plain words: "It removes the functionality previously added to the Lucy backend." The rule filter of 5.10 does not match this wording, and the agent never fetched the record. | Server: rule filter; skill |
| 8 | Selected site not saved in the workspace | Not required by the task | None |
| 9 | Guessed `TLcdModelChangedEvent#ELEMENTS_ADDED` and similar codes, then dropped event-code handling | Same as 1: no member list and no near names | Server: missing capability |
| 10 | One `check_symbols` call with 52 names was rejected (limit 50) | The skill does not state the limit | Skill wording |
| 11 | A made-up record ID sent to `get_record` (answered NOT_FOUND) | Agent error; the server answered correctly | None |
| 12 | Create controller, point editor and workspace order not verified | Cannot be checked without running the code | Out of scope (no license) |

## Fixes and why they are general

5.10 (server) and 7.3 (skill) are in epics.md. The
[usage rules measurement](../implementation-artifacts/verification/usage-rules-measurement-2026-12-11.md) sized 5.10.

| # | Fixed by | Why it is general |
|---|---|---|
| 1, 9 | 5.10 member list: the agent sees all constants of a type in one `get_record`. 5.10 near names: `ABOVE_GROUND` returns `ABOVE_GROUND_LEVEL` among its suggestions. Either alone would have fixed 1. | Works for every type and member in the index, built from data the index already holds (member records and their owner). No code is written for one type, topic or query. Same pattern as the existing overload list for wrong parameter types. |
| 2, 10 | 7.3: check the names in the finished files, after the last edit, before compiling, at most 50 names per call. | Applies to any task. No new tool. |
| 3, 4 | 5.10 usage rules: `check_symbols` returns the Javadoc rule sentences of each confirmed name and of its declaring type. 7.3 also helps. Open: see [Before the re-run](#before-the-re-run), items 2 and 3. | The Javadoc's own wording for any API; measured at about 50 sentences for this 547-line task. |
| 7 | Now: 7.3 area search. After the rule-filter fix (item 2 below), also 5.10. | The search step is phrased by SDK area (models, threads, layers and views, controllers, add-on lifecycle, workspaces), not by this case. |
| 5, 6, 12 | Not addressed | General programming judgment, or needs a runtime. |

Deliberately not planned (would be tuning to this run):

- Boosting enum constants or "altitude"/"terrain" terms in search. The constant's text ("heights above a
  reference terrain") is found; it ranked 7th among many close matches. The member list is the general fix.
- Adding a synonym "terrain = ground".
- A server-side "check this source file" tool. The agent can collect names from its own files; revisit
  only if 7.3 does not stop unchecked names.
- Putting practices into every search hit automatically. This would make every response larger, while 5.9
  makes responses smaller.

Approved practices (3.6) were reactivated for rules that no single API states. Mistake 7 turned out to be
stated in the Javadoc, so 3.6 needs a case of its own before it is built. See 3.6 in epics.md.

## Before the re-run

Found by the plan review on 2026-12-14. Items 1–5 must be done first; they belong to 5.10 and 7.3.
Items 2–4 were done on 2026-12-14 ([check](../implementation-artifacts/verification/5-10-7-3.md#review-fixes-2026-12-14));
items 1 and 5 were done later on 2026-12-14; all five are done.

1. **Deploy the new code.** The live container `luciad-mcp` was created on 2026-12-11, before 5.10 and 7.3
   were merged. Rebuild the image from master and redeploy. Before the first run, check that the server
   instructions contain the 7.3 reminders and that `check_symbols` on `TLcdCoverageAltitudeMode#ABOVE_GROUND`
   returns near names. Record the image ID and the commit in each run's report.
   *Done 2026-12-14: image `luciad-mcp-gpu:live` = `luciad-mcp-gpu:c5c6750` (ID `1d6a927f0667`, commit c5c6750),
   build b-832fc279 unchanged, GPU reranking on. The instructions carry the check-after-the-last-edit reminder,
   `ABOVE_GROUND` returns four near names, and `TLcdVectorModel#addElement` returns the `ILcdModel` lock rules.
   Rollback image: `luciad-mcp-gpu:54ed18b`.*
2. **Widen the rule filter (5.10).** The built pattern misses rules in plain imperative or descriptive
   wording: `ILcdModel#FIRE_NOW` ("Don't use this event mode", a constant the agent used), `writeLock(Object)`
   written without a space, and `unplugFrom` above. Add "do not / don't" and the `writeLock`/`readLock`
   spellings. Measure the noise again on a sample of 200 sentences after the filters, with the classification
   rule written down. The cap of 8 per name equals this task's maximum; derive it from the whole SDK
   (per record: median 1, 90th percentile 2, max 14) or state that it is a guess. *Done: "do not" counts only as
   a command; noise is now a third (was 42%); the cap cuts 2.6% of names and stays at 8.*
3. **Rules from supertypes (5.10).** Rules come only from the member and its declaring type.
   `TLcdVectorModel#addElement` is declared in `TLcdVectorModel`, so the `ILcdModel` lock rule is not returned
   with it. Also take the class-description rules of the declaring type's interfaces and superclasses,
   without duplicates and within the cap, and say in the response when the cap cut rules
   (`usageRulesTruncated`). Add a test: a concrete-class member whose locking rule is on the interface.
   *Done, up to 10 supertypes; rules for callers now come before rules for implementers, so an implementer
   sentence no longer pushes the `ILcdModel` lock rule out of the cap.*
4. **Null filter (5.10).** The built filter drops every sentence that contains "null", which also drops
   caller rules such as "must never return null". Treat a sentence as a parameter-value note only when "null"
   appears with a parameter name or a value word, as the range filter already does. *Done.*
5. **Hook seen live (7.3).** The `.java` edit hook was only run by hand. Confirm once that it fires in a live
   Claude Code session. Codex support is untested; the README says so until it is checked.
   *Done 2026-12-14 in a new Sonnet session: the reminder came after a Write and an Edit of a .java file, and
   not after a Write of a .txt file. Edits through the IntelliJ MCP server do not trigger it (deferred, see roadmap).*

Known limits, not fixed before the re-run: nested types are not in the member list; a wrong type name (not
member name) gets no near names; types with more than 200 members cannot list the rest; `.java` files
written through the shell do not trigger the hook; wildcard and static imports are not expanded by the
7.3 check.

## Re-run: how to tell the fixes work

Proposed 2026-12-14; the owner can change the pass rules.

**Tasks** (text frozen, copied into the repo):
[Observer sites](../implementation-artifacts/verification/mvp-check-2026-12-11/TASK.md),
[clustering](../implementation-artifacts/verification/mvp-check-2026-12-11/task-clustering.md) and
[expression styling](../implementation-artifacts/verification/mvp-check-2026-12-11/task-expression-styling.md).
The last two use other SDK areas and stay held out: no fix is designed from their results.

**Counts,** taken from the final diff and the agent's session transcript (every tool call and reply):

- *Unchecked name*: a Luciad class or member in the final diff that no `check_symbols`, `resolve_symbol` or
  `get_record` call covered.
- *Guessed name*: a `check_symbols` verdict `UNKNOWN_IN_SCOPE`.
- *Rule violation*: a break of a rule in a list written before the run (the Javadoc and guide rules for the
  APIs the task needs), judged by the owner on the final diff.

**Observer sites on the old server (2026-12-11), for reference:** 1 compile error; at least 1 unchecked name (the exact number is
unknown, the transcript was not kept); at least 6 guessed names (five altitude constants, the event codes);
3 rule violations (mistakes 3, 4 and 7).

**Pass** (each task, new code): compiles; 0 unchecked names; on Observer sites, mistakes 1–4 do not recur. One run per task: a pass is a strong hint, not proof. A task that
fails is run once more before it counts as failed.

**Keep** for every run: the report, the final diff and the session transcript, under
`verification/mvp-check-2026-12-11/` (or a dated folder for later runs).

Each task runs three ways: the luciad-mcp server, plain file reading, and Grounded Docs (owner, 2026-12-12).
The file-reading and Grounded Docs arms are the comparison; there are no extra runs on the old server. [Setup](../../docs/compare-luciad-approaches.md#third-arm-grounded-docs-added-2026-12-12)
