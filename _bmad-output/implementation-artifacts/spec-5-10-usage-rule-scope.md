---
title: '5.10: usage rules only where they apply'
type: 'bugfix'
created: '2026-12-16'
status: dropped
baseline_commit: 'b39a74d'
context: ['{project-root}/_bmad-output/implementation-artifacts/verification/rerun-2026-12-14/rules.md', '{project-root}/_bmad-output/implementation-artifacts/verification/5-10-7-3.md', '{project-root}/_bmad-output/planning-artifacts/response-cost-findings-2026-12-14.md']
---

# 5.10: usage rules only where they apply

Branch `5-10-usage-rule-scope`. Attempt 2 built (2026-12-16), not merged: acceptance 3 failed (`check_symbols` bytes
+5.9% on the 67 requests); 1, 2 and 4 passed. Results: `verification/5-10-usage-rule-scope.md`. Waits for the owner.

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

## Dropped (owner, 2026-12-16)

Three attempts, none merged. Attempt 2b loses no rule but makes `check_symbols` 11% larger, and the `TLcyXMLAddOnLoader`
sentence still reaches `unplugFrom` as an `ALcyAddOn` class rule. No test run has shown a wrong rule causing a
mistake. Left for a later agent: [problem statement](../planning-artifacts/problem-usage-rule-attribution-2026-12-16.md).

## Attempt 1 (failed, 2026-12-16)

Attempt 1 filtered class rules per member (declaring type's rules, plus supertype sentences that name the member). It
failed acceptance 1: 43 `ILcdModel` lock-rule sentences were missing in 9 of 67 replayed requests (constructors of
model classes, `TLcdVectorModel#size()`, `ALcdModel#setModelDescriptor`). Patching the filter for those cases would
fit the rule to the test. Owner, 2026-12-16: do not guess which class rules apply to a member; label them instead.
Code `e865c02`, results `619e153`, [note](verification/5-10-usage-rule-scope.md).

## Change (attempt 2): label class rules, do not filter them

| Where | What it holds |
|---|---|
| A verdict's `usageRules` | Only the rule sentences of the checked record's own Javadoc: a member's own doc; for a type name, its own class description. |
| A verdict's new `ruleClasses` | The classes whose class-description rules apply to this name, nearest first: for a member, the input-named type (when inherited), the declaring type and its nearest SDK supertypes; for a type name, its nearest SDK supertypes. The same `MAX_RULE_TYPES` (10) as today. Each entry is the class's symbol. |
| New `data.classRules` | Once per response: for each class listed in any verdict's `ruleClasses`, its rule sentences (`text`, `forImplementers`), callers' rules first. A class that has no rule sentences is not listed in `classRules` and not in `ruleClasses`. |

- **Nothing is chosen per member.** Every sentence the old code put on a verdict is in the new response, either in
  that verdict's `usageRules` or under one of its `ruleClasses` in `classRules`.
- **Once per response:** a class's rules appear once, however many names point to it. A type name that is itself
  listed as another name's rule class gives its sentences in its own `usageRules` and also in `classRules` (keep it
  simple; do not cross-dedupe between the two).
- **Cap per class:** at most 30 sentences per class (today's largest count is measured and reported; if any class has
  more, its entry gets `truncated: true`). The per-name cap `MAX_RULES` (8) applies to `usageRules` only.
- **Wording: unchanged.** Attempt 2 removed `needs? to be` on the strength of a 7-sentence sample; on the 67
  requests that dropped real rules ("When a map is removed, it needs to be removed from the TLcyGenericMapManager.").
  Owner, 2026-12-16: overfitting. `MemberFacts.RULE` stays as on `master`.
- **Guidance text** says to follow both: `AgentGuidance` (server instructions), `plugins/luciad/hooks/java-edit-reminder.sh`,
  `plugins/luciad/skills/luciad-sdk/SKILL.md` and `references/tools.md`: "follow the usageRules and the classRules of
  each name's ruleClasses".
- **Contract:** `check_symbols` response schema, example, `docs/contracts/CHANGELOG.md`; `CompactResponse` keeps the
  new fields (and leaves out an empty `ruleClasses` like other empty lists). Dev rule: the change goes into
  `read-tools/5`; no other version.
- Rules are computed when the server answers: no ingest, no rebuild, no new embedding.
- Reuse attempt 1's work where it fits (the wording change, tests, the measuring scripts); remove its per-member filter.

## Acceptance (all measured before merge; a miss stops the build)

Old code = `master` (`b39a74d`), new code = this branch, same index (`D:/tmp/5-9-c/index-root`, port 8767).

1. **Nothing lost per request.** On the 67 replayed `check_symbols` requests (attempt 1's set), every rule sentence the
   old code returns anywhere in a response is somewhere in the new response (`usageRules` or `classRules`). Zero
   missing.
2. **Reported cases:** neither the `TLcyXMLAddOnLoader` sentence nor the layer-node sentence is in a member's
   `usageRules`; the layer-node sentence appears only under `ILcdTreeLayered` in `classRules`.
3. **Not larger:** total `check_symbols` bytes on the 67 requests are at most the old total. Report both.
4. **Sample:** on attempt 1's 150-name sample (seed 7), list every sentence lost against the old code; the list
   must be empty.
5. Report the largest number of rule sentences of any one class, and how many classes hit the cap of 30.

## Tests

- `usageRules` holds only the record's own rules, for a member and for a type name.
- `ruleClasses` order and limit: inherited member, declared member, type name; `MAX_RULE_TYPES` respected.
- `classRules`: one entry per class per response when several names share a class; a class without rules is absent
  from both fields; the cap of 30 with `truncated`.
- `CompactResponse` and the schema with the new fields; `MvpConnectionTest.membersNearNamesAndUsageRules` and the
  5.10 tests updated.

## Not in this fix

- R6: `unplugFrom`'s own sentence "It removes the functionality previously added to the Lucy backend" has no rule
  wording, so it is not returned as a rule. Separate question.
- Other false-positive wording seen in the sample ("The default is to never drop any labels."). Not measured here.
