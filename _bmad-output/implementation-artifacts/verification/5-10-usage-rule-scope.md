# 5.10 usage rule scope: verification (2026-12-16)

**Result: failed. Acceptance 1 is missed, so the build stops. Nothing is merged.** Items 2-4 are measured below.

Old code: `b39a74d` (master). New code: `e865c02` (branch `5-10-usage-rule-scope`). Same index
(`D:/tmp/5-9-c/index-root`, port 8767), read-tools/5. The live server on 8766 was not used. The old-code sample
gives the same figures as the spec's live sample (41 of 150 names with rules, 71 distinct sentences).

Raw files in `5-10-usage-rule-scope/`: `rules-old.json`, `rules-new.json` (every verdict's rules),
`rules-sample-old.jsonl`, `rules-sample-new.jsonl`, `compare.txt` (full output). Rerun:
`tools/usage-rules/compare_rules.py`.

Tests: `app/gradlew -p app test` passes (711 tests, 0 failures, 9 skipped).

## 1. Needed rules still arrive: FAILED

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

## 2. Sentences that leave a member verdict (owner judges)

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

## 3. Reported cases: passed

| Name | Old | New |
|---|---|---|
| `ALcyAddOn#unplugFrom(ILcyLucyEnv)` | 1 rule (`TLcyXMLAddOnLoader`) | none |
| `ILspView#getXYZWorldReference()` | 1 rule (layer node) | none |
| `ILcdModel#addModelListener`, `#fireCollectedModelChanges` | 5 lock rules | the same 5 |
| `ILcd2DBoundsIndexedModel#addModelListener` (inherited from `ILcdModel`) | 5 lock rules | the same 5 |

## 4. Size on the 67 replayed requests

| | Old | New |
|---|---:|---:|
| Member verdicts | 1,016 | 1,016 |
| Rules per member verdict, median / p90 | 0 / 1 | 0 / 1 |
| Rules on member verdicts, total | 572 | 403 |
| Rules on type verdicts (334), total | 226 | 202 |
| `check_symbols` bytes | 529,435 | 494,231 (6.6% smaller) |

One recorded request (57 names) is refused by both builds (50 allowed). 44 exact names have no rules computed
within the request budget in both builds.
