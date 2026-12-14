# Observer sites add-on: run report

The five points are implemented and the whole workspace compiles. **Nothing was run** (the development licence has expired), so all behaviour is unverified at runtime.

## Time

Start 2026-12-14 15:11:44, end 2026-12-14 15:26:53 (local time). **Elapsed: 909 s** (about 15 min).

## What was changed (not committed)

- New, `src/samples/lucy/observersites/`: 11 Java files.
- New, `resources/samples/frontend/mapcentric/observersites/`: `ObserverSitesModelAddOn.cfg`, `ObserverSitesAddOn.cfg`.
- Changed: `resources/samples/frontend/mapcentric/map_centric_addons.xml` (three add-on entries).
- Build output only (git-ignored): `sources.txt`, `classes/`.

| Point | Lucy mechanism used |
|---|---|
| 1. Action bar | `TLcyLspCreateControllerActiveSettable` around an `ALcyLspCreateControllerModel`, placed in menu and toolbar with `TLcyActionBarUtil.insertInConfiguredActionBars` and the `.cfg` |
| 2. Data | `ALcyFormatAddOn` + `ALcyFileFormat` (model), `ALcyLspFormatAddOn` + `ALcyLspStyleFormat` (layer), `TLcyLspCreateLayerAction` creates the model on first use |
| 3. Line of sight | `TLcyLOSManager` adds the coverage and sets a 10 km radius; a `TLcyLOSAddOn` subclass overrides `createCenterPointShapeProvider` so the observer is at the site's height above ground |
| 4. Panel | `ALcyApplicationPaneTool`; layer selection listener one way, `ILcdLayer.selectObject` the other; height edits go through `elementChanged` |
| 5. Workspace | `TLcyMutableFileFormatWrapper` (auto-save) with an `.obs` codec that stores name, position and height |

## Verification performed

- `javac` over all 76 source files with the task's command (javac 21.0.5).
- `check_symbols` on the Luciad imports and members of the finished files. All resolve `EXACT` (table below). 14 first-pass queries came back ambiguous or unknown because I had left out parameter lists or named the wrong owner type; each was re-queried correctly. None required a code change.
- Usage rules applied from the records: model read/write locks and `fireCollectedModelChanges` outside the lock; LOS manager on the event thread and a lock on the LOS model; encoder updates the model's source name on export; customizable stylers for body and label.
- The add-ons XML parses, and the classes and config files it names exist.
- Not run, and no licence workaround tried.

### Compile attempts

| # | When | Result |
|---|---|---|
| 1 | After implementing | exit 0 |
| 2 | Same sources with `-Xlint:unchecked`, to locate the "unchecked" note | 28 warnings, none in `observersites` |
| 3 | After the first full symbol check | exit 0 |
| 4 | After adding the toolbar icon | exit 0 |
| 5 | After re-checking the edited file | exit 0 |

Compile errors: none, so no fixes.

Order slips against the skill: compile 1 ran before the symbol check, and compile 4 ran before the check of that edit. Compiles 3 and 5 repeat them in the right order.

## MCP calls (SDK 2024.0, build `b-032ba5ca6148455f338084dd185b72eb46493c1f375a87b0ee6bffbeb1ba44ae`, coverage partial)

| Tool | Calls |
|---|---|
| `index_status` | 1 |
| `search_knowledge` | 25 |
| `get_record` | 21 |
| `resolve_symbol` | 1 |
| `check_symbols` | 13 |
| `get_relationships` | 0 |
| **Total** | **61** |

Luciad evidence came only from the MCP server. The SDK jars were used on the `javac` classpath only; no SDK docs, samples or config were opened, and nothing was browsed. Outside this folder I read only my own saved MCP results and session transcript (to extract record IDs and call counts), and listed the shared notes folder (empty).

## Approved explanations

Fetched and used:

| Record | Idea |
|---|---|
| `8121e9762a6698c2` | Add-on plug-in and lifecycle |
| `2b53df4869cf59b4` | Which TEA add-ons exist, including line of sight |
| `b286400068378ef9` | Change coverage settings by setting a new `TLspLOSProperties` |
| `e5b68076131f75d6` | What a workspace stores and how |
| `edf1c37e2d66f1ee` | What format support covers beyond decoding |
| `7cf81b4af5ef04ca` | Action bar items and `TLcyActionBarManager` |
| `54bfe1245b936ecd` | Application panes and dockable panels |
| `cca5839ff00b9f1b` | Selection on layers |

