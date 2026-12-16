# Work Item 5.9, stage 1: smaller responses and Haiku-run fixes (2026-12-15)

Spec: [spec-5-9-smaller-responses.md](../spec-5-9-smaller-responses.md) (parts A, B, D). Branch `5-9-smaller-responses`, not merged;
the live server (port 8766, image `live`) is unchanged. All checks ran against the check server on port 8767: this branch's
build, a copy of the live index (build `b-032ba5ca`, hybrid search with embedding model and CPU reranker), contract version
always named. Scripts: `tools/compare-search/hit_lists.py`, `tools/response-size/{measure,replay,excerpt_words,summary_check}.py`.
Raw results are in `5-9-smaller-responses/`.

## Gate: same hits as the live server

The 20 search tasks, the 42 name queries and the 130 exact names (192 default searches, 10 hits, `read-tools/4`): the check
server returns the same record IDs in the same order as the live server on every query (`hit_lists.py --compare`, 0 differ).
Both lists are saved: `5-9-smaller-responses/live-hits.json` and `baseline-hits/hits-contract-4.json` (the baseline for stage 2).

## Part A: summary

- 619 hits of the 20 tasks and 42 queries: 618 have a `summary`, 0 are over 240 characters, 0 are not a substring of the
  normalised text of one block of the record's first section (`summary_check.py`; its normaliser is a port of
  `RecordSummary.normalise`). The one hit without a summary keeps its snippet ("Program: The full code", guide
  `basic_labeling.html`, query T01).
- `measure.py`, 20 tasks, `/5`, hybrid, 10 hits: average search response 8,321 bytes on the live server, 6,727 on the check server
  (19.2% smaller). Other tools in the same run: get_record 3,759 to 3,585, check_symbols 6,425 to 5,078, get_relationships 3,990 to 3,990.
- `get_record` calls baseline for the later 20% rule: re-run (c) made 22 `get_record` calls in its one task; the Haiku run made 10.
- Sample of 60 hits (seed 59) from the 20 tasks and 42 queries, below. Three of the 60 do not say what the record is, by my
  reading: 8 and 34 ("Description copied from interface: ..." is Javadoc's own placeholder, the first sentence of that
  description block) and 13 (a sample class whose Javadoc sentence is about its behaviour). The owner judges.
- 2026-12-16, owner: skip the "Description copied from" note. The summary of an API record now skips a description
  block whose only link goes to the same member anchor on another page (Javadoc's "Description copied from
  interface/class: X" note; found by the link, not the words) and takes the next one. Row 8 is now "Registers the given
  ILcdLayeredListener to be notified when layers are added, removed or moved." On the check server (`read-tools/5`,
  `summary_check.py`): 619 hits, 618 with a summary, 0 over 240, 0 not a substring, 0 that start with "Description
  copied from" (was 2 in this sample). Saved: `5-9-smaller-responses/v5-only/summary-check-copied-from.json`. Its
  sample draw differs from the table, because parts C and E changed the hit lists after this table was made.

