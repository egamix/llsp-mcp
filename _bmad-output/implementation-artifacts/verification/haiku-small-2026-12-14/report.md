# Haiku small task, `read-tools/5` (2026-12-14)

Question (owner): do the compact `/5` responses work for a weaker agent? One run of Haiku 5.5 on a smaller task:
Observer sites points 1-2 only (action bar entry that places a site with a click; sites in their own layer, one
model, names and default height), plus "remove everything on unplug" ([task](TASK.md)). Server: live image
`41438fe`, build b-032ba5ca, plugin 0.2.7. Workspace: the same Lucy base as the Observer sites runs. The `/4` arm
is on hold (owner, 2026-12-14). Transcript in `local/haiku-2026-12-14/mcp5.jsonl` (git-ignored). Agent's report:
[result-mcp5.md](result-mcp5.md); code: [run-mcp5.diff](run-mcp5.diff).

## Results

| | Haiku, small task, `/5` |
|---|---|
| Compiles (agent's run) | yes, on attempt 2 (1 error: uncaught `TLcdOutOfBoundsException`) |
| Time (agent's clock) | 396 s |
| MCP calls | 54: 20 search, 12 resolve_symbol, 10 get_record, 10 check_symbols, 2 index_status (first one failed: no `contractVersion`) |
| MCP result text | 0.38 M characters (search 226 k, get_record 73 k, check_symbols 68 k, resolve 10 k) |
| Context compactions | 1 |
| Cache-read input tokens | 9.3 M |
| Code | 2 Java files, 1 config, 1 add-on entry |

For scale: Sonnet on the full five-point task (re-run (c)) made 53 MCP calls in 742 s. Haiku made as many calls for
two points.

## Code ([rules](../rerun-2026-12-14/rules.md)), pre-check, owner to confirm

- R2/R3: `addElement(site, FIRE_LATER)` under `writeLock`, `fireCollectedModelChanges()` after the lock. Correct.
- R5: all work runs from actions and the click controller on the event thread. Correct.
- R6: `unplugFrom` removes the action from the configured action bars, removes its layers from each view, disposes
  the model and restores a pending controller. Met.
- R7: registered in `map_centric_addons.xml` with its config file. Met.
- **Point 1, not the Lucy mechanism.** It swaps the view's controller for a hand-made `TLspClickActionController`
  and restores it after one click, instead of Lucy's create-controller support (`ALcyLspCreateControllerModel`,
  `TLcyLspCreateControllerActiveSettable`), which Sonnet used. Search showed those records (rank 2 for
  `TLcyLspSetControllerActiveSettable`, rank 9 for `createMouseControllerActiveSettable`), but Haiku did not take
  them. Its first query, "create point by clicking on map with an interaction mode", returned none of them.
- **Point 2, layer not through Lucy.** It builds a `TLspShapeLayerBuilder` layer and adds it to each view by
  hand, instead of a Lucy format and layer factory. The model is created on first use, as asked.
- Action bar config: `menuBar.item = Observer sites` / `toolBar.item = Observer sites` with a null (global)
  context. The agent itself flags it could not confirm the placement.

## Citations in the agent's report

60 rows of class/member, record ID and path, checked against the live server:
- 58 distinct record IDs, all FOUND.
- **2 errors:**
  - The `ILspView` class row cites `8815f95b2fc90483`, which is the record of `ILspView#getXYZWorldReference()`
    (the next row). Wrong record.
  - `TLspTextStyle.Builder#build()` cites path `com/luciad/view/lightspeed/style/TLspTextStyle.html`; the record's
    path is `…/TLspTextStyle.Builder.html`. The path was built from the class name, not copied from the response.
- 28 of 60 rows say "not captured" for the path: those names were confirmed with `check_symbols`, whose verdicts
  carry a record ID but no path, under `/4` as under `/5`.
- Inherited members cite the declaring type's record (`ALcdModel#dispose()`, `ILcyGenericMapComponent#getMainView()`,
  `ILcdTreeLayered#removeLayer`), which is correct.

## Server findings

- The reranker stopped early on 4 of Haiku's parallel searches (11:11:07) to keep the time limit, so those
  searches got the fused order without reranking.