Seen in search results only (not fetched): `3f32b6894cf44fb8`, `2648a698e2b5cafa` (threading and locks), `88fc03fefd7efd0d` (create controllers), `9343650e1dc678a4` (editable format), `7d176f92b47a9c31` (layer order), `465aa50272b70e48` (toolbar group order), `e997b0a4b55d2fd8`, `9d5e53be28ec0b21`, `d820de268752a7b4`, `c76aa1b2f85f9224`, `7764086e8b84d4d0`.

## Other evidence relied on

- Add-on customization guide `6bd89d30cb8b48d0` (a subclass replaces the default add-on).
- Trajectory sample add-on, formats, create controller model and styler: `77ffcad5fac303db`, `b2a6e2f9cdc1a57e`, `7ebb294db5b382fa`, `29eeec6168933527`, `7ccced5aff3b1215`, `9c3e2871dc55b08d`.
- Config keys: `fc3be9ca403964f1`, `e4786f7cda698371`, `8c4584a5ab70abb1`, `46c304a318f1b223`, `dee27ac8ac1699cb`, and the workspace's own `.cfg` files.

## Could not verify

- **All runtime behaviour.** In particular whether the buttons, panel and coverage appear.
- **Line of sight:** it needs terrain elevation in the session; whether the 10 km radius survives the recalculation after a height change; whether `TLcyLOSAddOn.cfg` keys and the default-replacement behave for my subclass in this add-ons list.
- **Workspace:** whether the file wrapper hands the codec plain file paths (the codec assumes so), and whether the LOS add-on saves coverages itself. If it does, a restored coverage of the formerly selected site could stay until that site is selected and deselected again.
- **UI:** the map-centric menu bar is hidden by default (F2), so the menu entry may only show after that. Menu and group names are my choice. The panel toggle has no toolbar icon; the create button's icon is set in code.
- **Config keys** `applicationPane.activeSettable.toolBar.*` follow the usual action bar pattern but no record shows them.

## Known limitations

- The existing side bar builds a "New Layer" entry for every format, so a user can also create a second "Observer sites" layer that way. The create button reuses the first one and the panel lists the sites of all of them, but this is looser than "one model".
- Height changes cannot be undone.

## Luciad classes and members used

Record IDs as returned by `check_symbols`. Package prefix `com.luciad.` is left out.

### Classes (72)

