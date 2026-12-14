# Observer sites: file-reading arm (no MCP)

## Outcome

The add-on is implemented and registered, and **compiles** with the project's setup against LuciadLightspeed 2024.0.07.
**Nothing was run**: the bundled development license has expired. All runtime behaviour is unverified.
Changes are left uncommitted.

## Time (2026-12-14, +0800)

| | |
|---|---|
| Start | 11:25:56 |
| Pause (usage limit, excluded) | 11:39 to 12:42 = 3780 s |
| End | 12:43:25 |
| Wall clock, start to end | 4649 s |
| **Elapsed, pause excluded** | **869 s** |

The pause bounds are the ones given by the parent session, to the minute. My transcript shows the last tool call before
it at 11:39:02 and the first after it at 12:42:12.

## What was built

New package `src/samples/lucy/observersites/` (10 classes), one `.cfg`, and 24 added lines in `map_centric_addons.xml`.

| # | Requirement | Lucy mechanism used | Code |
|---|---|---|---|
| 1 | Action bar entry, click to create | `TLspCreateController` + `ALcyLspCreateControllerModel`, `TLcyLspSetControllerActiveSettable`, `TLcyActionBarUtil.insertInConfiguredActionBars` (side bar, tool bar menu, menu bar) | `ObserverSitesAddOn`, `ObserverSiteCreateControllerModel`, `.cfg` |
| 2 | Own model and layer, created on first use; names; height 30 | `ALcyLspFormatAddOn` + `ALcyLspGeneralFormat`, `ILcdModelFactory` service, `TLcyLspCreateLayerAction` | `ObserverSitesModel`, `ObserverSitesLspFormat`, `ObserverSite` |
| 3 | 10 km line of sight at the site's height | `TLcyLOSManager` for the coverage; `TLcyLOSAddOn` subclass overriding `createCenterPointShapeProvider()` (height above ground). No visibility computation of my own | `ObserverSitesCoverage`, `ObserverSitesLOSAddOn` |
| 4 | Dockable panel, two-way selection, height editing | `ALcyApplicationPaneTool` (vertical pane); layer selection is the single source of truth | `ObserverSitesPanel`, `ObserverSitesManager` |
| 5 | Workspace save and restore | `ALcyWorkspaceObjectCodec` for the model (number, location, height); layer support from `ALcyLspGeneralFormat` | `ObserverSitesModelCodec` |

Design choices worth a look:

- The height is a field, not the point's Z, so dragging a site cannot change it.
- The standard `TLcyLOSAddOn` is excluded and the subclass takes its place, with the same config file, at priority
  4999. That plugs it in before the `data_producer` add-ons, including `TLcyLspLOSAddOn`.
- The coverage is removed before a workspace is saved or loaded. It is derived data; only sites are stored.

## Luciad evidence: reads and searches by kind (instead of MCP calls)

Luciad MCP calls: **0**. A tool search for `luciad`, `check_symbols` and `search_knowledge` returned nothing. No other
MCP server was used for Luciad evidence, and nothing was browsed online.

Counts are tool calls, classified by the paths in each command (one call often reads several files, and one call can
fall under several kinds, so the rows add up to more than the total). Counted before this report was written.

| Kind | Tool calls |
|---|---|
| Javadoc pages (`docs/reference/LuciadLightspeed`) | 23 |
| Articles and guides (`docs/articles`) | 6 |
| SDK samples (`samples/`), including directory listings and greps | 13 |
| SDK configuration (`config/`, including `addons.xsd`) | 9 |
| Skill reference file (`local-release.md`) | 1 |
| Re-reads of my own saved tool output | 3 |
| **Distinct tool calls touching evidence** | **49** |

The Luciad sample sources already in this workspace (`src/samples/lucy/frontend`, `resources/`) were read as project
code and are not in the table.

Main sources:

- Articles: `tutorial/lucy/los/line_of_sight.html`, `tutorial/lucy/customdata/editable/editable_lspformat.html`,
  `tutorial/tea/los/LineOfSightLucy_visibility.html`, `guide/lucy/tea/tea_addons_architecture.html` (part),
  `userguide/lucy/Lucy_UserGuide.html` (line-of-sight passages).
- Samples under `samples/src/samples/lucy/`: `editabletables/*`, `showcase/graph/{GraphAddOn,RouteModelCodec}`,
  `showcase/graph/view/LspRouteFormat`, `showcase/tracks/TracksModelAddOn`, `showcase/tea/LOSLegend`,
  `trajectory/TrajectoryAddOn` (grep hit), `util/LayerUtil`, `activesettable/ControllerActiveSettable`,
  `applicationpane/*`.
