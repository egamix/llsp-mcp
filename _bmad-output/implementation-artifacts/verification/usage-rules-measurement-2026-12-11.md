# Usage rules in the Javadoc: measurement (2026-12-11)

Question: the MVP agent broke rules the code has to follow (take the model write lock, fire events after the
lock is released, lock model objects before changing them). Can the server hand such rules to the agent
together with the APIs it uses, without flooding it?

Answer: yes for two of the three rule mistakes, at about 50 sentences for the task; about 42% of the sentences
are noise. Corrections from the 2026-12-14 plan review are at the end.

Source: build b-832fc279 catalog (a copy), 117,412 Javadoc API records. A "rule sentence" is a sentence of the
record's Javadoc text that contains one of these phrases (must, must not, never, should always, only be called, have to,
needs to be, not thread-safe, event dispatch thread, write/read lock).

## 1. How common

| Kind | Records with a rule sentence |
|---|---|
| Type | 855 of 7,432 (11.5%) |
| Method | 5,305 of 72,939 (7.3%) |
| Constructor | 460 of 8,878 (5.2%) |
| Field / constant | 112 of 28,763 (0.4%) |

9,213 sentences in all; 1,086 are parameter-value notes (null, range). Per record: median 1, 90th percentile 2,
max 14. The rules are rare and short per API.

## 2. How many are real rules (random sample of 40, parameter notes excluded)

- 17 caller rules (what calling code must do), e.g. "this method should only be called once for a resource",
  "for read-write access, external locking must be used".
- 6 implementer rules (apply only when implementing or overriding).
- 17 descriptions that happen to use "must" (return values, behaviour).

About 58% useful, 42% noise.

## 3. Would the MVP agent have seen the rules it broke?

For the 167 names the agent checked or imported, counting the rule sentences of the member and of its owning type:

- 50 distinct sentences for the whole task; per name median 0, 90th percentile 2, max 8; 104 names have none.
- About 26 of the 50 are useful rules.
- Present: "When you do changes to the model or one of its elements, you must take a write lock" and "You have to
  flush the events through fireCollectedModelChanges() outside the write lock" (`ILcdModel`, mistake 3);
  "For read-write access, external locking must be used" (`TLcdLonLatHeightPoint`, mistake 4); "all changes to
  the LOS manager must originate from the Event Dispatch Thread" (`TLcyLOSManager`).
- Not present: a rule that `unplugFrom` must undo what `plugInto` registered (mistake 7).

The agent never saw these: they are in the type's class description, and it never fetched `ILcdModel` or
`TLcdLonLatHeightPoint`. `check_symbols` returned only verdicts for their members.

## 4. Linked explanations are too broad for this

The same 167 names have 207 approved explanations linked through `EXPLAINS_API` (per name median 5, max 109).
Those links mean "this concept mentions this API", not "this API requires this". Not usable as a checklist.

## Conclusion

Handing over the type's and member's own Javadoc rule sentences with the names the agent uses is small
(about 50 sentences for a 547-line add-on) and would have covered two of the three rule mistakes. About half
of them are noise (see the corrections below). Explanations should not be
used for this. Nothing here is specific to this task: it is the Javadoc's own wording, for any API.

The scripts ran against a copy of the catalog in a scratch folder. Neither the scripts nor the copy is kept.

## Corrections (plan review, 2026-12-14)

- "Not present" for mistake 7 is wrong. `ALcyAddOn#unplugFrom` says "It removes the functionality previously
  added to the Lucy backend." The rule is stated, in wording the pattern does not match.
- The pattern also misses `ILcdModel#FIRE_NOW` ("Don't use this event mode"), a constant the agent used, and
  `writeLock(Object)` written without a space.
- The `ILcdModel` rules were found because the agent happened to check `ILcdModel` members. For a member
  declared in a concrete class, such as `TLcdVectorModel#addElement`, they are not returned: rules come only from
  the member and its declaring type.
- "Dropping parameter-value notes and tagging implementer rules removes most of the noise" does not hold: the
  17 of 40 noise sentences were descriptions that happen to use "must", which neither filter removes. The 40 sample
  is small and the method for "26 of 50 useful" was not written down.
- The cap of 8 per name equals this task's maximum.

These are planned in [the fixes plan](../../planning-artifacts/mvp-check-2026-12-11-fixes.md#before-the-re-run),
items 2–4. Commit the scripts with the next measurement.

## Re-measured after the review fixes (2026-12-14)

Code: branch `feature/5-10-usage-rules-review-fixes`, served on port 8767 against a copy of the live index (build
b-832fc279). Changes: an imperative "do not" / "don't" (start of a sentence or clause), lock method names such as
`writeLock`, null notes dropped only with a parameter name or value word, class rules also from the named type and
up to 10 nearest SDK supertypes, rules for callers before rules for implementers. Script:
[`tools/usage-rules/check_rules.py`](../../../tools/usage-rules/check_rules.py), one name per call.

**Cap.** 1,200 random API names (seeds 20261214 and 7): 346 have at least one rule; per name median 0, 90th
percentile 2, max 8. The cap of 8 cut 31 names (2.6% of all, 9% of those with rules). The cap stays at 8.

**Noise.** 200 distinct sentences drawn at random from those runs, classified by hand
([labels](usage-rules-sample-2026-12-14.jsonl)): **caller** = something calling or configuring code must do,
avoid or provide (including input constraints and threading); **implementer** = applies only to code that
implements, overrides or extends the API; **noise** = describes behavior, or uses the wording without asking
anything of the caller.

| | 2026-12-11 (40) | 2026-12-14 (200) |
|---|---|---|
| Caller rules | 17 (42%) | 109 (55%) |
| Implementer rules | 6 (15%) | 26 (13%) |
| Noise | 17 (42%) | 65 (33%) |

`forImplementers` marks 7 of the 26 implementer rules and 4 sentences that are not implementer rules, so most
implementer rules arrive unmarked. Noise is still a third: mostly "needs to be" and "must" in descriptions of
behavior ("the area that needs to be printed"). No further filter is added now; the re-run shows whether the
noise matters to an agent.

**MVP names.** `ILcdModel#FIRE_NOW` now returns "Don't use this event mode always use FIRE_LATER or NO_EVENT."
`TLcdVectorModel#addElement(Object,int)`, declared in the concrete class, now returns the `ILcdModel` rules,
including "You have to flush the events through fireCollectedModelChanges() outside the write lock." (with the
`ALcdModel` implementer sentence moved after them). `ALcyAddOn#unplugFrom` still returns no rule of its own: "It
removes the functionality previously added" has no rule wording.

**Cost.** Two calls of 50 random names: 419 and 405 work units (default limit 5000), 0.9 s each, against 150
work units and 0.2 s on the live server, which returns no rules (its container predates 5.10).
