# 5.10 usage rule scope: verification (2026-12-16)

Three measured builds, none passes all five: [attempt 2b](#attempt-2b-2026-12-16-attempt-2-with-needs-to-be-kept), the current code, is at the end.

## Attempt 1 (2026-12-16): class rules filtered per member

**Result: failed. Acceptance 1 is missed, so the build stops. Nothing is merged.** Items 2-4 are measured below.

Old code: `b39a74d` (master). New code: `e865c02` (branch `5-10-usage-rule-scope`). Same index
(`D:/tmp/5-9-c/index-root`, port 8767), read-tools/5. The live server on 8766 was not used. The old-code sample
gives the same figures as the spec's live sample (41 of 150 names with rules, 71 distinct sentences).

Raw files in `5-10-usage-rule-scope/`: `rules-old.json`, `rules-new.json` (every verdict's rules),
`rules-sample-old.jsonl`, `rules-sample-new.jsonl`, `compare.txt` (full output). Rerun:
`tools/usage-rules/compare_rules.py` as of commit `619e153`.

Tests: `app/gradlew -p app test` passes (711 tests, 0 failures, 9 skipped).

### 1. Needed rules still arrive: FAILED

67 recorded `check_symbols` requests (re-run of 2026-12-14 luciad-mcp arm 19, re-run (b) 13, re-run (c) 10, Haiku
2026-12-14 10, Haiku 2026-12-15 11, Haiku 2026-12-16 4; the spec says two Haiku runs, all three recorded ones are
replayed). Target: zero missing. **43 sentence occurrences missing, in 9 requests.** All are `ILcdModel` class
description sentences (R1-R5). The `FIRE_NOW`, `FIRE_LATER` and `TLcdLonLatHeightPoint` sentences are all there.

| Requests | Old answer carried the sentences on | Missing |
|---|---|---:|
| 18, 21, 36, 64 | constructors of `TLcdVectorModel` and `TLcd2DBoundsIndexedModel` | 18 |
| 54, 55, 65 | `ALcdModel#setModelDescriptor` | 15 |
| 57, 60 | `TLcdVectorModel#size()` | 10 |

Cause: these members are declared in a class that implements `ILcdModel`, not in `ILcdModel`, and the sentences do
not name them. The spec's rule drops them; the code does what the spec says. The spec expected members "declared in
`ILcdModel`" to cover code that uses a model without importing the interface; constructors and members declared
in implementing classes are not covered. None of the 9 requests checks the `ILcdModel` or model class name itself.

In each of the six sessions every one of these sentences still arrives on some other request of the same session.
That is weaker than the acceptance, which is per request.

### 2. Sentences that leave a member verdict (owner judges)

138 member names of the 150, each checked alone and after its class name. With at least one rule when checked
alone: 40 old, 20 new. (name, sentence) pairs that left a member verdict: 111; still on the class verdict 73,
**dropped 38 (14 distinct sentences)**. Nothing gained. `compare.txt` lists the pairs still on the class verdict.

The first eight sentences below are painter class rules. In the class + member call the class verdict holds only
the first 8, and the old code put the rest on the member. The new code returns them nowhere in that call.

Dropped from member verdicts:

- "A good understanding of the difference between model coordinates/space, world coordinates/space and view coordinates/space is recommended to fully understand the requirements a painter implementation must meet." — `TLcdGXYLonLatHeightBufferPainter#POLYGON`, `TLcdSLDFeatureTypeStylePainter#getLabelCursor()`, `TLcdGXYLonLatHeightBufferPainter#setDrawAxisPoints()`, `TLcdMultilevelRasterPainter#setStopScale()`
- "Note that these constants must not be confused with the ILcdGXYLayer constants which govern the representation of all objects in its model." — `TLcdGXYLonLatHeightBufferPainter#POLYGON`, `TLcdSLDFeatureTypeStylePainter#getLabelCursor()`, `TLcdGXYLonLatHeightBufferPainter#setDrawAxisPoints()`, `TLcdMultilevelRasterPainter#setStopScale()`
- "Only one of these constants must appear in the mode." — `TLcdGXYLonLatHeightBufferPainter#POLYGON`, `TLcdSLDFeatureTypeStylePainter#getLabelCursor()`, `TLcdGXYLonLatHeightBufferPainter#setDrawAxisPoints()`, `TLcdMultilevelRasterPainter#setStopScale()`
- "Since painters are stateful with regard to the object they are painting, their state has to be updated by the painter provider before it is returned to the layer that will use the painter to put a representation of the object on a view." — `TLcdGXYLonLatHeightBufferPainter#POLYGON`, `TLcdSLDFeatureTypeStylePainter#getLabelCursor()`, `TLcdGXYLonLatHeightBufferPainter#setDrawAxisPoints()`, `TLcdMultilevelRasterPainter#setStopScale()`
- "The object to paint is passed in the method setObject, which must be called before any of the above methods is called for that object." — `TLcdGXYLonLatHeightBufferPainter#POLYGON`, `TLcdSLDFeatureTypeStylePainter#getLabelCursor()`, `TLcdGXYLonLatHeightBufferPainter#setDrawAxisPoints()`, `TLcdMultilevelRasterPainter#setStopScale()`
- "This enables subsequent calling of multiple methods, while pre-processing the object only once (when the geometry of an object has to be composed based on several properties of the object, for example)." — `TLcdGXYLonLatHeightBufferPainter#POLYGON`, `TLcdSLDFeatureTypeStylePainter#getLabelCursor()`, `TLcdGXYLonLatHeightBufferPainter#setDrawAxisPoints()`, `TLcdMultilevelRasterPainter#setStopScale()`
- "This makes implementations of this interface not re-entrant and inherently not thread-safe." — `TLcdGXYLonLatHeightBufferPainter#POLYGON`, `TLcdSLDFeatureTypeStylePainter#getLabelCursor()`, `TLcdGXYLonLatHeightBufferPainter#setDrawAxisPoints()`, `TLcdMultilevelRasterPainter#setStopScale()`
- "The values are mutually exclusive: the mode must only contain one of them." — `TLcdGXYLonLatHeightBufferPainter#POLYGON`, `TLcdSLDFeatureTypeStylePainter#getLabelCursor()`, `TLcdGXYLonLatHeightBufferPainter#setDrawAxisPoints()`
- "The default frontend uses the TLcyXMLAddOnLoader, which reads an XML file to determine which addons need to be loaded and what their configuration source names are." — `TLcyLspDEMFormatAddOn#TLcyLspDEMFormatAddOn()`, `TLcyVisibilityAddOn#QUALITY_DESCRIPTIONS_KEY`
- "If items needs to be added from for example another add-on, it might be convenient to use TLcyActionBarUtil with action bar id DRAWING_TOOL_BAR_ID." — `ALcyDrawingToolBarFactory#NEW_LAYER_ACTION`
- "In other words, although the tiles on each detail level form a regular grid, not all cells in this grid need to be populated." — `ILcdEarthTileSet#produceTile()`
- "The bounds returned by the ILcdGXYLabelPainter2 need to be independent of the location of the label for this algorithm to work well." — `TLcdContinuousDeclutteringLabelPainter#isTraceOn()`
- "When the preferences need to be saved, to the workspace or to the user or system preferences of the TLcyPreferencesManager, this TLcyPreferencesTool uses its TLcyCompositePropertyConverter to convert these values to Strings." — `TLcyPreferencesTool#TLcyPreferencesTool()`
- "the current color, normal or texture coordinates) do not need to be reverted." — `TLspShapePainter#registerLayer()`

One type verdict also changed, from removing "need(s) to be" (`TLcdVPFPointListPainter`): it loses "These
properties are not taken into account when an object needs to be painted in the paint mode POINT or POLYLINE."
and the freed place goes to "The constants indicating whether the object must be painted as selected or not are:".

### 3. Reported cases: passed

| Name | Old | New |
|---|---|---|
| `ALcyAddOn#unplugFrom(ILcyLucyEnv)` | 1 rule (`TLcyXMLAddOnLoader`) | none |
| `ILspView#getXYZWorldReference()` | 1 rule (layer node) | none |
| `ILcdModel#addModelListener`, `#fireCollectedModelChanges` | 5 lock rules | the same 5 |
| `ILcd2DBoundsIndexedModel#addModelListener` (inherited from `ILcdModel`) | 5 lock rules | the same 5 |

### 4. Size on the 67 replayed requests

| | Old | New |
|---|---:|---:|
| Member verdicts | 1,016 | 1,016 |
| Rules per member verdict, median / p90 | 0 / 1 | 0 / 1 |
| Rules on member verdicts, total | 572 | 403 |
| Rules on type verdicts (334), total | 226 | 202 |
| `check_symbols` bytes | 529,435 | 494,231 (6.6% smaller) |

One recorded request (57 names) is refused by both builds (50 allowed). 44 exact names have no rules computed
within the request budget in both builds.

## Attempt 2 (2026-12-16): class rules labelled, not filtered

**Result: failed. Acceptance 3 is missed (`check_symbols` bytes up 5.9%), so the build stops. Nothing is merged.**
Acceptance 1, 2 and 4 pass; 5 is measured.

Old code: `b39a74d` (the answers recorded for attempt 1, `rules-old.json`). New code: `cc8273e`. Same index, same 67
requests and 150-name sample as attempt 1. Raw files: `rules-attempt2.json`, `rules-sample-attempt2.jsonl`,
`compare-attempt2.txt`. Rerun: `tools/usage-rules/compare_rules.py`. Tests: `app/gradlew -p app test
checkDependencyDirection` passes (711 tests, 0 failures, 9 skipped). The contract example validates against the
schema. `tools/contracts/verify_contracts.py` was not run (needs the Python `jsonschema` package, not installed).

A verdict's `usageRules` holds only the record's own Javadoc rules; `ruleClasses` names the classes whose class rules
apply; `data.classRules` lists each once. The attempt 1 filter is removed. A class rule carries no record ID now (the
spec lists `text` and `forImplementers`); the class is named.

### 1. Nothing lost per request: passed

798 (request, sentence) pairs in the old answers. Missing for another reason than the removed wording: **0**. Lost
because they matched only through "need(s) to be": 11 sentences, 77 occurrences:

- (32 requests) "The default frontend uses the TLcyXMLAddOnLoader, which reads an XML file to determine which addons need to be loaded and what their configuration source names are."
- (24 requests) "Implementations need to be a subclass of java.awt.Container (or one of its subclasses, e.g. JPanel) because a map needs to be displayed to a user."
- (8 requests) "Exporting a model however can be done to a different place and can involve a conversion from the model's contents if it is exported to another format than the one it originated from (for example, a model decoded from a SHP file will need to be converted when exported by a GML encoder)."
- (3 requests) "Whenever file/directory names need to be encoded/decoded by any ALcyWorkspaceCodecDelegate or ALcyWorkspaceObjectCodec, it is advised to use encodePath(String) and decodePath(String)."
- (2 requests) "For example, for "Undo {0}" it needs to be able to translate "Undo {0}" itself and "Create object", but not "Undo Create object"."
- (2 requests) "If references need to be stored to an object, an ALcyWorkspaceObjectCodec for that type of object is required."
- (2 requests) "The ILcdStringTranslator needs to be able to translate what is passed in {0}, but not the entire formatted String."
- (1 request) "In order to be able to create cyclic dependencies between data models, multiple data models need to be created at the same time."
- (1 request) "The layer determines asynchronously what objects need to be painted."
- (1 request) "When a map is removed, it needs to be removed from the TLcyGenericMapManager."
- (1 request) "Whenever a new ILcyGenericMapComponent is created, it needs to be added to the TLcyGenericMapManager."

### 2. Reported cases: passed

In 360 answers (replay, sample, cases) neither the `TLcyXMLAddOnLoader` sentence nor the layer-node sentence is in a
member's `usageRules`. The `TLcyXMLAddOnLoader` sentence is nowhere (it matched only through "need(s) to be"). The
layer-node sentence is only under `ILcdTreeLayered` in `classRules`; `ILspView#getXYZWorldReference()` lists that
class in `ruleClasses`. `ILcdModel#addElement` and `#addModelListener` (also through
`ILcd2DBoundsIndexedModel`) point to the 5 `ILcdModel` lock rules.

### 3. Not larger: FAILED

`check_symbols` bytes on the 67 requests: **old 529,435, new 560,597 (+5.9%)**. Larger in all six sessions
(+4.1% to +8.2%).

| Rule fields in the answers, bytes | Old | New |
|---|---:|---:|
| `usageRules` | 117,507 | 29,973 |
| `classRules` | — | 87,406 |
| `ruleClasses` (668 class names, without the field name) | — | 27,526 |

`usageRules` and `classRules` together are about the same size as the old `usageRules` (117,379 against 117,507
bytes): the removed "need to be" sentences offset the class names, repeats and newly returned sentences in
`classRules`. The growth is the class
names in `ruleClasses`, repeated on every verdict that has them.

Estimate from the recorded answers, not built: 478 verdicts have `ruleClasses`. Giving positions in a list instead
of names would be about 534,908 bytes, still 1.0% over; no `ruleClasses` field at all would be 525,901.

### 4. Sample: passed

Sentences lost for a name (alone or after its class name): only "need(s) to be" ones, 9 sentences:

- "The default frontend uses the TLcyXMLAddOnLoader, which reads an XML file to determine which addons need to be loaded and what their configuration source names are." — `TLcyLspDEMFormatAddOn#TLcyLspDEMFormatAddOn()`, `TLcyVisibilityAddOn#QUALITY_DESCRIPTIONS_KEY`
- "If items needs to be added from for example another add-on, it might be convenient to use TLcyActionBarUtil with action bar id DRAWING_TOOL_BAR_ID." — `ALcyDrawingToolBarFactory#NEW_LAYER_ACTION`
- "In other words, although the tiles on each detail level form a regular grid, not all cells in this grid need to be populated." — `ILcdEarthTileSet#produceTile()`
- "The bounds returned by the ILcdGXYLabelPainter2 need to be independent of the location of the label for this algorithm to work well." — `TLcdContinuousDeclutteringLabelPainter#isTraceOn()`
- "When the preferences need to be saved, to the workspace or to the user or system preferences of the TLcyPreferencesManager, this TLcyPreferencesTool uses its TLcyCompositePropertyConverter to convert these values to Strings." — `TLcyPreferencesTool#TLcyPreferencesTool()`
- "the current color, normal or texture coordinates) do not need to be reverted." — `TLspShapePainter#registerLayer()`
- "These cached values need to be recomputed whenever the fields that were used to compute the value have changed." — `TLcdGML32MultiPoint#addShapes()`
- "These properties are not taken into account when an object needs to be painted in the paint mode POINT or POLYLINE." — `TLcdVPFPointListPainter`
- "When an object (parent) is composited of multiple other objects (children) which are mutable themselves, and the parent object cannot register itself as a listener to its children, the parent object won't have a mechanism to know when its cached values need to be invalidated." — `TLcdGML32MultiPoint#addShapes()`

### 5. Cap of 30 per class

Largest class: 14 rule sentences (`ILcdGXYPainter`), then 7 (`TLcdLockUtil`) and 6. No class of the whole catalog
is over 30 (7,432 types, 704 with rules), so nothing is truncated. The answers list 69 classes.

## Attempt 2b (2026-12-16): attempt 2 with "need(s) to be" kept

Owner, 2026-12-16: the removal dropped real rules; `MemberFacts.RULE` is as on `master` again. Nothing else in the
design changed. The CHANGELOG line about the wording is removed.

**Result: acceptance 1, 2, 4 and 5 pass; acceptance 3 is still missed (`check_symbols` bytes up 11.0%). Nothing is
merged.** The size is the owner's open question.

Old code: `b39a74d` (same recorded answers, `rules-old.json`). New code: `a324bb5`. Same index, requests and sample.
Raw files: `rules-attempt2b.json`, `rules-sample-attempt2b.jsonl`, `compare-attempt2b.txt`. Tests: `app/gradlew -p app
test checkDependencyDirection` passes (710 tests, 0 failures, 9 skipped; the "need to be" test is removed).

| Acceptance | Result |
|---|---|
| 1. Nothing lost per request | Passed: 0 of 798 (request, sentence) pairs missing. |
| 2. Reported cases | Passed as written: neither sentence is in a member's `usageRules` (360 answers). |
| 3. Not larger | **Failed: old 529,435, new 587,417 bytes (+11.0%).** Larger in all six sessions (+9.4% to +13.6%). |
| 4. 150-name sample | Passed: no sentence lost. |
| 5. Cap of 30 | Largest class 14 rule sentences; none over 30 (7,432 types, 786 with rules). 77 classes listed in the answers. |

**The `TLcyXMLAddOnLoader` sentence is back in the answer for `ALcyAddOn#unplugFrom`.** It is a "need to be" sentence of
the `ALcyAddOn` class description. It is now under `ALcyAddOn` in `classRules`, not on the member, and `unplugFrom`
lists that class in `ruleClasses`, so an agent that follows the guidance still reads it for that name.

Size, against attempt 2:

| Rule fields in the answers, bytes | Old | New |
|---|---:|---:|
| `usageRules` | 117,507 | 32,847 |
| `classRules` | — | 102,394 |
| `ruleClasses` (836 class names, without the field name) | — | 33,920 |

Both parts grow. `usageRules` and `classRules` together are 135,241 bytes against 117,507. The sentence text in them
grows from 89,594 to 100,149 bytes: the same sentence under two classes (90 times, 4,770 bytes), the same sentence in
`usageRules` and in `classRules` (35 times, 3,776 bytes; the spec keeps both), and 20 (request, sentence) pairs the
old code's 8-per-name cap never returned (2,009 bytes). The rest is the class names and structure in `classRules`.
`ruleClasses` adds 33,920 bytes on
634 verdicts. Estimates from the recorded answers, not built: positions instead of names about 555,856 bytes (+5.0%);
no `ruleClasses` field at all 543,987 (+2.8%). Neither would pass acceptance 3.