- Config under `config/lucy/`: `addons*.xml`, `addons.xsd`, `lucy.cfg`, `tea/lineofsight/TLcyLOSAddOn.cfg`,
  `lspmap/TLcyLspLOSAddOn.cfg`, drawing tool bar config (the `draw_point` icon).

Approved explanations (ideas) found or used: **none** (this arm has none).

## Compile attempts

Command, as given in the task (`sources.txt` regenerated each time):
`javac -proc:none -cp "D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07/lib/*" -d classes @sources.txt`

| # | Time | Result |
|---|---|---|
| 1 | 11:35:38 | 3 errors |
| 2 | 11:37:15 | exit 0 |
| 3 | 12:42:32 | exit 0 (confirmation on the final sources) |

**Errors in attempt 1** (one cause, three places): `incompatible types: invalid method reference` for
`onMapAdded(ILspView.class, this::addCreateSiteAction)` in `ObserverSitesAddOn:57`, and
`onMapAdded(ILspView.class, this::mapAdded)` / `onMapRemoved(ILspView.class, this::mapRemoved)` in
`ObserverSitesManager:47,49`: `ILcyGenericMapComponent<CAP#1,CAP#2> cannot be converted to
ILcyGenericMapComponent<? extends ILspView,? extends ILcdLayer>`.
**Fix:** replaced each method reference with a lambda (`aMap -> mapAdded(aMap)`), the form the shipped
`TrajectoryAddOn` uses with this overload (`LOSLegend` uses an anonymous `Consumer`). The signature itself matched
`ILcyGenericMapManagerListener.html`.

There was also one extra `javac -Xlint:unchecked,deprecation,removal` run into a temporary folder. It reported no
lines for the new files (its exit code was not captured). The "unchecked" note on the main build comes from other sources.

## Verification performed

- Compile, as above.
- Every Luciad type and member below resolved to a Javadoc anchor by script (no unresolved names). The script checks
  names and declaring pages; signatures and overloads are what `javac` checked.
- Behaviour relied on and documented: `TLcyLOSManager` is a Lucy service, used on the EDT with a lock on the LOS model;
  `createCenterPointShapeProvider()`'s function is run again when the domain object changes; a null current layer
  makes `ALcyLspCreateControllerModel` use the create-layer action; `ALcyApplicationPaneTool` disposes
  `ILcdDisposable` content and reads the `applicationPane.*` keys; `TLcdLockUtil` uses `ReentrantReadWriteLock`.
- Self-review of all new code against those points. No independent review.
- XML: parses. It does **not** validate against `addons.xsd`, which requires `<name>` in every entry: the original
  file already has 8 such errors and my `<exclude/>` entry adds a ninth, written like the other eight.

## Not verified

Nothing below could be checked without a runtime.

1. **Replacing the line-of-sight add-on** (highest risk): that the subclass still reads the `TLcyLOSAddOn.` config
   keys, that `TLcyLspLOSAddOn` accepts it (`retrieveAddOnByClass` documents sub-classes, but I do not know what that
   add-on calls), and that nothing it needs is plugged in after priority 4999.
2. **Coverage content:** it needs terrain elevation data. I did not check that this front end loads any by default,
   and I did not check the terrain analysis (TEA) licence.
3. Whether adding a coverage changes the map selection. The code keeps the coverage if the user or Lucy selects it.
4. Creating sites: that the create-layer action adds the layer at once (otherwise a second layer is possible), and
   that dragging and deleting sites behave well with the `TLcdLonLatHeightPoint` subclass.
5. Workspace round trip, including restore of the layer and model through the new codec.
6. Where the entries appear in the action bars and menus.
7. Whether dragging a site, or adding and removing a coverage, changes the workspace "modified" state. The code
   only reports creation and height changes.

Known limitations:

- After loading a workspace no coverage shows until a site is selected.
- Changes the user makes to a coverage's own properties are lost when it is rebuilt (another site selected, save,
  load); the radius goes back to 10 km.
- If the highest-numbered site is deleted, its number is used again.

## Luciad classes and members used

Javadoc paths are relative to `docs/reference/LuciadLightspeed/com/luciad/`. "Declared in" gives the page of an
inherited member. `TLcyLOSAddOn` is also named in the XML exclude entry.