- `check_symbols` again returned an unrelated usage rule: for `ILspView#getXYZWorldReference()` the layer-node
  sentence "a layernode must not be inserted into one of the layernodes contained in his subtree". Same bug as the
  `TLcyXMLAddOnLoader` rule.

## Why it failed (traced through the transcript)

| # | Failing | Cause | Server or agent | General fix |
|---|---|---|---|---|
| 1 | Point 1 built with a hand-made click controller, not Lucy's create controller | Its query "create point by clicking on map with an interaction mode" returns `ELspCreationMode`, GXY input modes and viewshed factories, no Lucy record; the same query alone with reranking returns the same 10. The Lucy words find it: "Lucy create controller to create new objects on a Lightspeed map" puts `TLcyLspCreateControllerActiveSettable` first. Later results did show `ALcyLspCreateControllerModel` (query "TLcyLspCreateLayerAction") and `TLcyLspSetControllerActiveSettable` (rank 2), but Haiku had already settled on `TLspClickActionController` and did not open them. | both: a vocabulary gap in search, then the model's choice | Search: plain task words ("click to create a point") should reach the SDK's own term ("create controller"); a general fix, not a rule for this query, to be diagnosed on several such queries. Skill: in Lucy, look for the Lucy class that does the job before using the base Lightspeed API. |
| 2 | Five records lost, among them the action bar explanation | Its first `get_record` (5 records with content: the HeightProviderAddon sample, the action bar tutorial and explanation, the add-ons explanation) was 61.9 KB and spilled to a file. Its script to read the file failed, and it moved on without the content. | server size | Part B cuts of the response spec; and a default response size for `/5` below the client's spill limit (36-50 KB), paging the rest with the existing continuation. |
| 3 | Action bar config not confirmed (`menuBar.item = Observer sites`, global context) | Follows from 2: the configured-action-bar tutorial and explanation were in the lost result. | follows from 2 | as 2 |
| 4 | Layer built by hand, not through a Lucy format | No query asked how Lucy adds a layer for new data; "add a layer to the Lightspeed map component" returned map add-ons and grids. | agent, partly search | as 1 |
| 5 | Compile error: uncaught `TLcdOutOfBoundsException` | `check_symbols` said `worldPoint2modelSFCT` is EXACT but verdicts do not list checked exceptions; the agent fetched the record only after javac failed. | server | `check_symbols` verdicts list a member's declared checked exceptions (a few names, from the Javadoc `throws`). |
| 6 | Two wrong citations | At the end it rebuilt the ID-to-path table by grepping its own transcript (12 Grep and PowerShell calls): verdicts carry `selectedRecordId` but no path, so it matched IDs and paths by regex and mixed up one class and member, and built one nested-class path from the name. | server shape + agent | `check_symbols` verdicts carry the record's path (one short string). Keep paths explicit in `/5`; do not leave paths to be rebuilt (cut 9 of the findings). |
| 7 | First `index_status` failed | Called without `contractVersion`; the server answers missing versions as `read-tools/2` and rejected it. | server | Treat a missing `contractVersion` as the newest version. |
| 8 | 12 `resolve_symbol` calls, 54 MCP calls for 2 points | Haiku guessed packages (`com.luciad.util.TLcdLockUtil`, `ILcyUserInterfaceManager`, `layer.TLspShapeLayerBuilder`) and resolved them one by one; `check_symbols` caught every wrong guess. | agent | none needed; the checks worked |
| 9 | Unrelated usage rule on `ILspView#getXYZWorldReference()` | Known bug, same as the `TLcyXMLAddOnLoader` rule. | server | separate fix |