| Name | Record |
|---|---|
| `gui.TLcdIconFactory` | `b7d3d5b854e7959e` |
| `gui.TLcdSymbol` | `92583fd1701218c3` |
| `lucy.ILcyLucyEnv` | `504a6f211b078ea4` |
| `lucy.addons.ALcyFormatAddOn` | `7cd36cc54d9e1779` |
| `lucy.addons.lightspeed.ALcyLspFormatAddOn` | `d9c5e25ae9df3a01` |
| `lucy.addons.tea.lineofsight.TLcyLOSAddOn` | `8dadf195644d6688` |
| `lucy.addons.tea.lineofsight.TLcyLOSDomainObject` | `d7b9f7dce8e59722` |
| `lucy.addons.tea.lineofsight.TLcyLOSManager` | `62882bf956144e5e` |
| `lucy.format.ALcyFileFormat` | `91a3fc52628f6a25` |
| `lucy.format.ALcyFormat` | `d4c04cb248db3241` |
| `lucy.format.TLcyMutableFileFormatWrapper` | `71f27a34aa74996a` |
| `lucy.format.TLcySafeGuardFormatWrapper` | `75191d9ddbb8e045` |
| `lucy.format.lightspeed.ALcyLspFormat` | `dc97ba028764ecb9` |
| `lucy.format.lightspeed.ALcyLspStyleFormat` | `5422dffe2e0e86eb` |
| `lucy.format.lightspeed.TLcyLspSafeGuardFormatWrapper` | `9d3d8082e43c9673` |
| `lucy.gui.ALcyApplicationPaneTool` | `45ccd3e94e01afa4` |
| `lucy.gui.ILcyActiveSettable` | `f74855c231ee54ae` |
| `lucy.gui.TLcyActionBarUtil` | `7f865d71865c7925` |
| `lucy.map.ILcyGXYLayerTypeProvider` | `323474c415918706` |
| `lucy.map.ILcyGenericMapManagerListener` | `8fd20966a5008ff2` |
| `lucy.map.action.lightspeed.TLcyLspCreateControllerActiveSettable` | `3a393e8548dd52bf` |
| `lucy.map.action.lightspeed.TLcyLspCreateLayerAction` | `34c3efe8bc3b002a` |
| `lucy.map.lightspeed.ILcyLspMapComponent` | `2a3125bce03fc4c0` |
| `lucy.map.lightspeed.controller.ALcyLspCreateControllerModel` | `43cfa97b82681447` |
| `lucy.model.ALcyDefaultModelDescriptorFactory` | `3f807b08d56bb81a` |
| `lucy.model.ILcyModelContentType` | `003879a6e67f845d` |
| `lucy.model.ILcyModelContentTypeProvider` | `0a278fc07e229485` |
| `lucy.util.ALcyTool` | `6f8d89bdb7290d38` |
| `lucy.util.properties.ALcyProperties` | `06c7cce93fafef4e` |
| `model.ILcdModel` | `7413ea195489fe1c` |
| `model.ILcdModelDecoder` | `5caf6f081d693614` |
| `model.ILcdModelDescriptor` | `fba5cafaea837571` |
| `model.ILcdModelEncoder` | `b6762decc496a759` |
| `model.ILcdModelFactory` | `c56577f6cd297726` |
| `model.ILcdModelListener` | `dc2eac2456b7a95f` |
| `model.TLcdModelDescriptor` | `ec51381a6223ce25` |
| `model.TLcdVectorModel` | `295191a3e60b1a91` |
| `reference.TLcdGeodeticReference` | `324fb74a76356f4a` |
| `shape.ILcdPoint` | `53424297afe02f06` |
| `shape.shape3D.TLcdLonLatHeightPoint` | `2c4d3f817421af99` |
| `tea.TLcdCoverageAltitudeMode` | `b91fed28eb5f5ca1` |
| `tea.TLcdShapeAltitudeContext` | `a291e1b2065c6890` |
| `tea.lightspeed.los.TLspLOSProperties` | `6efe808c259185ab` |
| `util.ILcdDisposable` | `200acd69beee9644` |
| `util.ILcdFilter` | `671bc2e4f14214d3` |
| `util.ILcdFireEventMode` | `eaeaf8fe2ca41e7b` |
| `util.ILcdSelectionListener` | `89e83fe748137794` |
| `util.TLcdSelectionChangedEvent` | `6efe563e6c3c047a` |
| `util.concurrent.TLcdLockUtil` | `c7f7fd28e56b2382` |
| `util.concurrent.TLcdLockUtil.Lock` | `8fe993b9cdb2e428` |
| `view.ILcdLayer` | `5847aabf584d62d0` |
| `view.ILcdLayerTreeNode` | `7c73089019520a1b` |
| `view.ILcdLayeredListener` | `94ce1fad61107874` |
| `view.ILcdView` | `32d424c5216999bd` |
| `view.TLcdDomainObjectContext` | `4af6857c3c9c83f0` |
| `view.TLcdLayerTreeNodeUtil` | `b0d6dd2ecd1f2eaa` |
| `view.TLcdLayeredEvent` | `dd13e6c72465e467` |
| `view.gxy.ILcdGXYLayerFactory` | `68588228da534a4f` |
| `view.lightspeed.ILspView` | `4d1291bc3a404674` |
| `view.lightspeed.layer.ALspSingleLayerFactory` | `cd07ce40990e2946` |
| `view.lightspeed.layer.ILspInteractivePaintableLayer` | `d0f452cf4b44f92e` |
| `view.lightspeed.layer.ILspLayer` | `0118fabd502707e5` |
| `view.lightspeed.layer.ILspLayer.LayerType` | `8ae2e7bd546bf67c` |
| `view.lightspeed.layer.ILspLayerFactory` | `61c19b299a65ccfe` |
| `view.lightspeed.layer.TLspPaintState` | `d304c95dc67df2a0` |
| `view.lightspeed.layer.shape.TLspShapeLayerBuilder` | `4afd2cd822324571` |
| `view.lightspeed.style.ILspWorldElevationStyle` | `75f1569e793edac7` |
| `view.lightspeed.style.ILspWorldElevationStyle.ElevationMode` | `2a6dceee85008fe2` |
| `view.lightspeed.style.TLspIconStyle` | `150a3719ab1dea5f` |
| `view.lightspeed.style.TLspTextStyle` | `befc0fb89c7b9e58` |
| `view.lightspeed.style.styler.ALspLabelStyler` | `4512b2c0954ad61f` |
| `view.lightspeed.style.styler.TLspCustomizableStyler` | `3595106ca1bcd920` |