| Class | Members | Javadoc record |
|---|---|---|
| `lucy.ILcyLucyEnv` | `getService`, `addService`, `removeService`, `getWorkspaceManager`, `getCombinedMapManager`, `getUndoManager`, `getUserInterfaceManager` | `lucy/ILcyLucyEnv.html` |
| `lucy.gui.TLcyUserInterfaceManager` | `getActionBarManager` | `lucy/gui/TLcyUserInterfaceManager.html` |
| `lucy.addons.lightspeed.ALcyLspFormatAddOn` | `new ALcyLspFormatAddOn`, `createBaseFormat`, `createFormatWrapper`, `plugInto`, `unplugFrom`, `getLucyEnv` (declared in `lucy.addons.ALcyPreferencesAddOn`), `getPreferences` (declared in `lucy.addons.ALcyPreferencesAddOn`), `getLongPrefix` (declared in `lucy.addons.ALcyPreferencesAddOn`), `getShortPrefix` (declared in `lucy.addons.ALcyPreferencesAddOn`) | `lucy/addons/lightspeed/ALcyLspFormatAddOn.html` |
| `lucy.format.lightspeed.ALcyLspFormat` | type only | `lucy/format/lightspeed/ALcyLspFormat.html` |
| `lucy.format.lightspeed.TLcyLspSafeGuardFormatWrapper` | `new TLcyLspSafeGuardFormatWrapper` | `lucy/format/lightspeed/TLcyLspSafeGuardFormatWrapper.html` |
| `lucy.format.lightspeed.ALcyLspGeneralFormat` | `new ALcyLspGeneralFormat`, `canHandleModel` (declared in `lucy.format.lightspeed.ALcyLspFormat`), `createLayerFactory` (declared in `lucy.format.lightspeed.ALcyLspFormat`) | `lucy/format/lightspeed/ALcyLspGeneralFormat.html` |
| `lucy.gui.ALcyApplicationPaneTool` | `create`, `plugInto`, `unplugFrom`, `setApplicationPaneActive` | `lucy/gui/ALcyApplicationPaneTool.html` |
| `lucy.gui.TLcyActionBarUtil` | `ID_KEY`, `insertInConfiguredActionBars` | `lucy/gui/TLcyActionBarUtil.html` |
| `lucy.map.ILcyGenericMapComponent` | `getMainView` | `lucy/map/ILcyGenericMapComponent.html` |
| `lucy.map.ILcyGenericMapManagerListener` | `onMapAdded`, `onMapRemoved` | `lucy/map/ILcyGenericMapManagerListener.html` |
| `lucy.map.TLcyCombinedMapManager` | `addMapManagerListener`, `removeMapManagerListener` | `lucy/map/TLcyCombinedMapManager.html` |
| `lucy.map.action.lightspeed.TLcyLspCreateLayerAction` | `new TLcyLspCreateLayerAction`, `setDefaultModelDescriptorFactory` (declared in `lucy.map.action.ALcyCreateLayersAction`), `addUndoableListener` (declared in `lucy.map.action.ALcyCreateLayersAction`) | `lucy/map/action/lightspeed/TLcyLspCreateLayerAction.html` |
| `lucy.map.action.lightspeed.TLcyLspSetControllerActiveSettable` | `new TLcyLspSetControllerActiveSettable`, `putValue` | `lucy/map/action/lightspeed/TLcyLspSetControllerActiveSettable.html` |
| `lucy.map.lightspeed.ILcyLspMapComponent` | type only | `lucy/map/lightspeed/ILcyLspMapComponent.html` |
| `lucy.map.lightspeed.TLcyLspMapComponent` | `getMainView`, `retrieveAvailableController` | `lucy/map/lightspeed/TLcyLspMapComponent.html` |
| `lucy.map.lightspeed.TLcyLspMapComponentFactory` | `SELECTION_PAN_CONTROLLER` | `lucy/map/lightspeed/TLcyLspMapComponentFactory.html` |
| `lucy.map.lightspeed.controller.ALcyLspCreateControllerModel` | `new ALcyLspCreateControllerModel`, `setCurrentLayer`, `getLayer`, `create` (declared in `view.lightspeed.controller.manipulation.ALspCreateControllerModel`), `finished` (declared in `view.lightspeed.controller.manipulation.ALspCreateControllerModel`) | `lucy/map/lightspeed/controller/ALcyLspCreateControllerModel.html` |
| `lucy.model.ALcyDefaultModelDescriptorFactory` | `new ALcyDefaultModelDescriptorFactory`, `createDefaultModelDescriptor` | `lucy/model/ALcyDefaultModelDescriptorFactory.html` |
| `lucy.util.ALcyTool` | `getLongPrefix`, `getShortPrefix` | `lucy/util/ALcyTool.html` |
| `lucy.util.language.TLcyLang` | `getStringTranslator` | `lucy/util/language/TLcyLang.html` |
| `lucy.util.properties.ALcyProperties` | `getInt`, `getDouble` | `lucy/util/properties/ALcyProperties.html` |
| `lucy.util.properties.TLcyStringProperties` | `new TLcyStringProperties`, `putInt` (declared in `lucy.util.properties.ALcyProperties`), `putDouble` (declared in `lucy.util.properties.ALcyProperties`) | `lucy/util/properties/TLcyStringProperties.html` |
| `lucy.util.properties.codec.TLcyStringPropertiesCodec` | `new TLcyStringPropertiesCodec`, `encode`, `decode` | `lucy/util/properties/codec/TLcyStringPropertiesCodec.html` |
| `lucy.workspace.ALcyWorkspaceCodec` | type only | `lucy/workspace/ALcyWorkspaceCodec.html` |
| `lucy.workspace.ALcyWorkspaceObjectCodec` | `new ALcyWorkspaceObjectCodec`, `getUID`, `canEncodeObject`, `encodeObject`, `createObject` | `lucy/workspace/ALcyWorkspaceObjectCodec.html` |
| `lucy.workspace.ILcyWorkspaceManagerListener` | `workspaceStatusChanged` | `lucy/workspace/ILcyWorkspaceManagerListener.html` |
| `lucy.workspace.TLcyWorkspaceManager` | `addWorkspaceObjectCodec`, `removeWorkspaceObjectCodec`, `addWorkspaceManagerListener`, `removeWorkspaceManagerListener`, `isEncodingWorkspace`, `isDecodingWorkspace`, `notifyWorkspaceChanged` | `lucy/workspace/TLcyWorkspaceManager.html` |
| `lucy.workspace.TLcyWorkspaceManagerEvent` | `getID`, `STARTING_WORKSPACE_ENCODING`, `STARTING_WORKSPACE_DECODING` | `lucy/workspace/TLcyWorkspaceManagerEvent.html` |
| `lucy.addons.tea.lineofsight.TLcyLOSAddOn` | `new TLcyLOSAddOn`, `createCenterPointShapeProvider` | `lucy/addons/tea/lineofsight/TLcyLOSAddOn.html` |
| `lucy.addons.tea.lineofsight.TLcyLOSManager` | `canAddLOSCoverageFor`, `addLOSCoverage`, `removeLOSCoverage`, `getLOSModel` | `lucy/addons/tea/lineofsight/TLcyLOSManager.html` |
| `lucy.addons.tea.lineofsight.TLcyLOSDomainObject` | `getLOSProperties`, `setLOSProperties` | `lucy/addons/tea/lineofsight/TLcyLOSDomainObject.html` |
| `tea.lightspeed.los.TLspLOSProperties` | `new TLspLOSProperties`, `setRadiusSampleDistances`, `setRadius` | `tea/lightspeed/los/TLspLOSProperties.html` |
| `tea.TLcdCoverageAltitudeMode` | `ABOVE_GROUND_LEVEL` | `tea/TLcdCoverageAltitudeMode.html` |
| `tea.TLcdShapeAltitudeContext` | `new TLcdShapeAltitudeContext` | `tea/TLcdShapeAltitudeContext.html` |
| `model.ILcdModel` | `elementChanged`, `fireCollectedModelChanges`, `addElement`, `NO_EVENT`, `FIRE_LATER` | `model/ILcdModel.html` |
| `model.ILcdModelFactory` | `createModel` | `model/ILcdModelFactory.html` |
| `model.ILcdModelDescriptor` | `getTypeName` | `model/ILcdModelDescriptor.html` |
| `model.ILcdModelListener` | type only | `model/ILcdModelListener.html` |
| `model.TLcd2DBoundsIndexedModel` | `new TLcd2DBoundsIndexedModel`, `elements`, `addElement` | `model/TLcd2DBoundsIndexedModel.html` |
| `model.TLcdModelDescriptor` | `new TLcdModelDescriptor` | `model/TLcdModelDescriptor.html` |
| `reference.TLcdGeodeticReference` | `new TLcdGeodeticReference` | `reference/TLcdGeodeticReference.html` |
| `shape.ILcdPoint` | `getX`, `getY` | `shape/ILcdPoint.html` |
| `shape.shape3D.TLcdLonLatHeightPoint` | `new TLcdLonLatHeightPoint`, `move3D`, `getX`, `getY` | `shape/shape3D/TLcdLonLatHeightPoint.html` |
| `gui.TLcdAWTUtil` | `invokeNowOrLater` | `gui/TLcdAWTUtil.html` |
| `gui.TLcdSymbol` | `new TLcdSymbol`, `FILLED_CIRCLE` | `gui/TLcdSymbol.html` |
| `util.ILcdDisposable` | `dispose` | `util/ILcdDisposable.html` |
| `util.ILcdFireEventMode` | `FIRE_LATER` | `util/ILcdFireEventMode.html` |
| `util.ILcdSelectionListener` | type only | `util/ILcdSelectionListener.html` |
| `util.concurrent.TLcdLockUtil` | `readLock`, `writeLock` | `util/concurrent/TLcdLockUtil.html` |
| `util.concurrent.TLcdLockUtil.Lock` | `close` | `util/concurrent/TLcdLockUtil.Lock.html` |
| `view.ILcdLayer` | type only | `view/ILcdLayer.html` |
| `view.ILcdView` | type only | `view/ILcdView.html` |
| `view.ILcdLayeredListener` | type only | `view/ILcdLayeredListener.html` |
| `view.TLcdDomainObjectContext` | `new TLcdDomainObjectContext`, `getDomainObject`, `getView`, `getModel` | `view/TLcdDomainObjectContext.html` |
| `view.lightspeed.ILspView` | `getLayers`, `addLayeredListener` (declared in `view.ILcdLayered`), `removeLayeredListener` (declared in `view.ILcdLayered`), `addLayerSelectionListener`, `removeLayerSelectionListener`, `addLayerModelListener`, `removeLayerModelListener` | `view/lightspeed/ILspView.html` |
| `view.lightspeed.action.TLspSetControllerAction` | `new TLspSetControllerAction` | `view/lightspeed/action/TLspSetControllerAction.html` |
| `view.lightspeed.controller.manipulation.TLspCreateController` | `new TLspCreateController`, `setStringTranslator`, `addUndoableListener`, `setActionToTriggerAfterCommit` | `view/lightspeed/controller/manipulation/TLspCreateController.html` |
| `view.lightspeed.editor.TLspEditContext` | `getObject` | `view/lightspeed/editor/TLspEditContext.html` |
| `view.lightspeed.layer.ALspSingleLayerFactory` | `new ALspSingleLayerFactory`, `createLayer`, `canCreateLayers` (declared in `view.lightspeed.layer.ILspLayerFactory`) | `view/lightspeed/layer/ALspSingleLayerFactory.html` |
| `view.lightspeed.layer.ILspInteractivePaintableLayer` | type only | `view/lightspeed/layer/ILspInteractivePaintableLayer.html` |
| `view.lightspeed.layer.ILspLayer` | `getModel` (declared in `view.ILcdLayer`), `getSelectedObjects` (declared in `util.ILcdSelection`), `clearSelection` (declared in `view.ILcdLayer`), `selectObject` (declared in `view.ILcdLayer`), `fireCollectedSelectionChanges` (declared in `view.ILcdLayer`), `getSelectionCount` (declared in `util.ILcdSelection`) | `view/lightspeed/layer/ILspLayer.html` |
| `view.lightspeed.layer.ILspLayerFactory` | type only | `view/lightspeed/layer/ILspLayerFactory.html` |
| `view.lightspeed.layer.TLspPaintState` | `REGULAR`, `SELECTED` | `view/lightspeed/layer/TLspPaintState.html` |
| `view.lightspeed.layer.shape.TLspShapeLayerBuilder` | `newBuilder`, `model`, `label`, `selectable`, `bodyEditable`, `bodyStyler`, `build` | `view/lightspeed/layer/shape/TLspShapeLayerBuilder.html` |
| `view.lightspeed.style.ILspWorldElevationStyle` | type only | `view/lightspeed/style/ILspWorldElevationStyle.html` |
| `view.lightspeed.style.ILspWorldElevationStyle.ElevationMode` | `ON_TERRAIN` | `view/lightspeed/style/ILspWorldElevationStyle.ElevationMode.html` |
| `view.lightspeed.style.TLspIconStyle` | `newBuilder` | `view/lightspeed/style/TLspIconStyle.html` |
| `view.lightspeed.style.TLspIconStyle.Builder` | `icon`, `elevationMode`, `build` | `view/lightspeed/style/TLspIconStyle.Builder.html` |
| `view.lightspeed.style.styler.TLspStyler` | `new TLspStyler` | `view/lightspeed/style/styler/TLspStyler.html` |