**Row 1, diagnosed further (owner asked whether the vocabulary gap was not already addressed).** It mostly is:
vector search, the explanations and the reranker bring Lightspeed's creation guide (`customcreate_edit.html`,
`TLspCreateController`) into the top 3 for 5 of 6 plain phrasings tried ("let the user draw a new point on the
map", "user clicks on the map and a new object is created there", …). Haiku's own wording put
`ELspCreationMode#CLICK` first, which is in the same creation area. The step from Lightspeed's create controller to Lucy's is also served: `get_relationships` on
`ALspCreateControllerModel` returns `DIRECT_SUBCLASS` → `ALcyLspCreateControllerModel`, and a search hit on
`ALspCreateControllerModel` lists it as a linked `EXTENDS_CLASS` record. (A first check said this edge was missing;
that was a bug in the check script, which read the wrong end of the edge.) Haiku never reached
`ALspCreateControllerModel`: it went from `ELspCreationMode` to click controllers. Later results did show the Lucy
classes (`ALcyLspCreateControllerModel` members, `TLcyLspSetControllerActiveSettable` at rank 2), and it did not open
them. So row 1 is mainly the model's choice, with one weak query; no server fix is identified.

**Search failure on row 1, diagnosed (2026-12-14).** Plain task wording never reaches Lucy's create-controller
classes: across 5 plain phrasings, `ALcyLspCreateControllerModel` and `TLcyLspCreateControllerActiveSettable` are not
in the top 100 (hybrid) on any of them. Without "Lucy" in the query, Lightspeed's creation records win; with "Lucy",
general Lucy documents win (training notes, user guide, map and drawing add-ons), and the best Lucy hit is the
editable-format explanation at rank 5-32.

Cause: the Lucy classes describe themselves only relative to their parent, so their records hold none of the task
words. `ALcyLspCreateControllerModel`: "Extension of ALspCreateControllerModel which has a currentLayer property."
`TLcyLspCreateControllerActiveSettable`: "An extension of TLcyLspSetControllerActiveSettable for new controllers."
The task words ("interactively creates new objects and inserts them into a layer") are only on the parent
`TLspCreateController` / `ALspCreateControllerModel`.

This is general, not Lucy-specific: in random samples, 3 of the 15 Lucy-over-Lightspeed subclasses and 15 of 60
other subclasses open with a sentence defined by the parent ("An implementation of …", "An X which …").

Candidate fix (untested): when a type's first sentence is defined by its parent, add the parent's first sentence to
that type's search text (keyword and vector), not to the response. Prior art: Javadoc `{@inheritDoc}`; document
expansion in retrieval. Needs a test build and a check on several such queries before it goes in a spec.

**Row 4 (layer built by hand), diagnosed (2026-12-14).** The Lucy way is a format: Sonnet in re-run (c) wrote an
`ALcyGeneralFormat` with a Lightspeed format add-on and called `view.addModel`, so Lucy's map made the layer. Ranks of
the Lucy format guides and tutorials (`lucy/customdata/…`) for Haiku's three layer queries and four other wordings:

| Query | First format record |
|---|---|
| Haiku: "create in-memory model and add points to a feature model layer" | none in 20 |
| Haiku: "Lucy add-on add a layer to the Lightspeed map component of the map-centric application" | 34 |
| Haiku: "Lightspeed view ILspView add model layer with point layer style and label" | 12 |
| "Lucy add-on show my own data objects as a layer on the map" | 1 |
| "Lucy show points from an in-memory model in their own layer with labels" | 1 |
| "Lucy add a new model to the map so it gets a layer" | 1 |
| "Lucy how to visualize custom domain objects on a Lightspeed map" | 17 |

Causes:
- Mainly the agent's queries. Haiku asked how to build a layer with Lightspeed words, or without "Lucy". Asked as
  "show my data in Lucy", search puts the format guide first on 3 of 4 wordings. Default page size is 10, so its
  rank-12 hit was not seen.
- It follows from row 1. Lucy's create controller needs a format (`TLcyLspCreateLayerAction(ALcyFormat, …)`, which
  was in the results of its query "TLcyLspCreateLayerAction"). Having built its own click controller, Haiku had no
  reason to look for a format.
