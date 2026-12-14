# Observer sites: result

## Summary

All five points are implemented. The workspace compiles with the task's `javac` command (exit 0, 76 source files: the 65 given plus 11 new).
**Nothing was run**: the development license is expired, so add-on loading and all runtime behaviour are unverified.

Nothing was committed.

## Time

- Start: 2026-12-14 18:14:54 +0800
- End: 2026-12-14 18:27:16 +0800
- Elapsed: 742 seconds

## What was built

New package `src/samples/lucy/frontend/mapcentric/observersites/`, config `resources/samples/frontend/mapcentric/observersites/ObserverSitesAddOn.cfg`, and four entries in `map_centric_addons.xml`.

| Point | Lucy mechanism used |
|---|---|
| Add-on + config | `ObserverSitesAddOn extends ALcyPreferencesAddOn` with its own `.cfg`, registered in `map_centric_addons.xml` |
| 1. Action bar | `TLcyLspCreateControllerActiveSettable` per map, with an `ALspCreateControllerModel`, inserted with `TLcyActionBarUtil` into `menuBar` (Edit menu), the map's `toolBar` (Edit menu) and `sideBar` |
| 2. Data and layer | Model format (`ALcyFormatAddOn` + `ALcyGeneralFormat`) and Lightspeed format (`ALcyLspFormatAddOn` + `ALcyLspGeneralFormat` with a layer factory). One `TLcdVectorModel`, created on first use; `view.addModel` lets Lucy build the layer. Names `Site n`, height 30 |
| 3. Line of sight | `TLcyLOSManager` adds/removes coverage for the selected site, radius set to 10 km through `TLspLOSProperties`. `ObserverSiteLOSAddOn extends TLcyLOSAddOn` overrides `createCenterPointShapeProvider()` for the site's height above ground |
| 4. Panel | `ALcyApplicationPaneTool` at the bottom (location 1). Selection syncs both ways; a spinner changes the height and `elementChanged` makes the coverage recompute |
| 5. Workspace | The format's `createModelWorkspaceCodecs()` stores name, lon, lat and height. The coverage is not saved: it is removed before encoding and derived from the selection afterwards |

The visibility computation is Lucy's; none was written here.

Design choices to check:

- The selected site's coverage is the only one this add-on keeps. Deselecting the site removes it.
- After opening a workspace, select a site to see its coverage again (selection is not saved by this add-on).
- If the user deletes the site layer, its sites go with it; the next use starts a new model.
- No map labels, no undo support (not asked).

## MCP calls

Server: `plugin:luciad:luciad`, contract `read-tools/5`, `sourceSdkVersion` 2024.0, build `b-032ba5ca6148455f338084dd185b72eb46493c1f375a87b0ee6bffbeb1ba44ae`, coverage reported as partial.

| Tool | Calls |
|---|---|
| `index_status` | 1 |
| `search_knowledge` | 20 |
| `get_record` | 22 |
| `check_symbols` | 10 |
| `resolve_symbol` | 0 |
| `get_relationships` | 0 |
| **Total** | **53** |

Also one `luciad-sdk` skill invocation.

## Compile attempts

| # | What | Result |
|---|---|---|
| 1 | Task command, all sources | exit 0, no errors |
| 2 | Task command again, after two robustness edits | exit 0, no errors |
| 3 | Extra: `-Xlint:all` on the new files only, output to a scratch folder | exit 0; style warnings only (serial, raw types, unused try resource, missing `jide-*` / `oraclepki` jar paths in the SDK manifest) |

No compile errors, so no fixes. Both full runs print javac's "unchecked or unsafe operations" note; the lint run showed no unchecked warning in the new files.

The two edits between attempts 1 and 2 came from reading the code, not from the compiler: the new model is now watched as soon as it is added, and the panel replaces its list data only when sites are added or removed. They added no new Luciad names.

## Symbol checks

- Final code: 73 Luciad types, 173 names checked, all `EXACT` (table at the end).
- Before writing, `check_symbols` was also used to test candidate names. These came back not `EXACT` and are **not** in the code in that form: `TLspEditContext#getGeoObject`, `#getLayer`; `TLcyWorkspaceManagerEvent#WORKSPACE_ENCODING_STARTED`, `#WORKSPACE_DECODING_STARTED`; `com.luciad.view.ILcdSelectionListener`, `TLcdSelectionChangedEvent` (wrong package); `ILcyWorkspaceManager#addWorkspaceManagerListener`; `ILcyGenericMapComponent#getMapBackgroundColor`; the 4-argument `TLcdSymbol(TLcdSymbol.Symbol, ...)` and `TLcdSymbol.Symbol#FILLED_CIRCLE`; `ILspView#removeLayer(ILspLayer)`. `addService`, `encodeReference` and `addMapManagerListener` without a parameter list were `AMBIGUOUS`; only the last is used, with its exact signature.