### Members (153)

| Name | Record |
|---|---|
| `gui.TLcdIconFactory#DRAW_POINT_ICON` | `2fcdc1a06c05c6b0` |
| `gui.TLcdIconFactory#create(String)` | `6ae41eca1c009633` |
| `gui.TLcdSymbol#FILLED_CIRCLE` | `ff1904ac9d816b66` |
| `gui.TLcdSymbol#TLcdSymbol(int,int,Color,Color)` | `f606be7cd2ee3c51` |
| `lucy.ILcyLucyEnv#getCombinedMapManager()` | `c8ab4d3580882ad0` |
| `lucy.ILcyLucyEnv#getService(Class)` | `613e7d1ebdf6038d` |
| `lucy.ILcyLucyEnv#getUndoManager()` | `7bba164797e1bca2` |
| `lucy.ILcyLucyEnv#getUserInterfaceManager()` | `6873a8486918cc2d` |
| `lucy.ILcyLucyEnv#retrieveAddOnByClass(Class)` | `da3417af87ec313e` |
| `lucy.addons.ALcyFormatAddOn#ALcyFormatAddOn(String,String)` | `4a04d6b59e509d9f` |
| `lucy.addons.ALcyFormatAddOn#createBaseFormat()` | `6e4e556b828b4c3a` |
| `lucy.addons.ALcyFormatAddOn#createFormatWrapper(ALcyFormat)` | `5ec8ab2438f84232` |
| `lucy.addons.ALcyFormatAddOn#getFormat()` | `a06ea6cd5747177a` |
| `lucy.addons.ALcyPreferencesAddOn#getLongPrefix()` | `5d159947f3f1d644` |
| `lucy.addons.ALcyPreferencesAddOn#getLucyEnv()` | `eb28bc1cd085691e` |
| `lucy.addons.ALcyPreferencesAddOn#getPreferences()` | `c1a7ef0d090511e7` |
| `lucy.addons.ALcyPreferencesAddOn#getShortPrefix()` | `ecec6ff57e35764a` |
| `lucy.addons.lightspeed.ALcyLspFormatAddOn#ALcyLspFormatAddOn(String,String)` | `50ad9b92aef1ffb4` |
| `lucy.addons.lightspeed.ALcyLspFormatAddOn#createBaseFormat()` | `f8f27882e136e59e` |
| `lucy.addons.lightspeed.ALcyLspFormatAddOn#createFormatWrapper(ALcyLspFormat)` | `fc158bcbd0c4e61b` |
| `lucy.addons.lightspeed.ALcyLspFormatAddOn#plugInto(ILcyLucyEnv)` | `b67a713e4d68595a` |
| `lucy.addons.lightspeed.ALcyLspFormatAddOn#unplugFrom(ILcyLucyEnv)` | `4758f721aba98c5f` |
| `lucy.addons.tea.lineofsight.TLcyLOSAddOn#TLcyLOSAddOn()` | `567f8d0800c3fb2f` |
| `lucy.addons.tea.lineofsight.TLcyLOSAddOn#createCenterPointShapeProvider()` | `9d1bf27c4de48da4` |
| `lucy.addons.tea.lineofsight.TLcyLOSDomainObject#getDomainObjectContext()` | `29148914289778f3` |
| `lucy.addons.tea.lineofsight.TLcyLOSDomainObject#getLOSProperties()` | `c0d6d591c265e658` |
| `lucy.addons.tea.lineofsight.TLcyLOSDomainObject#setLOSProperties(TLspLOSProperties)` | `78cb2d64b8f12451` |
| `lucy.addons.tea.lineofsight.TLcyLOSManager#addLOSCoverage(TLcdDomainObjectContext)` | `6d06c3d14a7e6365` |
| `lucy.addons.tea.lineofsight.TLcyLOSManager#canAddLOSCoverageFor(TLcdDomainObjectContext)` | `a491a55a5f3be4ee` |
| `lucy.addons.tea.lineofsight.TLcyLOSManager#getLOSModel(TLcyLOSDomainObject)` | `26e75c566b26ac72` |
| `lucy.addons.tea.lineofsight.TLcyLOSManager#removeLOSCoverage(TLcdDomainObjectContext)` | `a06f3858a5c42ec0` |
| `lucy.format.ALcyFileFormat#ALcyFileFormat(ILcyLucyEnv,String,String,ALcyProperties)` | `2baa6b86df09eb2f` |
| `lucy.format.ALcyFormat#createDefaultModelDescriptorFactories()` | `569738afd0637988` |
| `lucy.format.ALcyFormat#createGXYLayerFactory()` | `a0a07fa61e27dd3a` |
| `lucy.format.ALcyFormat#createGXYLayerTypeProvider()` | `1cf66060eb200850` |
| `lucy.format.ALcyFormat#createModelContentTypeProvider()` | `347b1079dd1e1ae1` |
| `lucy.format.ALcyFormat#createModelDecoders()` | `fdcc5b5837cf58c5` |
| `lucy.format.ALcyFormat#createModelEncoders()` | `14e4d6a70fdb9e0d` |
| `lucy.format.ALcyFormat#createModelFactory()` | `9ed9469187a8916f` |
| `lucy.format.ALcyFormat#isModelOfFormat(ILcdModel)` | `19382d9725163be6` |
| `lucy.format.TLcyMutableFileFormatWrapper#TLcyMutableFileFormatWrapper(ALcyFormat,boolean,boolean)` | `d485e7c2ef0867a6` |
| `lucy.format.TLcySafeGuardFormatWrapper#TLcySafeGuardFormatWrapper(ALcyFormat)` | `54c16fff4831bafe` |
| `lucy.format.lightspeed.ALcyLspStyleFormat#ALcyLspStyleFormat(ILcyLucyEnv,String,String,ALcyProperties,ILcdFilter)` | `321d807a63fec957` |
| `lucy.format.lightspeed.ALcyLspStyleFormat#createLayerFactoryImpl()` | `a706879eb4a10e1c` |
| `lucy.format.lightspeed.TLcyLspSafeGuardFormatWrapper#TLcyLspSafeGuardFormatWrapper(ALcyLspFormat)` | `122c1e730983a325` |
| `lucy.gui.ALcyApplicationPaneTool#create(ALcyProperties,String,String,Supplier)` | `06a367a3f976fa57` |
| `lucy.gui.ALcyApplicationPaneTool#plugInto(ILcyLucyEnv)` | `87ac70dfb5dd7ddc` |
| `lucy.gui.ALcyApplicationPaneTool#unplugFrom(ILcyLucyEnv)` | `b2d5250b1cb30924` |
| `lucy.gui.ILcyActiveSettable#SMALL_ICON` | `52b3eeb2f20e71b9` |
| `lucy.gui.ILcyActiveSettable#putValue(String,Object)` | `8091064d2fd614a1` |
| `lucy.gui.TLcyActionBarUtil#ID_KEY` | `d9ff66deb99eb877` |
| `lucy.gui.TLcyActionBarUtil#insertInConfiguredActionBars(ILcyActiveSettable,Object,TLcyActionBarManager,ALcyProperties)` | `ee8de5c76164e0e1` |
| `lucy.gui.TLcyUserInterfaceManager#getActionBarManager()` | `4cbeffab5f07a332` |
| `lucy.map.ILcyGenericMapComponent#getMainView()` | `3e357dcdfa8ec70b` |
| `lucy.map.ILcyGenericMapManagerListener#onMapAdded(Class,Consumer)` | `551a26b7841d53af` |
| `lucy.map.TLcyCombinedMapManager#addMapManagerListener(ILcyGenericMapManagerListener,boolean)` | `6e823f84ebec2387` |
| `lucy.map.TLcyCombinedMapManager#removeMapManagerListener(ILcyGenericMapManagerListener)` | `a4f97fd97fa3c54f` |
| `lucy.map.action.ALcyCreateLayersAction#addUndoableListener(ILcdUndoableListener)` | `629ee35c6014c38e` |
| `lucy.map.action.lightspeed.TLcyLspCreateControllerActiveSettable#createMouseControllerActiveSettable(ALspCreateControllerModel,ILcyLspMapComponent,ILcyLucyEnv)` | `f64b09f564fbd09d` |
| `lucy.map.action.lightspeed.TLcyLspCreateLayerAction#TLcyLspCreateLayerAction(ALcyFormat,ILcyGenericMapComponent)` | `1d8a6a64d4d4e7a6` |
| `lucy.map.lightspeed.controller.ALcyLspCreateControllerModel#ALcyLspCreateControllerModel(ILcyLspMapComponent,TLcyLspCreateLayerAction)` | `b393ff3b0a3a657d` |
| `lucy.map.lightspeed.controller.ALcyLspCreateControllerModel#getCurrentLayer()` | `2239d32e1bf41e08` |
| `lucy.map.lightspeed.controller.ALcyLspCreateControllerModel#getLayer(ILspView)` | `3627061b49dfb6c8` |
| `lucy.map.lightspeed.controller.ALcyLspCreateControllerModel#setCurrentLayer(ILspInteractivePaintableLayer)` | `4226c0eba2da029c` |
| `lucy.model.ALcyDefaultModelDescriptorFactory#createDefaultModelDescriptor()` | `c3f6b378ac38d8d4` |
| `lucy.model.ILcyModelContentType#POINT` | `a8efe3c174c9b3be` |
| `lucy.model.ILcyModelContentTypeProvider#getModelContentType(ILcdModel)` | `a5b935c01902f01f` |
| `lucy.util.ALcyTool#getLongPrefix(Class)` | `723bf9509b78c374` |
| `lucy.util.ALcyTool#getShortPrefix(Class)` | `016e04cd012a613f` |
| `model.ALcdModel#addModelListener(ILcdModelListener)` | `6b6d734e28a17a04` |
| `model.ALcdModel#elementChanged(Object,int)` | `4ba8d8e07a921916` |
| `model.ALcdModel#fireCollectedModelChanges()` | `6001e781e3d779bb` |
| `model.ILcdModel#FIRE_LATER` | `1e861c59a94a2aa3` |
| `model.ILcdModel#NO_EVENT` | `3896440791a83daa` |
| `model.ILcdModel#addElement(Object,int)` | `7596f744f543cd67` |
| `model.ILcdModel#addModelListener(ILcdModelListener)` | `b0edf6db116864f9` |
| `model.ILcdModel#elementChanged(Object,int)` | `0ba5dc021c012227` |
| `model.ILcdModel#elements()` | `02856f4ecc0ea01f` |
| `model.ILcdModel#fireCollectedModelChanges()` | `06a7f3eb8e384517` |
| `model.ILcdModel#getModelDescriptor()` | `2f21c85515d89c2c` |
| `model.ILcdModel#removeModelListener(ILcdModelListener)` | `e318d564104e41e0` |
| `model.ILcdModelDecoder#canDecodeSource(String)` | `503e5961130d7592` |
| `model.ILcdModelDecoder#decode(String)` | `c25a7ba071c4a12b` |
| `model.ILcdModelDecoder#getDisplayName()` | `4549ad176bde6df3` |
| `model.ILcdModelDescriptor#getSourceName()` | `e7ff38d6c01272f9` |
| `model.ILcdModelDescriptor#getTypeName()` | `c7d0b86b01230ab8` |
| `model.ILcdModelEncoder#canExport(ILcdModel,String)` | `9af73f5d6ca12e03` |
| `model.ILcdModelEncoder#canSave(ILcdModel)` | `b4bc14efe9fc0652` |
| `model.ILcdModelEncoder#export(ILcdModel,String)` | `9668e714c2bca7ce` |
| `model.ILcdModelEncoder#save(ILcdModel)` | `40904f336068cb1c` |
| `model.ILcdModelFactory#createModel(ILcdModelDescriptor,ILcdModelReference)` | `9318927902e9fe87` |
| `model.ILcdModelListener#modelChanged(TLcdModelChangedEvent)` | `a2d6948868bacdbd` |
| `model.TLcdModelDescriptor#TLcdModelDescriptor(String,String,String)` | `df47099ff06d70bf` |
| `model.TLcdModelDescriptor#setSourceName(String)` | `9599fdb04a4588fb` |
| `model.TLcdVectorModel#TLcdVectorModel(ILcdModelReference,ILcdModelDescriptor)` | `c2bed9a7a0c652f2` |
| `model.TLcdVectorModel#addElement(Object,int)` | `d24fb05cb8b66ced` |
| `model.TLcdVectorModel#elements()` | `46eb4bbb8a9b378d` |
| `reference.TLcdGeodeticReference#TLcdGeodeticReference()` | `7ff5ffb87327d43a` |
| `shape.ILcdPoint#getX()` | `b830f3b5e9cddcb7` |
| `shape.ILcdPoint#getY()` | `8ca6b8cbf26a7921` |
| `shape.ILcdPoint#getZ()` | `f98c3a06fb28319c` |
| `shape.shape3D.TLcdLonLatHeightPoint#TLcdLonLatHeightPoint(double,double,double)` | `3d729967bb7432f3` |
| `shape.shape3D.TLcdLonLatHeightPoint#getX()` | `2bef56fab4176d08` |
| `shape.shape3D.TLcdLonLatHeightPoint#getY()` | `f39ba1b580109dfb` |
| `shape.shape3D.TLcdLonLatHeightPoint#move3D(double,double,double)` | `9fe0a813b7aaa4a9` |
| `tea.TLcdCoverageAltitudeMode#ABOVE_GROUND_LEVEL` | `65849bd1ccd4f99a` |
| `tea.TLcdShapeAltitudeContext#TLcdShapeAltitudeContext(T,TLcdCoverageAltitudeMode)` | `1e6c304d4f49000c` |
| `tea.lightspeed.los.TLspLOSProperties#TLspLOSProperties(TLspLOSProperties)` | `01b3a5f27ad8ed0b` |
| `tea.lightspeed.los.TLspLOSProperties#getRadius()` | `8daf56069a8f9695` |
| `tea.lightspeed.los.TLspLOSProperties#setRadius(double)` | `e219d4f58455c29a` |
| `util.ILcdDisposable#dispose()` | `9c048ce741a88927` |
| `util.ILcdFilter#accept(T)` | `239ce4fa9620b299` |
| `util.ILcdFireEventMode#FIRE_LATER` | `578a4c6e83a2c5d0` |
| `util.ILcdSelection#selectedObjects()` | `550754ba1218f660` |
| `util.ILcdSelectionListener#selectionChanged(TLcdSelectionChangedEvent)` | `08644eb15b3610de` |
| `util.TLcdSelectionChangedEvent#getSelection()` | `ec3f054cb3beda6a` |
| `util.concurrent.TLcdLockUtil#readLock(Object)` | `3476bea4b50ad7d7` |
| `util.concurrent.TLcdLockUtil#writeLock(Object)` | `068c9ba7bcb5119f` |
| `view.ILcdLayer#clearSelection(int)` | `38019c05b81460ee` |
| `view.ILcdLayer#fireCollectedSelectionChanges()` | `fc81350b14c8caff` |
| `view.ILcdLayer#getModel()` | `2fd4562e67a30b0d` |
| `view.ILcdLayer#selectObject(Object,boolean,int)` | `7f82be663640c7c7` |
| `view.ILcdLayerTreeNode#addHierarchyLayeredListener(ILcdLayeredListener)` | `981ae99fd54a7c0f` |
| `view.ILcdLayerTreeNode#removeHierarchyLayeredListener(ILcdLayeredListener)` | `944589be6e8cb1f8` |
| `view.ILcdLayeredListener#layeredStateChanged(TLcdLayeredEvent)` | `79b5c5e68c3e1e62` |
| `view.ILcdTreeLayered#getRootNode()` | `e339a1313c71e47c` |
| `view.TLcdDomainObjectContext#TLcdDomainObjectContext(Object,ILcdModel,ILcdLayer,ILcdView)` | `48f79236695e6e0f` |
| `view.TLcdDomainObjectContext#getDomainObject()` | `eb50ca3ee4ad26b9` |
| `view.TLcdDomainObjectContext#getModel()` | `8d28a3a281304f56` |
| `view.TLcdLayerTreeNodeUtil#getLayers(ILcdLayerTreeNode)` | `131fd0831e747f91` |
| `view.lightspeed.ILspView#addLayerSelectionListener(ILcdSelectionListener)` | `76bdd8dbd45420c7` |
| `view.lightspeed.controller.manipulation.ALspCreateControllerModel#create(ILspView,ILspLayer)` | `3d6c0596059b2268` |
| `view.lightspeed.layer.ALspSingleLayerFactory#createLayer(ILcdModel)` | `4d378f38ff3e567d` |
| `view.lightspeed.layer.ILspLayer.LayerType#EDITABLE` | `7bbc73932c28ab9a` |
| `view.lightspeed.layer.ILspLayerFactory#canCreateLayers(ILcdModel)` | `120c52f9c7a647bc` |
| `view.lightspeed.layer.TLspPaintState#REGULAR` | `0eece0ec819a8afe` |
| `view.lightspeed.layer.TLspPaintState#SELECTED` | `6f560de69e3d9c48` |
| `view.lightspeed.layer.shape.TLspShapeLayerBuilder#bodyEditable(boolean)` | `0e386facb7c659c9` |
| `view.lightspeed.layer.shape.TLspShapeLayerBuilder#bodyStyler(TLspPaintState,ILspStyler)` | `da6b2e53c10e24f0` |
| `view.lightspeed.layer.shape.TLspShapeLayerBuilder#build()` | `521ec56eaecd04f4` |
| `view.lightspeed.layer.shape.TLspShapeLayerBuilder#labelStyler(TLspPaintState,ILspStyler)` | `8b90ff9431a13c82` |
| `view.lightspeed.layer.shape.TLspShapeLayerBuilder#layerType(ILspLayer.LayerType)` | `0d63c51cd0d17abe` |
| `view.lightspeed.layer.shape.TLspShapeLayerBuilder#model(ILcdModel)` | `f4dcf37908399e01` |
| `view.lightspeed.layer.shape.TLspShapeLayerBuilder#newBuilder()` | `1a15b82eb5258c01` |
| `view.lightspeed.layer.shape.TLspShapeLayerBuilder#selectable(boolean)` | `69c5e0757dccdc10` |
| `view.lightspeed.style.ILspWorldElevationStyle.ElevationMode#ON_TERRAIN` | `ad96e16a4f26db64` |
| `view.lightspeed.style.TLspIconStyle#newBuilder()` | `ae2cf368157576b0` |
| `view.lightspeed.style.TLspIconStyle.Builder#build()` | `0eea3312da04300a` |
| `view.lightspeed.style.TLspIconStyle.Builder#elevationMode(ILspWorldElevationStyle.ElevationMode)` | `b3365e3ce3843d48` |
| `view.lightspeed.style.TLspIconStyle.Builder#icon(ILcdIcon)` | `aa6e9fadb55562d0` |
| `view.lightspeed.style.TLspTextStyle#newBuilder()` | `98ba23da89bab317` |
| `view.lightspeed.style.TLspTextStyle.Builder#build()` | `487633f50ab0da8c` |
| `view.lightspeed.style.styler.TLspCustomizableStyler#TLspCustomizableStyler(ALspStyle[])` | `6e5b2dd1ff644678` |

