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

## Verdict

Haiku handled the `/5` shape: no call failed because of it, IDs were copied correctly in 58 of 60 rows, and the
locking and unplug rules were followed. One citation error is the kind the compact-response review warned about
(a path rebuilt from a name, not copied), so cuts that leave a value to be rebuilt are a real risk for weaker
agents. The bigger gap is design, not format: Haiku found the Lucy create-controller records and did not use them,
and built the layer by hand. One run, no `/4` arm yet, so the format effect cannot be separated from the model.
