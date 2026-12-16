---
title: '5.10: usage rules only where they apply'
type: 'bugfix'
created: '2026-12-16'
status: blocked
baseline_commit: 'b39a74d'
context: ['{project-root}/_bmad-output/implementation-artifacts/verification/rerun-2026-12-14/rules.md', '{project-root}/_bmad-output/implementation-artifacts/verification/5-10-7-3.md', '{project-root}/_bmad-output/planning-artifacts/response-cost-findings-2026-12-14.md']
---

# 5.10: usage rules only where they apply

Branch `5-10-usage-rule-scope`. Built on the branch (2026-12-16), not merged: acceptance 1 failed (43 `ILcdModel` sentence occurrences missing in 9
of 67 replayed requests); acceptance 3 passed. Results: `verification/5-10-usage-rule-scope.md`. Waits for the owner.

## Problem

`check_symbols` returns rule sentences that have nothing to do with the checked name. Reported cases (live build
`b-032ba5ca`, 2026-12-16):

| Checked name | Rule returned | Where the sentence comes from |
|---|---|---|
| `ALcyAddOn#unplugFrom(ILcyLucyEnv)` | "The default frontend uses the TLcyXMLAddOnLoader, which reads an XML file to determine which addons need to be loaded …" | `ALcyAddOn` class description |
| `ILspView#getXYZWorldReference()` | "This means a layernode must not be inserted into one of the layernodes contained in his subtree." | `ILcdTreeLayered` class description (a supertype of `ILspView`) |

The `TLcyXMLAddOnLoader` sentence came back on 9 verdicts in re-run (c) and 7 in (b).

**Sample.** 150 random API names (seed 7, `tools/usage-rules/check_rules.py sample`) on the live server: 41 names get
rules, 71 distinct sentences. **61 of the 71 come from a class description, 10 from the name's own Javadoc.** Examples:
the constant `TLcdGXYLonLatHeightBufferPainter#POLYGON` gets six rules on how to write `paint` (from
`ILcdGXYPainter`); `TLcdKML22IconStyle#getHeading()` gets "Each key must therefore be unique." (from `ILcdCache`).
Saved: `verification/5-10-usage-rule-scope/rules-sample-live.jsonl`.

## Causes

1. **Class rules go on every member.** `ReadTools.usageRules` gives a member its own rule sentences, plus every rule
   sentence of the class description of the type the input names (when inherited), of the declaring type, and of up
   to `MAX_RULE_TYPES` (10) supertypes. Whether the sentence concerns that member is not checked.
2. **"need(s) to be" is taken as rule wording** (`MemberFacts.RULE`). In the sample, 7 sentences match only through
   it; 6 are descriptions, not rules ("which addons need to be loaded", "not all cells in this grid need to be
   populated", "When the preferences need to be saved, …"). The seventh ("The bounds returned … need to be independent
   of the location of the label for this algorithm to work well") is advice to implementers.

Some class rules matter: the `ILcdModel` lock rules (R1-R5 in `rerun-2026-12-14/rules.md`) are why rules were added
(2026-12-11 mistakes 3 and 4). The fix must keep them reaching the agent.

## Change

| Verdict for | Rules returned |
|---|---|
| A type name | Unchanged: its own class description, then its nearest SDK supertypes (`MAX_RULE_TYPES`). |
| A member | Its own Javadoc; the class description of the type that **declares** the member; and, from the class descriptions of the type the input names and of the declaring type's supertypes, only the sentences that name the member (its simple name as a whole word, case-sensitive, e.g. "The paint method must …" for `paint`). |

- A member checked through a subtype whose method is declared in `ILcdModel` keeps the `ILcdModel` lock rules
  (declaring type). This covers code that calls a method on an object whose class it never imports (a `var` or a
  return value).
- Rules from further up the hierarchy stay on the type's own verdict. The skill already checks every import.
- Remove `needs? to be` from `MemberFacts.RULE`. No other wording change.
- Ordering, the per-name cap (`MAX_RULES`), the "not repeated within a call" rule and `forImplementers` are unchanged.
- Rules are computed when the server answers: no ingest, no rebuild, no new embedding.

## Acceptance (all measured before merge; a miss stops the build)

1. **Needed rules still arrive.** Replay every recorded `check_symbols` request of the 2026-12-14 re-run (luciad-mcp
   arm), re-runs (b) and (c), and the two Haiku runs, on the live build and on the new build. For each request: every
   sentence from the R1-R5 sources (`ILcdModel` class description, `ILcdModel#FIRE_NOW`, `#FIRE_LATER`,
   `TLcdLonLatHeightPoint` "external locking") that the live build returns somewhere in the response is also somewhere
   in the new build's response. Zero missing.
2. **Nothing silently lost.** The same 150 names (seed 7), each checked together with its own class name, as the
   skill does with imports: every sentence that leaves a member verdict is listed with where it still appears (the
   class verdict) or as **dropped**. The owner judges the dropped list.
3. **The reported cases are gone.** `ALcyAddOn#unplugFrom` gets no `TLcyXMLAddOnLoader` sentence;
   `ILspView#getXYZWorldReference()` gets no layer-node sentence; a member declared in `ILcdModel` still gets the lock
   rules.
4. **Report**: rules per member verdict (median, p90) and `check_symbols` bytes on the replays, live against new.

## Tests

- `MemberFacts`: "need to be" alone is not a rule; "must" still is.
- `usageRules`, one test per table row: own Javadoc; declaring type's class rules on a member; a supertype sentence
  that names the member kept, one that does not dropped; a member checked through a subtype keeps the declaring type's
  rules; a type name keeps its supertypes' rules; a name inside a longer word (`paint` in `painted`) does not count.
- Update `MvpConnectionTest.membersNearNamesAndUsageRules` and the 5.10 tests that expect supertype rules on members.

## Not in this fix

- R6: `unplugFrom`'s own sentence "It removes the functionality previously added to the Lucy backend" has no rule
  wording, so it is not returned as a rule. Separate question.
- Other false-positive wording seen in the sample ("The default is to never drop any labels."). Not measured here.