| # | Type | Old snippet | New summary |
|---|---|---|---|
| 1 | GUIDE | In these instructions, it is assumed that you are using a recent version of the obfuscation program ProGuard,… | In these instructions, it is assumed that you are using a recent version of the obfuscation program ProGuard, which we highly recommend. |
| 2 | API | protected ALcyLspCreateControllerModel(ILcyLspMapComponent aMapComponent, TLcyLspCreateLayerAction aCreateLay… | Creates a new controller model that is capable of creating new layers for the given map |
| 3 | EXAMPLE | <?xml version="1.0" encoding="UTF-8"?> <addonConfiguration xmlns:xsi="http://www.w3.org/2001/XMLSchema-instan… | Lucy add-ons file addons_custommapui_sample: samples/resources/samples/gxy/custommapui/addons_custommapui_sample.xml |
| 4 | API | public void setModelHeightProviderFactory(ILcdModelHeightProviderFactory aModelHeightProviderFactory) ILcdMod… | Sets the model height provider factory to use for retrieving heights from models. |
| 5 | EXAMPLE | Listener which adjusts the view/layer when the table selection changes | Listener which adjusts the view/layer when the table selection changes |
| 6 | GUIDE | The WCS server samples > Configuration of data sources | The sample relies on an XML file wcs.coverages.xml that defines the data to be offered as WCS coverages. |
| 7 | GUIDE | LuciadFusion is an all-in-one server solution for geospatial data management and data publication. Highlights… | LuciadFusion is an all-in-one server solution for geospatial data management and data publication. |
| 8 | API | This layer will only be informed when child layers are added, removed or moved in this layer node. To receive… | Description copied from interface: ILcdLayerTreeNode |
| 9 | API | public ALcdTerrainElevationProvider getTerrainElevationProvider() ALcdTerrainElevationProvider | Gets the elevation provider to use for getting the terrain elevation. |
| 10 | GUIDE | Adding support for a new data format to Lucy involves multiple concepts: | Adding support for a new data format to Lucy involves multiple concepts: |
| 11 | API | Sets the icon size in meters. This size only affects the style if the scaling mode is set to ScalingMode.WORL… | Sets the icon size in meters. |
| 12 | EXAMPLE | Returns the preview layer created for the model of <code>aPreparationLayer</code>. The layer is also added t… | Returns the preview layer created for the model of aPreparationLayer. |
| 13 | EXAMPLE | import com.luciad.gui.TLcdAWTUtil; import com.luciad.lucy.ILcyLucyEnv; import com.luciad.lucy.util.context.TL… | Showing a table view might trigger lazy-loading of the model data. |
| 14 | API | Returns the inline feature associated with this user-defined layer. | Returns the inline feature associated with this user-defined layer. |
| 15 | API | public TLspNVGLayerBuilder labelStyler(TLspPaintState aPaintState, ILspStyler aLabelStyler) TLspNVGLayerBuild… | Sets the given label styler for the given paint state. |
| 16 | EXAMPLE | A decoder that decodes a directory with SHP files (recursively, with subdirectories). <p/> The directory st… | A decoder that decodes a directory with SHP files (recursively, with subdirectories). |
| 17 | EXAMPLE | Example samples.decoder.gdf.view.gxy.GDFRenderingSettings | Contains configurable GDF rendering settings. |
| 18 | API | This class provides the basic support facilities for adding another data format to Lucy. It defines factory m… | This class provides the basic support facilities for adding another data format to Lucy. |
| 19 | API | <ul>  <li>The decoder supports tiled images. Tiling can greatly improve access times and reduce memory usage,… | This model decoder decodes GeoTIFF files, or more generally, georeferenced TIFF files. |
| 20 | API | Returns TLcdCoverageAltitudeMode.ABOVE_GEOID. All altitudes returned by this provider should be interpreted a… | Returns TLcdCoverageAltitudeMode.ABOVE_GEOID. |
| 21 | API | public TLspDAFIFLayerBuilder labelStyler(TLspPaintState aPaintState, ILspStyler aLabelStyler) TLspDAFIFLayerB… | Sets the given label styler for the given paint state. |
| 22 | API | public TLcdMIFBrushGXYPainterStyle(Color aSelectionColor) Color | Constructs a style to fill MIF objects. |
| 23 | EXPLANATION | The Lucy action bar guide says an action bar (ILcyActionBar) is a container whose items are either an ILcdAct… | The Lucy action bar guide says an action bar (ILcyActionBar) is a container whose items are either an ILcdAction, a user action shown as a button or menu item, or an ILcyActiveSettable, a toggle shown as a toggle or radio button whose… |
| 24 | API | public static final int POLYGON | Constant for a polygon symbol. |
| 25 | API | An important advantage of the view-based height provider vs. model-based height provider is that the returned… | Returns a height provider that computes heights based on the tiles that are currently loaded by the terrain painter associated with the terrain layer. |
| 26 | API | This factory class creates a command dispatcher following the OGC WCS specification. | This factory class creates a command dispatcher following the OGC WCS specification. |
| 27 | EXAMPLE | , license to use,  * modify and redistribute this software in source and binary code form,  * provided that i… | Lightspeed create controller model for a certain symbology. |
| 28 | GUIDE | Platform Version Operating System Architecture Supported GPU Vendors Windows Windows 8.1 and above x86-64 NVI… | You can develop and deploy LuciadLightspeed applications with hardware acceleration on the following platforms: |
| 29 | GUIDE | Starting from a TLcyLOSManager instance, you can add line-of-sight visualizations to domain objects on the ma… | Lucy allows you to visualize LOS coverages on Lightspeed maps. |
| 30 | GUIDE | lls vectorpainting density defaultcolor Picture (rendered map or 3D view): A window titled Density painting w… | You visualize density plots of vector data with the TLspShapeLayerBuilder in combination with these ALspDensityStyle instances: |
| 31 | API | public B scalingMode(TLspIconStyle.ScalingMode aScalingMode) B TLspIconStyle.ScalingMode | Sets the scaling mode of the icons. |
| 32 | EXPLANATION | application: Lightspeed: Editing geometric shapes | An editable layer created by EditableLayerFactory holds the sample shapes. |
| 33 | API | The WCS server uses this interface as central access point to determine the coverages to be offered, to retri… | An interface representing the list of coverages offered by a WCS server. |
| 34 | API | This layer will only be informed when child layers are added, removed or moved in this layer node. To receive… | Description copied from interface: ILcdLayerTreeNode |
| 35 | API | An extension of TLcyLspSetControllerActiveSettable for new controllers. It allows to double click or shift-cl… | An extension of TLcyLspSetControllerActiveSettable for new controllers. |
| 36 | API | setLOSProperties(TLspLOSProperties) center point its altitude mode TLcyLOSAddOn.createCenterPointShapeProvide… | The domain object holding all the calculation data related to a line-of-sight (LOS) coverage. |
| 37 | API | Note: this active settable does nothing when calling setActive(false). To de-activate it, you need to install… | An active settable implementation which allows to activate a controller on a GXY view. |
| 38 | API | A label painter that draws a screen-aligned images for domain objects. These can be either images/icons or te… | A label painter that draws a screen-aligned images for domain objects. |
| 39 | API | TLspTextStyle TLspIconStyle ALspLabelTextProviderStyle TLspDataObjectLabelTextProviderStyle TLspLabelBoxStyle… | Sets the given label styler for the given paint state. |
| 40 | API | ALcyAddOn.unplugFrom(com.luciad.lucy.ILcyLucyEnv) ALcyAddOn.unplugFrom(com.luciad.lucy.ILcyLucyEnv) | Creates and plugs in the add-on's format. |
| 41 | GUIDE | Explicitly lock your models for all model writing, and use TLcdLockUtil to do so. Use the application toolkit… | LuciadLightspeed uses various threads to prepare, process and display data. |
| 42 | API | Translating a shape. Picture (geometry or concept sketch): A red point list shape translated from its origina… | Enables visual editing of ILcd2DEditableShape objects in an ILspView. |
| 43 | API | Surface area of a polygon given with cartesian coordinates. The segments of the polygon must not be self-inte… | Surface area of a polygon given with cartesian coordinates. |
| 44 | API | This ALcyLspFormatWrapper adds support for working with ILcdLayerTreeNodes. When an ILcdModelTreeNode is give… | This ALcyLspFormatWrapper adds support for working with ILcdLayerTreeNodes. |
| 45 | API | public TLcdGXYViewBasedTerrainElevationProvider(ALcdModelBasedTerrainElevationProvider aTerrainElevationProvi… | Constructs a new view based terrain elevation provider which is based on an ALcdModelBasedTerrainElevationProvider. |
| 46 | EXAMPLE | Example samples.realtime.lightspeed.tracksimulator.TrackLayerFactory.TrailHistoryProvider#TrailHistoryProvide… | Creates a new trail history provider with the given index |
| 47 | API | Returns the expression that determines the icon size in meters. This size only affects the style if the scali… | Returns the expression that determines the icon size in meters. |
| 48 | API | An ILcdLayerTreeNode is an ILcdLayer which can also have child layers. This allows to create a hierarchical l… | An ILcdLayerTreeNode is an ILcdLayer which can also have child layers. |
| 49 | API | Constant for an action to let the user choose a new background color for the map. | Constant for an action to let the user choose a new background color for the map. |
| 50 | EXPLANATION | The Lightspeed training says TLspLabelStyler is the default ALspLabelStyler; its builder sets the label style… | The Lightspeed training says TLspLabelStyler is the default ALspLabelStyler; its builder sets the label styles, the labeling algorithm, the locations and the priority. |
| 51 | EXAMPLE | private ILspLayer createMySHPLayer(ILcdModel aModel) {   SelectionStyler sel = new SelectionStyler(fStyler); … | private ILspLayer createMySHPLayer(ILcdModel aModel) { |
| 52 | API | Changes the selection state of any element contained in the ILcdModel this ILcdLayer refers to. This method s… | Changes the selection state of any element contained in the ILcdModel this ILcdLayer refers to. |
| 53 | EXAMPLE | Example samples.csw.server.CSWCommandDispatcherFactory#getInspireConfiguration() | public TLcdCSWInspireProfile.InspireConfiguration getInspireConfiguration() { |
| 54 | API | Sets the scaling mode of the icons. By default this is set to TLspPointCloudStyle.ScalingMode.ADAPTIVE_WORLD_… | Sets the scaling mode of the icons. |
| 55 | API | Creates the ALcyWorkspaceObjectCodecs that can encode the state of the layers created by the layer factory of… | Creates the ALcyWorkspaceObjectCodecs that can encode the state of the layers created by the layer factory of this format. |
| 56 | API | public TLcdEarthTileSetElevationMultilevelRaster(ILcdEarthTileSet aTileSet) ILcdEarthTileSet | Creates a multilevel elevation raster wrapper for the given tileset. |
| 57 | GUIDE | The input consists of two parameters: (1) the path to the input vector file (for example, in SHP format), and… | This is a command-line sample. |
| 58 | GUIDE | Preview Picture (rendered map or 3D view): An elevation map with a measuring line between two points and a bl… | This sample demonstrates the terrain distance controller. |
| 59 | API | TLspIconStyle.getWorldSize() TLspIconStyle.getWorldSize() | Fixed size in meters. |
| 60 | GUIDE | You can load data from and external file — a JSON file in this example — and add the elements to the table. S… | After creating an empty table, as explained in Create an empty MSSQL table, you can start adding spatial data to the table. |

## Part B: smaller `get_record` and `check_symbols`

Live server `/5` against the check server `/5` (same requests, `limits.responseBytes` 1048576 so both answer in full).

- The 11 explanation records fetched in the 14b and 14c re-runs, with content: 521,954 to 300,436 bytes, 42.4% smaller
  (needed: 10%). The spec's 314,602-byte set of 10 records is not named, so these 11 stand in for it.
- The 22 `get_record` requests of re-run (c): 668,012 to 523,289 bytes, 21.7% smaller (needed: 15%). Of the six live results
  over 50 KB (79,067, 51,906, 98,558, 72,317, 50,537 and 54,233 bytes), one is now under 36.5 KB (32,609); the others
  are 48,605, 51,684, 70,442, 47,373 and 40,756. The 32 KB default of part D pages all six.
- The 10 `check_symbols` requests of re-run (c): 108,767 to 99,134 bytes, 8.9% smaller (needed: 8%), counted without the `path`
  and `throws` fields of part D. With them the same responses are 115,879 bytes (6.5% larger than live).
- Plain-text excerpts (`excerpt_words.py`): 11 explanation records, 219 `source excerpt` paragraphs, 196 with HTML tags converted.
  Every /4 excerpt's visible words (`html.parser`, block tags end a word) appear in order in the /5 text: 0 failures. Six excerpts
  (3%) hold no tag but do hold entities such as `&lt;addon&gt;`; by the spec they stay as stored, so `html.parser` would read
  `<addon>` where `/5` has `&lt;addon&gt;`; the script counts them as unchanged (`unchangedWithEntities`).
- A short section ID returned under `/5` and passed back in `sectionIds` selects its section, under `/4` and `/5`
  (`ReadToolsBoundaryTest.shortSectionIdsSelectTheirSectionAndClashesStayWhole`; also two sections that share 16 characters,
  which stay whole, and an unknown 16-hex value, which selects none).
- Clash handling is exact for the sections of one response and for a lookup (the lookup reads the record's section IDs). A
  response cannot know about a section of the same record that it does not contain, so a short ID can in theory clash with
  one outside the response; the lookup then selects none. 64-bit prefixes make that very unlikely.

## Part D: fixes from the Haiku run

- Default `get_record` budget under `/5`: the 22 requests of re-run (c) and the 10 of the Haiku run, without `limits`, followed
  by `continuation`: the largest response is 32,723 bytes (re-run (c)) and 27,985 (Haiku); every record and section of the
  1 MiB answer is reached (0 mismatches). Extra calls against the 1 MiB runs (which also page by 10 sections): 7 over the 22
  requests, 1 over the 10.
- The 40 sample Java records with a section over 24 KB (the spec counts 28 files; I counted records, so nested types are included): fetched with `includeContent` under
  `/5`, followed through continuations (63 calls, largest response 32,755 bytes): all 40 read in full, text equal to the `/4` text,
  no `PAYLOAD_TOO_LARGE`.
- `worldPoint2modelSFCT(ILcdPoint,ILcd3DEditablePoint)` (on `ILcdModelXYZWorldTransformation` and `TLcdGeodetic2Geocentric`):
  `throws: ["com.luciad.util.TLcdOutOfBoundsException"]`.
- The 10 `check_symbols` requests of re-run (c): 302 verdicts, 288 `EXACT`, all 288 have `path` equal to the record's
  `locator.relativePath` (0 mismatches); 5 have `throws`. Size change from `path` and `throws`: +16.7 KB on 99.1 KB (+16.9%).
- `index_status` without `contractVersion`, or with `null`, answers `read-tools/5`; `read-tools/9` is refused with
  `INVALID_REQUEST` and "supported: read-tools/5, read-tools/4, read-tools/3, read-tools/2".
- Unit and integration tests: `app/gradlew -p app test checkDependencyDirection` passes (631 tests); new tests are
  `RecordSummaryTest`, `CompactResponseTest`, `SectionPiecesTest`, `MvpConnectionTest` (version default, `throws`, `path`,
  the `/4` to `/5` comparison with explicit inverses and one negative test) and `ReadToolsBoundaryTest` (32 KB default, pieces,
  many IDs, short section IDs).

## Notes and risks

- The Haiku run report named in the spec (`haiku-small-2026-12-14/report.md`) is not in the repository; the replay uses its
  recorded requests (`local/haiku-2026-12-14/mcp5.jsonl`).
- `contractVersion` is now optional in the request schemas; the MCP input schemas therefore no longer list it as required.
- Section cursors issued before this change are refused (`INVALID_CONTINUATION`).
- Not run: `tools/contracts/verify_contracts.py` (needs the Python `jsonschema` package, not installed).

## Follow-up 2026-12-15: `check_symbols` size with `path`

Part B's target (10 `check_symbols` requests of re-run (c) at least 8% smaller than live) was missed once part D's `path`
was added; stage 1 was wrongly marked done. Change: under `/5`, a path shared by two or more verdicts is listed once in
`data.paths` and those verdicts give its position (`CompactResponse.paths`).

Same 10 requests replayed on the live server (8766) and the check server (8767, this branch), `/5`
(`replay.py`, live run kept in the session scratchpad, check run in `replay-check-paths.json`):

| | Live | Check | Change |
|---|---:|---:|---:|
| Before the path list (agent's figures) | — | — | 6.5% larger |
| With the path list | 108,767 | 110,237 | 1.4% larger |

**Target still missed.** Of 110,240 bytes over 302 verdicts: `usageRules` 20.4%, `input` 18.6%, `toImplement` 10.9%,
`selectedRecordId` 9.9%, `qualifiedName` 8.7%, `modifiers` 7.6%, `path` 7.2% + `data.paths` 2.5%. Most paths are used by
one verdict only, so listing them once saves little. Owner decision needed.

## 2026-12-15: parts G and H (check server 8767 built from this branch, stage 1 server 8766)

All figures from `tools/response-size/replay.py` (now all six tools, with `keys` for the same-answer check) and
`tools/compare-search/hit_lists.py`. Result files: `5-9-smaller-responses/replay-h-haiku-stage1.json`,
`replay-h-haiku-check.json`, `replay-h-rerun-c-check.json`.

**Part G, the 8 bad requests** (test `ReadToolsErrorMessagesTest.theEightRequestsOfThePartGTable` through `ReadTools.call`, and the same 8 sent to 8767; identical messages; none has a stack trace, class name or path). Result: pass.

1. `check_symbols`, 60 names: `symbols: 60 items, at most 50 are allowed. Split the request.`
2. `search_knowledge`, `pageSize: 500`: `pageSize: 500 is over the maximum of 50.`
3. `search_knowledge`, `maxHits`: `maxHits is not a field of search_knowledge. Fields: contractVersion, buildId, pageSize, continuation, limits, query, kinds, mode, targetSdkVersion, sourceSdkVersion, sourceKind.`
4. `search_knowledge`, `sourceSdkVersion: "2023.1"`: `sourceSdkVersion "2023.1" is not served. This server serves 2024.0.`
5. `get_record`, `recordIds: []`: `recordIds: at least 1 item is required.`
6. `get_record`, `continuation: "xyz"`: `continuation: "xyz" does not belong to this request or build. Send the request again without it.`
7. `resolve_symbol`, `symbol: ""`: `symbol: must not be empty.`
8. `get_relationships`, `direction: "UP"`: `direction: "UP" is not allowed. Allowed: OUT, IN, BOTH.`

**Part H, 33 requests of `local/haiku-2026-12-15/stage1.jsonl`, `/5`** (target: at least 20% fewer bytes). Result: pass, 22.8%.

| Tool | Requests | Stage 1 (8766) | This build (8767) | Smaller |
|---|---:|---:|---:|---:|
| search_knowledge | 11 | 94,673 | 63,130 | 33.3% |
| resolve_symbol | 4 | 2,559 | 1,643 | 35.8% |
| get_record | 6 | 99,435 | 80,026 | 19.5% |
| check_symbols | 11 | 67,426 | 58,943 | 12.6% |
| index_status | 1 | 1,313 | 1,210 | 7.8% |
| **All** | 33 | **265,406** | **204,952** | **22.8%** |

(No `get_relationships` call in this run. `/4` bytes differ by 46 only, one longer error message.)
Same hits, records and verdicts in the same order: 72 request-versions the same, 0 differ (`replay.py --compare`).
**Part H, Haiku run of the same task on this build** (2026-12-16; acceptance, third item). Haiku 5.5 started from a
fresh clone of the Lucy base (commit `2bbd520`) at `D:\tmp\haiku-2026-12-16\obs-mcp`, with the same TASK.md and the
same brief as the stage 1 run. Server: this build (jars of commit `545a121`) on 8766, with the plugin unchanged; the
live container was stopped. Transcript `local/haiku-2026-12-16/part-h.jsonl`, the agent's report
`local/haiku-2026-12-16/result.md` (both git-ignored). Result: pass.

| | Stage 1 run (2026-12-15) | This build (2026-12-16) |
|---|---:|---:|
| Compiles | yes, first try | yes, first try (re-checked here: `javac` exit 0) |
| Time (agent's clock) | 401 s | 351 s |
| MCP calls | 33 | 34 |
| `search_knowledge` | 11 | 14 |
| `get_record` | 6 | 7 (+17%; the H2 limit is +20%) |
| `resolve_symbol` | 4 | 5 |
| `check_symbols` | 11 | 4 |
| `get_relationships` | 0 | 3 |
| `index_status` | 1 | 1 |
| MCP result bytes | 262,527 | 191,868 (27% fewer) |
| Tool errors | 1 (`check_symbols` over 50 names) | 0 |
| Cache-read input tokens | 8.29 M | 6.37 M |
| Context compactions | 0 | 0 |

Bytes by tool in this run: search 64,894, get_record 92,650, check_symbols 27,741, get_relationships 3,431,
resolve_symbol 1,942, index_status 1,210. Calls and bytes are counted from the transcript, one per tool-use ID.

- **Citations.** The report lists 63 classes and members with record IDs. All 63 were sent to `check_symbols` on
  this build: 63 `EXACT`, each with the record ID the report gives. `removeFromConfiguredActionBars(...)` is
  `AMBIGUOUS` as the report writes it; with the overload the code calls (`ILcdAction` first) it is `EXACT`,
  `1d131425c460193e`.
- **H2 stays.** `get_record` calls went up by one (6 to 7), under the 20% that would send H2 back to the owner.
- **Code, pre-check (owner to confirm).** Same design as the stage 1 run: `TLspCreateController` with an
  `ALspCreateControllerModel` and a `TLspShapeLayerBuilder` layer, not Lucy's create-controller support. New in this
  run: sites are data objects (`TLcdDataModelBuilder`, a `TLcdHasGeometryAnnotation` on the geometry), and maps are
  found with `ILcyGenericMapManagerListener.onMapAdded`. On unplug it restores the controller, removes the action
  and the layers, but drops the model without `dispose()`. Layers of a map removed while the add-on runs are not
  cleaned up (the agent says so in its report).

**Part B `check_symbols` target, re-run (c)**, 10 requests, `/5`, live baseline `replay-live-14c.json`: live 108,767 bytes,
this build 97,340 bytes, 10.5% smaller (target 8%). Result: pass. (`get_record` on the same file: 668,012 to 480,466, 28.1% smaller.)

**Baseline hit lists**, `hit_lists.py --contract read-tools/4` on 8767 against `baseline-hits/hits-contract-4.json`: 192 queries, 0 differ. Result: pass.

## 2026-12-16: parts E, C and F

Branch `5-9-smaller-responses`, commits `5344c46` (E), `d8e7b1c` (C), `6318b08` and the commits after it (F). Live server unchanged. Full test
suite and `checkDependencyDirection` pass. What ran and what did not is listed per part; a target that missed is written as missed.

### Part E: rerank each list's own top hits

Built as specified: candidates are the fused top 30, then non-exact records in the first 10 non-exact keyword hits or the first 10
vector hits that are not in the top 30 (at most 50; a record without a passage is not added). The top 30 are scored first; a stop after
them keeps them and puts added candidates not yet scored back at their fused places; a stop before keeps the fused order. The rerank
recipe string changed, so tokens of the old order are refused. Unit tests (`RerankedRetrievalTest`): an added keyword-only and
vector-only record moves up, a top-30 record is scored once, a record without passage is not added, exact hits are not scored, cap 50, stop after
the top 30. One reading choice: a stop that happens after the last batch (the batch ran into the reserve) still returns the fused order, as before.

Check servers on the same index copy (build `b-032ba5ca`), CPU reranking: pre-E (`788a3b7`, port 8768) and E only (`5344c46`, port 8767; C and F change
the keyword index recipe, so the copy could not be served by the full branch). Raw results in `5-9-smaller-responses/part-e/`.

| Check | Result |
|---|---|
| 192 hit lists against the stage 1 baseline (`part-e/gate.py`) | 37 lists differ (2 tasks, 16 name queries, 19 exact-name tail positions); 0 records of a baseline top 5 left the top 10; 130 of 130 exact names keep their first hit. Pass. |
| 20 tasks judged (`rerank_trial.py servers`, pre-E vs E) | 18 same, 1 better (T19: 3 to 4 relevant in the top 10), 1 worse (T06 "load a GeoJSON file": 2 to 1). Totals equal: 18 tasks with a relevant hit, 41 relevant hits, 11 first at rank 1. |
| Idea questions | not measured: 0 of 33 wanted ideas are found on either server (the explanation IDs of package `3f360586` are not in this build). |
| Target set: the 5 buried answers (answer = keyword hit at the report's keyword rank) | **Missed: 1 of 5 moved up (needs 3).** Hybrid rank pre-E to E: query 1 30 to 30, query 2 8 to 8, query 4 33 to 20, query 8 10 to 10, query 19 18 to 18. No answer moved down. 3 of the 20 top-10 lists changed (one record in, one out). |
| Time, 1 client (36 queries, median of 3 rounds) | median 781 to 790 ms (+1.2%), 95th percentile 864 to 1,012 ms (+17%), max 890 to 1,015 ms |
| Time, 4 clients (144 requests, two runs) | median 1,906 / 1,974 to 1,946 / 1,991 ms (+2% / +1%); 95th percentile 2,074 / 2,116 to 2,482 / 2,530 ms (+19.7% / +19.6%, just inside 20%) |
| Added candidates scored | 100%: the E server log holds no "Reranking stopped" line over all runs (36 x 3 serial, 144 x 4 concurrent) |

Why the target missed: of the five, only the answer fused below the top 30 (query 4, fused 33) is out of the reranker's reach today; the
other four are already inside the top 30, so adding candidates cannot move them, and query 1's answer (keyword rank 12) is not in the
keyword top 10. The rule as written cannot reach 3 of 5 on this set. Owner decision: accept, widen the lists taken (for example the
top 20), or drop E.

### Part C: parent text

Built as specified (`ParentText`, shared by `LuceneLexicalIndex.build` and `EmbeddingText.prepare`). Unit tests: one supertype named, two named, none
named, a name inside a longer word and another case, a `java.*` supertype, an unresolved supertype, a supertype without a first sentence, one level
only, cut at 240, a keyword hit that matched only on parent text shows the type's own description, the embedding passage gets the text and its
hash changes. Choices: the type's own first sentence is the part A summary, so a type with no description (summary = its signature, which
names its parent) also gets parent text in the keyword index; in the vector index only a passage that starts with a `description` block gets it.
The reranker's passage text (`CitedRetrieval.passages`) is the type's own text, without parent text.

Counts on the live build (dry run, nothing written; `D:/tmp/parent_count.jsh`): 7,432 type records, **1,558 types get parent text**, 126,575
passages, **1,253 passages change** (1.0%); 305 of the 1,558 have no description passage, so only their keyword text changes. Embeddings
were **not run**: part C asks the owner to confirm before the run, and the embed run needs a decision on the Ollama version (live vectors
were made by Ollama 0.40.21, `embeddinggemma-2:270m-q8_0-text`).

The embedding recipe changed (`;parent-text/1`), which moves the text vector identity (`EmbeddingFingerprint.textDigest`), and a run with a new
identity refuses to start unless it is told to embed everything again (`TEXT_VECTORS_NOT_REUSED`). To keep "passages that did not change
keep their vectors", `embed` now copies the saved text vectors of the same producer into the new folder first
(`VectorCache.seedFromSameProducer`; vectors are keyed by the SHA-256 of the exact input, so they stay valid). Tested; not run on the real cache.

Keyword-only checks on the live bundle (`ParentTextOnBundleCheck`, two keyword indexes, no vectors), because the hybrid checks need the new vectors:

| Check | Result |
|---|---|
| 10 types drawn with seed 10 from the 1,558, query = the parent's first sentence | keyword rank before to after: 66 to 2, 5 to 2, none to 1, 7 to 3, none to 2, none to 51, none to 17, 12 to 4, 7 to 4, none to 21: **10 of 10 move up** (target 6 of 10; keyword only, and these queries are the added text, so the result is the easy case) |
| 5 plain "create" phrasings (list in `ParentTextOnBundleCheck`, written before the build); wanted: `ALcyLspCreateControllerModel`, `TLcyLspCreateControllerActiveSettable` | keyword rank of the better of the two, before to after: phrasing 1 47 to 54; phrasings 2-5 not in the top 100 before or after. **Keyword search alone gives no top-10 for any phrasing, with or without parent text.** The target (top 10 in hybrid on at least 3 of 5) is not measured; it depends on the changed vectors. |

**Checks with the new vectors (2026-12-16).** Build `b-b2348036` from the live inputs (`part-c/build-c.sh`; new staging that started
from a copy of the live vector cache). Owner rule of 2026-12-16, "allow sub version changes": saved text and picture vectors are reused
across Ollama patch versions (`c05a7cd`, `0d8b69d`), so `embed` made 1,253 text vectors on Ollama 0.40.22 and reused all 1,506 pictures.
The build includes parts E, C and F.

| Check | Result |
|---|---|
| 192 hit lists against the stage 1 baseline (`part-e/gate.py`; CPU reranker, as the E gate) | 80 lists differ (4 tasks, 27 name queries, 49 exact-name tail positions); 130 of 130 exact names keep their first hit. **1 query loses baseline top-5 records from its top 10**: name query 28 ("create a model in code and add its layer to the Lucy Lightspeed map … TLcyLspSafeGuardFormatWrapper, addLayersFor …") loses `TLcyLspTransformingModelFormatWrapper` (2 to past 30) and `TLcyLspLayerTreeNodeFormatWrapper` (3 to 11); `TLspFXView.addLayersFor` and a sample come in at 8 and 9. **Gate fails.** Against the E build: 53 lists differ, the same 1 query. `part-c/hits-c.json` |
| 5 plain "create" phrasings, hybrid, rank of `ALcyLspCreateControllerModel` or `TLcyLspCreateControllerActiveSettable` | 49, past 50, **10**, 13, 36: **1 of 5 in the top 10 (target 3). Target missed.** Before C all 5 were outside the top 100. `part-c/create-phrasings.txt` |
| 20 everyday queries, judged set (GPU, MiniLM-256, with E; `rerank-diagnosis/results/C-minilm-256-E.json`) | nDCG@10 0.535 against 0.539 with E alone and 0.540 live; against live -0.005 [-0.014, +0.004], 2 queries better, 5 worse. 6 of 20 top-10 lists change; 1 new record was not judged and counts as 0. Buried answer ranks 30, 8, 20, 8, 18 (E alone: 30, 8, 20, 10, 18). No measurable change. |
| 20 search tasks, relevant in top 10 (`compare_search.judge`) | 41, as E alone and live. |
| Time, 40 queries x 3 (GPU) | median 178 ms, p95 213 ms (E alone 178 / 209; live 150 / 179). |

**Part C result: target missed and gate failed.** Parent text moves the Lucy create classes from outside the top 100 into the top 50
for 4 of 5 phrasings, but only one reaches the top 10, and judged relevance on everyday queries does not change. Owner decides.

### Part F: sample applications

Built as specified, with these choices: (1) a card's own files are the Java files of the same frozen `application` as its launcher
(`Unit.application`), not the files whose single entry hint is the launcher: on the real context the hint rule gives the wrong files for 20 of 218 cards
(files used by two launchers), the application rule gives all 218 equal to the catalogue; (2) reused files are the shared Java files of exactly the launch package when the launcher is
itself a shared file (41 launchers), the launcher is `LAUNCHER`, never `REUSED`; (3) shared folders are kept as extra `APPLICATION_FILE` edges from the card
to its launcher's file, with evidence `SHARED_FOLDER <count> <folder>` (the edge table has no other place for them; they follow the direct and indirect
`sharedSourceIds` of the application's files); (4) a reuse run writes the links again only when it has the frozen context; without it the copied links stay.

| Check | Result |
|---|---|
| Files per card against `catalogue.json` (`ApplicationFilesCatalogueTest`, real context) | 218 of 218 equal: `LAUNCHER`, `OWN` and `REUSED` files equal `entryPoints`, `exclusiveMemberSourceIds` and `reusedMemberSourceIds` (the launcher is a member of the catalogue's list and counted once as `LAUNCHER`); no `UNASSIGNED` file belongs to an application. Pass. |
| Links written into a copy of the live catalog, all 218 cards fetched (`ApplicationCardsOnBundleCheck`) | 218 outlines, 1,214 files (the catalogue's 1,216 less 2 `package-info.java` files, which have no file-level record and get no link; the stage failure names them). Pass. |
| Outline size under `/5` | median **2,558 bytes** (target 3 KB), largest (84 files) **18,609 bytes** (target 24 KB). Pass. |
| "Lucy trajectory creation" | outline of 14 files with roles and summaries (`Main.java` `LAUNCHER`, 13 `OWN`). One summary is `package samples.lucy.trajectory;` (`TrajectoryLspFormat.java` has no Javadoc, so the part A rule takes its first code line). Pass. |
| Hit on `TrajectoryCreateControllerModel` | the file-level and a method-level example hit list the card in `linked` (`APPLICATION_FILE IN`). Pass. |
| License comment | 3 unit cases and the 2 "does not apply" groups in `CompactResponseTest`. Real sample files fetched through the server were not compared with the 14b and 14c re-runs. |
| Hit lists identical to the stage 1 + E + C build | not run; F does not touch ranking, `linked` of search hits is the only search change. |
| `ingest --reuse` into an index copy | Run 2026-12-16 (`part-c/reuse-f.sh`): the live bundle `b-032ba5ca` reused by this branch gives the same build ID as the full ingest (`b-b2348036`), and every catalog table is identical row for row (`part-c/reuse-f-compare.txt`). 218 cards link 1,214 distinct files (the catalogue's 1,216 less the 2 `package-info.java` files), plus 7,162 shared-folder links. Pass. |

## 2026-12-16: read-tools/5 only, on the real build

Check server 8767 from this branch (commit `3b4c93e` plus the refusal fix below) on the part C index copy (build
`b-b2348036`, parts E, C and F, hybrid with CPU reranker). No re-ingest: the change is in the server code only.
Results in `5-9-smaller-responses/v5-only/`.

| Check | Result |
|---|---|
| 192 hit lists (`hit_lists.py`, `/5`) against the same build's run under `/4` (`part-c/hits-c.json`) | 0 differ. Pass |
| `get_record` and `check_symbols` of re-run (c) (`replay.py`, 22 + 10 requests) against the part H check run | records and verdicts the same, 54 of 54. `get_record` `/5` (1 MiB) 469,369 bytes: 29.7% smaller than live's 668,012 (target 15%). `check_symbols` 97,340 bytes: 10.5% smaller than live's 108,767 (target 8%). Pass |
| Default 32 KB budget, the same 22 requests, following `continuation` | largest response 32,745 bytes; every section of the 1 MiB answer reached (0 missing); 40 calls. Pass |
| The stage 1 Haiku run's 33 requests (`replay.py`) against the part H check run | `get_record`, `check_symbols`, `resolve_symbol`, `index_status` the same; 7 of 11 searches differ, the rank changes of parts E and C already in the gate above. Largest default `get_record` response 23,715 bytes. Pass |
| `read-tools/4` over MCP | refused, `INVALID_REQUEST`, "Supported: read-tools/5". Pass |

Found and fixed: the refusal of another version came back as the full long-form envelope; it is now compacted like
every other `/5` error (only `error`; test in `ReadToolsErrorMessagesTest`). The server log has no error.