## Approved explanations (ideas) found and used

| Record | Topic | Used for |
|---|---|---|
| `2b53df4869cf59b4` | Lucy terrain analysis add-ons | LOS add-on and manager |
| `b286400068378ef9` | LOS coverages use Lightspeed LOS properties | radius |
| `48827888f8a653e4` | LOS in a Lightspeed view | background |
| `edf1c37e2d66f1ee` | Own data format in Lucy | model and layer formats |
| `e5b68076131f75d6` | Workspaces | codec and workspace events |
| `7cf81b4af5ef04ca` | Actions in Lucy action bars | action bar entry |
| `54bfe1245b936ecd` | Own panel and preferences | application pane |
| `cca5839ff00b9f1b` | Selection | two-way selection |
| `3f32b6894cf44fb8` | Threading and locking | read/write locks, EDT |
| `8121e9762a6698c2` | Choosing and configuring add-ons | replacing `TLcyLOSAddOn` by a subclass |
| `e997b0a4b55d2fd8` | Lightspeed labels | read, not used (no labels) |

## Other evidence

- Guides: LOS tutorial `29df117482e25e65`, `55d5716d8d9631f0`; LOS FAQs `0760f88fc354af77`, `f9f41fa7fe83c3fd`; editable format tutorial `85fed0fc9e1f2867`; map-centric bottom panel how-to `958672fb709e4960`; custom addons.xml how-to `6bd89d30cb8b48d0`; training pane locations `0cdef0fce5f647b9`.
- Samples and config: `GeneratedFormat` `c8f83b080bbcc28a`, `GeneratedFormatAddOn` `6966b9bd8c38068f`, `GeneratedLspFormat` `40842ae9c358302c`, `GeneratedLspFormatAddOn` `180de7237f9986e8`, `addons_data.xml` `50fdea0fd59afc8b`, `TLcyLOSAddOn.cfg` `8c4584a5ab70abb1`, `PointTextProviderStyle` `de439ab7943d52f5` (not used).
- Javadoc with behaviour relied on: `TLcyLOSAddOn#createCenterPointShapeProvider` `9d1bf27c4de48da4`, `TLcyLOSManager` `62882bf956144e5e`, `ALcyApplicationPaneTool` `45ccd3e94e01afa4`, `TLcyXMLAddOnLoader` `d21d271fc6110957`.
- From the workspace's own files (not from MCP): the action bar IDs `menuBar`, `toolBar`, `sideBar`, the groups `DefaultGroup`, `MenuGroup`, `ControlsGroup`, and the icon name `visible`.

The installed SDK docs, samples and config were not read directly, nothing was browsed online, and the license was not touched. The compile used the SDK jars on the classpath.

## Not verified

Runtime, all of it. In particular:

1. **LOS add-on replacement.** The how-to says an extension replaces the default add-on. Not verified: that `TLcyLspLOSAddOn` works with the subclass and in this load order, and that the subclass still reads the `TLcyLOSAddOn.` keys of the reused config.
2. **Recompute on height change.** The Javadoc says the center point function is called again when the domain object changes. Whether the 10 km radius survives that recompute is not stated.
3. **Terrain data.** Coverage depends on elevation data on the map; none is configured by this add-on.
4. **Workspace.** Whether the LOS add-on saves an empty LOS layer, and how it behaves on reload, is unknown.
5. **UI placement.** Whether the three action bar entries and the panel appear where intended; the `Edit` menu in the menu bar is assumed. The side bar entry has no icon, so it shows text.
6. **Create controller.** That switching back to the select controller and `finished()` selecting the new site work together.
7. **LOS UI.** Coverage added or deleted by hand through Lucy's LOS tools is not tracked by this add-on. Clicking the coverage itself may deselect the site and so remove it.
8. `map_centric_addons.xml` was checked for well-formedness, not validated against `addons.xsd`.

## Every Luciad class and member used, with its record

Overrides are listed against the class that was checked. `type` is the class itself.