- One weak search result: "add a layer to the Lightspeed map component" matches the words "map component" and
  "map-centric" in map add-on and front-end records; the format guides do not use those words and come at 34. This is
  the same kind of gap as row 1 (task words against the SDK's own term, here "layer" against "format"), but not the
  subclass mechanism of part C. No general fix is identified; a rule that maps "layer" to "format" would be
  topic-specific.

**The general gap (everyday words against the SDK's own term), measured (2026-12-14).** 10 topics, each with one
query in the SDK's own terms (control) and two in everyday words, against the live index. Rank of the first record
that answers it, in keyword search alone, in hybrid without the reranker (a check server on port 8767 with the same
index and no rerank model), and in the live hybrid search with the reranker:

| Keyword | Fused, no rerank | Live | Query (everyday words) |
|---|---|---|---|
| 12 | 29 | 30 | Lucy let the user click on the map to create a point |
| 3 | 10 | 8 | in Lucy the user clicks the map and a new object appears there |
| 1 | 2 | 1 | Lucy add a layer for my own data to the map |
| 10 | 33 | 33 | Lucy add-on add a layer to the Lightspeed map component |
| 1 | 1 | 1 | Lucy save my add-on's state when the user saves their session and restore it later |
| 3 | 1 | 1 | remember what the user set up in my add-on next time Lucy starts from a saved file |
| 1 | 1 | 1 | Lucy let the user change settings of my layer in a panel |
| 4 | 10 | 10 | Lucy show a properties dialog for a selected layer |
| none | 22 | 19 | make map labels not overlap each other |
| none | 5 | 4 | hide labels that collide with other labels |
| 3 | 1 | 2 | let the user measure the distance between two points on the map |
| none | 17 | 8 | show how far apart two clicked locations are |
| 3 | 1 | 2 | show a popup next to an object on the map with its details |
| none | 25 | 9 | open a small window attached to a map feature |
| none | 59 | 59 | change how an object looks when the mouse is over it |
| none | 12 | 4 | make a feature stand out on hover |
| none | 6 | 3 | show which area of the terrain can be seen from a point |
| 5 | 1 | 1 | compute what an observer on a hill can see |
| 1 | 7 | 13 | draw lines of latitude and longitude over the map |
| 1 | 2 | 3 | show a coordinate graticule on the map |

All 10 controls rank 1 live except decluttering (4). Findings:
- **Fusion buries good keyword hits.** In 5 of 20 queries keyword search alone ranks the answer 1-12 and fusion
  drops it to 7-33 (12→29, 3→10, 10→33, 4→10, 1→7). In three of them the vector list does not hold the answer at
  all (the hit is `LEXICAL` only). Reciprocal rank fusion with offset 60 (`CitedRetrieval`, `FUSION_OFFSET`) gives
  a record found by both lists at middling ranks more than a record ranked first by one list alone
  (2/(60+40) = 0.020 against 1/(60+1) = 0.016).
- **The reranker helps, and only sees the top 30.** It lifts the answer on 8 queries (17→8, 25→9, 12→4, 6→3), and
  lowers it on 3 (7→13 the worst). Answers that fusion pushed past rank 30 (29, 33, 59) are never shown to it.
- **Vector search does bridge everyday words** for 8 queries where keyword search finds nothing (labels, hover,
  terrain, popups), but not for the Lucy create-controller and format queries.

Candidate general fixes (untested; neither is about a topic or a query):
1. Send each list's own top hits to the reranker, not only the fused top 30: the union of the fused top 30 and the
   keyword and vector top 10. The model then judges a keyword-only top hit that fusion buried. Prior art: rerank
   the union of each retriever's top-k.
2. Change the fusion so one list's top hit is not outranked by middling hits found by both: a smaller offset or
   score-based fusion. Larger effect on every query, so it needs the 20 tasks and the idea questions as a check.
Part C (parent text for thin subclass docs) is a separate, narrower cause: it puts the task words into records that
have none, which neither fix can do.

Not a cause: the reranker stopped early on its first four parallel searches, but re-running them one by one with
reranking gives the same top 10.

## Verdict

Haiku handled the `/5` shape: no call failed because of it, IDs were copied correctly in 58 of 60 rows, and the
locking and unplug rules were followed. One citation error is the kind the compact-response review warned about
(a path rebuilt from a name, not copied), so cuts that leave a value to be rebuilt are a real risk for weaker
agents. The bigger gap is design, not format: Haiku found the Lucy create-controller records and did not use them,
and built the layer by hand. One run, no `/4` arm yet, so the format effect cannot be separated from the model.
