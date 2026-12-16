# Open problem: check_symbols returns usage rules that do not apply to the checked name (2026-12-16)

**Left for a stronger model** (owner, 2026-12-16): Claude Opus 5.5 sessions tried this three times and failed. Do not
start it in an ordinary session; take it only when the owner asks for it by name, or when you are a newer model and
the owner agrees. Written for that agent. It states the problem, the evidence, what was tried and why it
failed, and how to measure a fix. It does not prescribe a solution. Three build attempts on 2026-12-16 produced
nothing to merge; read the "Lessons" section before starting.

## The problem

`check_symbols` returns Javadoc "usage rules" for each confirmed name, so agents follow the SDK's rules (for example
`ILcdModel`'s read and write locks). Many of the returned sentences have nothing to do with the checked name:

| Checked name | Rule returned | Where the sentence comes from |
|---|---|---|
| `ALcyAddOn#unplugFrom(ILcyLucyEnv)` | "The default frontend uses the TLcyXMLAddOnLoader, which reads an XML file to determine which addons need to be loaded …" | `ALcyAddOn` class description |
| `ILspView#getXYZWorldReference()` | "This means a layernode must not be inserted into one of the layernodes contained in his subtree." | `ILcdTreeLayered` class description (supertype) |
| `TLcdGXYLonLatHeightBufferPainter#POLYGON` (a constant) | six rules on how to write `paint` | `ILcdGXYPainter` class description |

On 150 random API names (seed 7) on the live server, 61 of 71 distinct rule sentences came from class descriptions,
10 from the name's own Javadoc.

**Open question first: does it matter?** No test run so far has shown a wrong rule causing a mistake. The cost seen
is noise (agents read unrelated sentences) and bytes. A fix must be worth its cost; measure that before building.

## How rules are chosen today (master)

- `MemberFacts.rules` (`app/mcp/.../MemberFacts.java`): a sentence is a rule when it matches the wording pattern
  `RULE` ("must", "never", "has to", "need(s) to be", "not thread-safe", lock names, …) or an imperative "do not".
- `ReadTools.usageRules` (`app/mcp/.../ReadTools.java`): a member gets its own rule sentences, plus every rule
  sentence of the class descriptions of the input-named type (when inherited), the declaring type and up to 10 SDK
  supertypes; at most 8 per name; a sentence is not repeated within one call.

So there are two sources of noise: sentences that only look like rules (wording), and class rules attached to every
member (scope).

## What was tried and failed (code on branch `5-10-usage-rule-scope`, not merged; spec and results on `master`)

| Attempt | Design | Result |
|---|---|---|
| 1 | Filter per member: own rules, the declaring type's class rules, and supertype sentences that name the member; drop "need(s) to be" | 43 `ILcdModel` lock-rule sentences missing in 9 of 67 replayed requests (constructors of model classes, `TLcdVectorModel#size()`, `ALcdModel#setModelDescriptor`). Patching the filter for those cases was overfitting. |
| 2 | Label instead of filter: `usageRules` holds only the record's own rules; each verdict lists `ruleClasses`; `data.classRules` gives each class's rules once per response; drop "need(s) to be" | Nothing lost except "need to be" sentences, but those included real rules ("When a map is removed, it needs to be removed from the TLcyGenericMapManager."). `check_symbols` +5.9% bytes. |
| 2b | Attempt 2 with the wording as on master | Nothing lost (0 of 798 request/sentence pairs). `check_symbols` +11.0% bytes (529,435 to 587,417). The `TLcyXMLAddOnLoader` sentence still reaches `unplugFrom`, now as an `ALcyAddOn` class rule. Dropped. |

Spec with all three attempts: [`spec-5-10-usage-rule-scope.md`](../implementation-artifacts/spec-5-10-usage-rule-scope.md).
Results: [`verification/5-10-usage-rule-scope.md`](../implementation-artifacts/verification/5-10-usage-rule-scope.md) and the folder
`verification/5-10-usage-rule-scope/` (recorded answers of every attempt). The attempts' code is only on the branch:
attempt 1 `e865c02`, attempt 2 `cc8273e`, attempt 2b `a324bb5`.

What this rules out: filtering class rules per member by structure (it either loses needed rules or needs per-case
patches); labelling them per class in the response (correct but larger, and wording false positives still reach the
agent); changing the wording pattern from a small sample.

## Lessons (owner, 2026-12-16)

- Do not tune a matching rule or filter to a few examples or to the cases a check failed on. Measure any rule change
  on the full set and list what it removes, not only what it fixes.
- Do not call something a bug and spec a fix before showing it costs something (a wrong agent decision, or bytes that
  matter).
- The reported sentences are one symptom; the wording pattern decides what counts as a rule at all.

## Not yet tried

Ideas only, none decided. Each needs a measurement on the full catalog, not a sample.

- **Better rule detection** instead of a wording pattern: classify every sentence once at ingest (a model or a
  trained classifier), stored with the record; measure precision and recall on a judged sample drawn from the whole
  catalog.
- **Rules stored as records**: the project's approved explanations (3.9/3.3) already carry checked practices; area
  rules could come from there instead of raw Javadoc sentences.
- **Fewer, ranked rules**: return the top few class rules by a relevance score against the name and its signature,
  with a way to fetch the rest.
- **Leave it**: if no agent run shows harm, the current behaviour may be acceptable.

## How to measure a fix

- **Nothing lost:** the 67 recorded `check_symbols` requests (re-run of 2026-12-14 luciad-mcp arm, re-runs (b) and (c),
  three Haiku runs), replayed on old and new code on the same index; every rule sentence the old code returns in a
  response must be in the new one. Script and recorded answers: `tools/usage-rules/compare_rules.py`,
  `verification/5-10-usage-rule-scope/rules-old.json`.
- **The needed rules:** R1-R5 in `verification/rerun-2026-12-14/rules.md` (the `ILcdModel` lock rules) must still arrive.
- **Noise:** the 150-name sample (seed 7, `tools/usage-rules/check_rules.py sample`), judged sentence by sentence
  (applies to the name / does not), before and after.
- **Size:** `check_symbols` bytes on the 67 requests, old against new.
- **Benefit:** an agent run where the change avoids a mistake or saves context, compared with master.