| Class | Members (record ID) |
|---|---|
| `com.luciad.gui.TLcdAWTUtil` | `invokeAndWait(Runnable)` (`af3efd13de4160d1`) |
| `com.luciad.gui.TLcdSymbol` | `TLcdSymbol(int,int,Color)` (`dcc585df5d5a2cef`); `FILLED_CIRCLE` (`ff1904ac9d816b66`) |
| `com.luciad.lucy.ILcyLucyEnv` | `getService(Class)` (`613e7d1ebdf6038d`); `getWorkspaceManager()` (`6d64286cb0bc6673`); `getCombinedMapManager()` (`c8ab4d3580882ad0`); `getUserInterfaceManager()` (`6873a8486918cc2d`); type (`504a6f211b078ea4`) |
| `com.luciad.lucy.addons.ALcyFormatAddOn` | `ALcyFormatAddOn(String,String)` (`4a04d6b59e509d9f`); `createBaseFormat()` (`6e4e556b828b4c3a`); `createFormatWrapper(ALcyFormat)` (`5ec8ab2438f84232`); `getLucyEnv()` (`eb28bc1cd085691e`); `getPreferences()` (`c1a7ef0d090511e7`); `getLongPrefix()` (`5d159947f3f1d644`); `getShortPrefix()` (`ecec6ff57e35764a`) |
| `com.luciad.lucy.addons.ALcyPreferencesAddOn` | `ALcyPreferencesAddOn(String,String)` (`c098fb2b1aefddc8`); `plugInto(ILcyLucyEnv)` (`b8e58eddc28480ab`); `unplugFrom(ILcyLucyEnv)` (`e79a07977660c8da`); `getLongPrefix()` (`5d159947f3f1d644`); `getShortPrefix()` (`ecec6ff57e35764a`); `getPreferences()` (`c1a7ef0d090511e7`) |
| `com.luciad.lucy.addons.lightspeed.ALcyLspFormatAddOn` | `ALcyLspFormatAddOn(String,String)` (`50ad9b92aef1ffb4`); `createBaseFormat()` (`f8f27882e136e59e`); `createFormatWrapper(ALcyLspFormat)` (`fc158bcbd0c4e61b`); `getLucyEnv()` (`eb28bc1cd085691e`); `getLongPrefix()` (`5d159947f3f1d644`); `getShortPrefix()` (`ecec6ff57e35764a`); `getPreferences()` (`c1a7ef0d090511e7`) |
| `com.luciad.lucy.addons.tea.lineofsight.TLcyLOSAddOn` | `createCenterPointShapeProvider()` (`9d1bf27c4de48da4`); `TLcyLOSAddOn()` (`567f8d0800c3fb2f`) |
| `com.luciad.lucy.addons.tea.lineofsight.TLcyLOSDomainObject` | `getLOSProperties()` (`c0d6d591c265e658`); `setLOSProperties(TLspLOSProperties)` (`78cb2d64b8f12451`) |
| `com.luciad.lucy.addons.tea.lineofsight.TLcyLOSManager` | `getLOSModel(TLcyLOSDomainObject)` (`26e75c566b26ac72`); `canAddLOSCoverageFor(TLcdDomainObjectContext)` (`a491a55a5f3be4ee`); `addLOSCoverage(TLcdDomainObjectContext)` (`6d06c3d14a7e6365`); `removeLOSCoverage(TLcdDomainObjectContext)` (`a06f3858a5c42ec0`) |
| `com.luciad.lucy.format.ALcyFormat` | type (`d4c04cb248db3241`) |
| `com.luciad.lucy.format.ALcyGeneralFormat` | `ALcyGeneralFormat(ILcyLucyEnv,String,String,ALcyProperties)` (`8e2122c2a1b47896`); `isModelOfFormat(ILcdModel)` (`19382d9725163be6`); `createModelContentTypeProvider()` (`347b1079dd1e1ae1`); `createModelDecoders()` (`fdcc5b5837cf58c5`); `createModelDecoderFileTypeDescriptors()` (`f2167721b8525f39`); `createGXYLayerTypeProvider()` (`1cf66060eb200850`); `createGXYLayerFactory()` (`a0a07fa61e27dd3a`); `createModelWorkspaceCodecs()` (`240a99300f85449c`); `getLongPrefix()` (`848b02c1e23d2712`) |
| `com.luciad.lucy.format.TLcySafeGuardFormatWrapper` | `TLcySafeGuardFormatWrapper(ALcyFormat)` (`54c16fff4831bafe`) |
| `com.luciad.lucy.format.lightspeed.ALcyLspFormat` | type (`dc97ba028764ecb9`) |
| `com.luciad.lucy.format.lightspeed.ALcyLspGeneralFormat` | `ALcyLspGeneralFormat(ILcyLucyEnv,String,String,ALcyProperties)` (`93580d1fb4c4dee8`); `canHandleModel(ILcdModel)` (`abce2a78cdce3ca6`); `createLayerFactory()` (`a5c09adf533161a5`) |
| `com.luciad.lucy.format.lightspeed.TLcyLspSafeGuardFormatWrapper` | `TLcyLspSafeGuardFormatWrapper(ALcyLspFormat)` (`122c1e730983a325`) |
| `com.luciad.lucy.gui.ALcyApplicationPaneTool` | `create(ALcyProperties,String,String,Supplier)` (`06a367a3f976fa57`); `plugInto(ILcyLucyEnv)` (`87ac70dfb5dd7ddc`); `unplugFrom(ILcyLucyEnv)` (`b2d5250b1cb30924`) |
| `com.luciad.lucy.gui.TLcyActionBarUtil` | `ID_KEY` (`d9ff66deb99eb877`); `insertInConfiguredActionBars(ILcyActiveSettable,Object,TLcyActionBarManager,ALcyProperties,boolean)` (`5a7efcf5c478b297`); `removeFromConfiguredActionBars(ILcyActiveSettable,Object,TLcyActionBarManager,ALcyProperties)` (`c47d46faa4603e9a`) |
| `com.luciad.lucy.gui.TLcyUserInterfaceManager` | `getActionBarManager()` (`4cbeffab5f07a332`) |
| `com.luciad.lucy.map.ILcyGXYLayerTypeProvider` | type (`323474c415918706`) |
| `com.luciad.lucy.map.ILcyGenericMapComponent` | `getMainView()` (`3e357dcdfa8ec70b`) |
| `com.luciad.lucy.map.ILcyGenericMapManagerListener` | `mapManagerChanged(TLcyGenericMapManagerEvent)` (`53fec7798fc37485`) |
| `com.luciad.lucy.map.TLcyCombinedMapManager` | `addMapManagerListener(ILcyGenericMapManagerListener,boolean)` (`6e823f84ebec2387`); `removeMapManagerListener(ILcyGenericMapManagerListener)` (`a4f97fd97fa3c54f`) |
| `com.luciad.lucy.map.TLcyGenericMapManagerEvent` | `getMapComponent()` (`64488ce241381686`); `getId()` (`3a17311d1fd071d2`); `MAP_COMPONENT_ADDED` (`69f1c8100336fae3`); `MAP_COMPONENT_REMOVED` (`04c55c6d47d188d1`); type (`a157415bf8b32178`) |
| `com.luciad.lucy.map.action.lightspeed.TLcyLspCreateControllerActiveSettable` | `createMouseControllerActiveSettable(ALspCreateControllerModel,ILcyLspMapComponent,ILcyLucyEnv)` (`f64b09f564fbd09d`); `putValue(String,Object)` (`3b91b09cc7a165b0`) |
| `com.luciad.lucy.map.lightspeed.ILcyLspMapComponent` | `getMainView()` (`3e357dcdfa8ec70b`) |
| `com.luciad.lucy.model.ALcyFileTypeDescriptor` | type (`7c209330571d4559`) |
| `com.luciad.lucy.model.ILcyModelContentType` | `POINT` (`a8efe3c174c9b3be`) |
| `com.luciad.lucy.model.ILcyModelContentTypeProvider` | `getModelContentType(ILcdModel)` (`a5b935c01902f01f`) |
| `com.luciad.lucy.util.ALcyTool` | `getLongPrefix(Class)` (`723bf9509b78c374`); `getShortPrefix(Class)` (`016e04cd012a613f`) |
| `com.luciad.lucy.util.properties.ALcyProperties` | type (`06c7cce93fafef4e`) |
| `com.luciad.lucy.workspace.ALcyWorkspaceCodec` | type (`ef107500871aaacc`) |
| `com.luciad.lucy.workspace.ALcyWorkspaceObjectCodec` | `getUID()` (`401b255824cac5a0`); `canEncodeObject(ALcyWorkspaceCodec,Object,Object)` (`511dca405ec8e10f`); `encodeObject(ALcyWorkspaceCodec,Object,Object,OutputStream)` (`2c8548192f80a385`); `createObject(ALcyWorkspaceCodec,Object,InputStream)` (`8071577fb3a0d135`) |
| `com.luciad.lucy.workspace.ILcyWorkspaceManagerListener` | `workspaceStatusChanged(TLcyWorkspaceManagerEvent)` (`fda88c884d10e416`) |
| `com.luciad.lucy.workspace.TLcyWorkspaceManager` | `addWorkspaceManagerListener(ILcyWorkspaceManagerListener)` (`6a981407796f5c03`); `removeWorkspaceManagerListener(ILcyWorkspaceManagerListener)` (`b1340d15f40b633e`) |
| `com.luciad.lucy.workspace.TLcyWorkspaceManagerEvent` | `getID()` (`e0e1b57fd3164621`); `STARTING_WORKSPACE_ENCODING` (`99863ef976f3808d`); `STARTING_WORKSPACE_DECODING` (`8984d5a28e28475a`); `WORKSPACE_ENCODING_ENDED` (`f410104e5ee7e0cd`); `WORKSPACE_DECODING_ENDED` (`3ca4f9eef29bffcc`); type (`e726b0a89e8fc208`) |
| `com.luciad.model.ILcdModel` | `getModelDescriptor()` (`2f21c85515d89c2c`); `elements()` (`02856f4ecc0ea01f`); `addElement(Object,int)` (`7596f744f543cd67`); `elementChanged(Object,int)` (`0ba5dc021c012227`); `fireCollectedModelChanges()` (`06a7f3eb8e384517`); `addModelListener(ILcdModelListener)` (`b0edf6db116864f9`); `removeModelListener(ILcdModelListener)` (`e318d564104e41e0`); `NO_EVENT` (`3896440791a83daa`); `FIRE_LATER` (`1e861c59a94a2aa3`); type (`7413ea195489fe1c`) |
| `com.luciad.model.ILcdModelDecoder` | type (`5caf6f081d693614`) |
| `com.luciad.model.ILcdModelListener` | `modelChanged(TLcdModelChangedEvent)` (`a2d6948868bacdbd`) |
| `com.luciad.model.TLcdModelChangedEvent` | type (`e8212931bb88e332`) |
| `com.luciad.model.TLcdModelDescriptor` | `TLcdModelDescriptor(String,String,String)` (`df47099ff06d70bf`) |
| `com.luciad.model.TLcdVectorModel` | `TLcdVectorModel(ILcdModelReference,ILcdModelDescriptor)` (`c2bed9a7a0c652f2`) |
| `com.luciad.reference.TLcdGeodeticReference` | `TLcdGeodeticReference()` (`7ff5ffb87327d43a`) |
| `com.luciad.shape.ILcdPoint` | type (`53424297afe02f06`) |
| `com.luciad.shape.shape2D.TLcdLonLatPoint` | `TLcdLonLatPoint(double,double)` (`9a6ef1908fd7c558`); `getX()` (`266e94d8d48fcd2c`); `getY()` (`299df35790e88161`); `equals(Object)` (`b9b788158569e1f7`); `hashCode()` (`4a3d2c5e95396a10`) |
| `com.luciad.shape.shape3D.TLcdLonLatHeightPoint` | `TLcdLonLatHeightPoint(double,double,double)` (`3d729967bb7432f3`) |
| `com.luciad.tea.TLcdCoverageAltitudeMode` | `ABOVE_GROUND_LEVEL` (`65849bd1ccd4f99a`) |
| `com.luciad.tea.TLcdShapeAltitudeContext` | `TLcdShapeAltitudeContext(T,TLcdCoverageAltitudeMode)` (`1e6c304d4f49000c`) |
| `com.luciad.tea.lightspeed.los.TLspLOSProperties` | `TLspLOSProperties(TLspLOSProperties)` (`01b3a5f27ad8ed0b`); `setRadius(double)` (`e219d4f58455c29a`); type (`6efe808c259185ab`) |
| `com.luciad.util.ILcdDisposable` | `dispose()` (`9c048ce741a88927`) |
| `com.luciad.util.ILcdFireEventMode` | `FIRE_LATER` (`578a4c6e83a2c5d0`) |
| `com.luciad.util.ILcdSelection` | `getSelectedObjects()` (`0eb194e3161a3664`) |
| `com.luciad.util.ILcdSelectionListener` | `selectionChanged(TLcdSelectionChangedEvent)` (`08644eb15b3610de`) |
| `com.luciad.util.TLcdSelectionChangedEvent` | `getSelection()` (`ec3f054cb3beda6a`) |
| `com.luciad.util.concurrent.TLcdLockUtil` | `readLock(Object)` (`3476bea4b50ad7d7`); `writeLock(Object)` (`068c9ba7bcb5119f`) |
| `com.luciad.util.concurrent.TLcdLockUtil.Lock` | type (`8fe993b9cdb2e428`) |
| `com.luciad.view.ILcdLayer` | `getModel()` (`2fd4562e67a30b0d`); type (`5847aabf584d62d0`) |
| `com.luciad.view.ILcdLayeredListener` | `layeredStateChanged(TLcdLayeredEvent)` (`79b5c5e68c3e1e62`) |
| `com.luciad.view.ILcdView` | type (`32d424c5216999bd`) |
| `com.luciad.view.TLcdDomainObjectContext` | `TLcdDomainObjectContext(Object,ILcdModel,ILcdLayer,ILcdView)` (`48f79236695e6e0f`); `getDomainObject()` (`eb50ca3ee4ad26b9`); `getModel()` (`8d28a3a281304f56`); `getView()` (`8371f102f121e704`) |
| `com.luciad.view.TLcdLayeredEvent` | type (`dd13e6c72465e467`) |
| `com.luciad.view.gxy.ILcdGXYLayerFactory` | type (`68588228da534a4f`) |
| `com.luciad.view.lightspeed.ILspView` | `addLayerSelectionListener(ILcdSelectionListener)` (`76bdd8dbd45420c7`); `removeLayerSelectionListener(ILcdSelectionListener)` (`d532604f34facf41`); `addLayeredListener(ILcdLayeredListener)` (`40afce222b52f976`); `removeLayeredListener(ILcdLayeredListener)` (`e3d3b753227bf95f`); `addModel(ILcdModel)` (`334801b5c08581f0`); `getLayers()` (`adb054a33a9a457c`); type (`4d1291bc3a404674`) |
| `com.luciad.view.lightspeed.controller.manipulation.ALspCreateControllerModel` | `getLayer(ILspView)` (`178b19a4f729fd7e`); `create(ILspView,ILspLayer)` (`3d6c0596059b2268`); `finished(TLspEditContext)` (`8037770bbe14a362`) |
| `com.luciad.view.lightspeed.editor.TLspEditContext` | `getObject()` (`ffd0e578f1c93e52`) |
| `com.luciad.view.lightspeed.layer.ALspSingleLayerFactory` | `createLayer(ILcdModel)` (`4d378f38ff3e567d`); `canCreateLayers(ILcdModel)` (`120c52f9c7a647bc`) |
| `com.luciad.view.lightspeed.layer.ILspInteractivePaintableLayer` | type (`d0f452cf4b44f92e`) |
| `com.luciad.view.lightspeed.layer.ILspLayer` | `getModel()` (`2fd4562e67a30b0d`); `setVisible(boolean)` (`13e8b842d54c0356`); `clearSelection(int)` (`38019c05b81460ee`); `selectObject(Object,boolean,int)` (`7f82be663640c7c7`); `fireCollectedSelectionChanges()` (`fc81350b14c8caff`); `getSelectedObjects()` (`0eb194e3161a3664`) |
| `com.luciad.view.lightspeed.layer.ILspLayer.LayerType` | `INTERACTIVE` (`5a8225521f8891d7`) |
| `com.luciad.view.lightspeed.layer.ILspLayerFactory` | type (`61c19b299a65ccfe`) |
| `com.luciad.view.lightspeed.layer.TLspPaintState` | `REGULAR` (`0eece0ec819a8afe`); `SELECTED` (`6f560de69e3d9c48`) |
| `com.luciad.view.lightspeed.layer.shape.TLspShapeLayerBuilder` | `newBuilder()` (`1a15b82eb5258c01`); `model(ILcdModel)` (`f4dcf37908399e01`); `label(String)` (`ba5a7220eb16ade3`); `layerType(ILspLayer.LayerType)` (`0d63c51cd0d17abe`); `selectable(boolean)` (`69c5e0757dccdc10`); `bodyEditable(boolean)` (`0e386facb7c659c9`); `bodyStyles(TLspPaintState,ALspStyle...)` (`6fecd90f07d3b538`); `build()` (`521ec56eaecd04f4`) |
| `com.luciad.view.lightspeed.style.TLspIconStyle` | `newBuilder()` (`ae2cf368157576b0`) |
| `com.luciad.view.lightspeed.style.TLspIconStyle.Builder` | `icon(ILcdIcon)` (`aa6e9fadb55562d0`); `build()` (`0eea3312da04300a`) |
