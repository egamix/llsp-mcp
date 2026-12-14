# Observer sites: result

## Time (2026-12-14, +0800)

| | |
|---|---|
| Start | 2026-12-14 11:25:00 |
| End | 2026-12-14 12:45:32 |
| Pause, not counted | 11:39 to 12:42 (3780 s; the session stopped at a usage limit) |
| **Elapsed, pause excluded** | **1052 s** |
| Start to end including the pause | 4832 s |

## What was built

Two add-ons, registered in `map_centric_addons.xml` (13 added lines, the only change to an existing file).

| Task point | Mechanism |
|---|---|
| 1. Action bar | `TLcyLspSetControllerActiveSettable` around a `TLspCreateController`, placed with `TLcyActionBarUtil` as configured in `ObserverSitesAddOn.cfg` |
| 2. Data | Own model format (`ObserverSitesModelAddOn`) and layer format (`ObserverSitesAddOn`); model and layer are created by `TLcyLspCreateLayerAction` on the first click |
| 3. Line of sight | `TLcyLOSManager` coverage for the selected site, radius 10 km, centre at the site's height above ground |
| 4. Panel | `ALcyApplicationPaneTool` with a list and a height spinner; selection is synced both ways |
| 5. Workspace | `TLcyMutableFileFormatWrapper` saves each model to a companion file (name, lon, lat, height); the layer format add-on restores the layer |

New files: 12 Java files in `src/samples/lucy/observersites/`, 2 config files in
`resources/samples/frontend/mapcentric/observersites/`. Nothing is committed.

Also true of this design, though not asked for: the sites layer is editable, so a site can be dragged and its coverage follows.

## MCP calls (counted from the session transcript)

| Tool | Calls |
|---|---|
| get_record | 26 |
| search_knowledge | 21 |
| check_symbols | 19 |
| resolve_symbol | 2 |
| get_relationships | 2 |
| index_status | 1 |
| **total** | **71** |

`check_symbols` counts include repeats and probe names.

## Compile attempts

Command: `javac -proc:none -cp "D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07/lib/*" -d classes @sources.txt` (77 files).

| # | Time | Result |
|---|---|---|
| 1 | 11:38 | Failed, 1 error |
| 2 | 11:39 | Passed (exit 0) |
| 3 | 12:42 | Extra `-Xlint:unchecked` run, output only searched for the new files (exit code not captured) |
| 4 | 12:43 | Clean rebuild after the last code edit: passed (exit 0) |
| 5 | 12:45 | `-Xlint:unchecked -Xmaxwarns 10000` on the final code: passed (exit 0), 28 warnings, none in `observersites` |

The one error, in `ObserverSitesAddOn.java:60`:

```
error: incompatible types: invalid method reference
    fMapListener = ILcyGenericMapManagerListener.onMapAdded(ILspView.class, this::mapAdded);
    incompatible types: ILcyGenericMapComponent<CAP#1,CAP#2> cannot be converted to ILcyGenericMapComponent<? extends ILspView,? extends ILcdLayer>
```

Fix: give the type argument explicitly, `ILcyGenericMapManagerListener.<ILspView>onMapAdded(...)`, after checking the
signature in record 551a26b7841d53af0607f29511ae143bdca06617d67fcde0483eabbf38252e9d.

The "unchecked or unsafe operations" note that javac prints comes from the existing sample sources.

## Verification performed

- `check_symbols` on all Luciad imports and members of the finished files. All resolve `EXACT`; ambiguous names were
  re-queried with their signature. Two probe names that the code does not use returned `UNKNOWN_IN_SCOPE`
  (`ILcdDomainObjectContext`, `TLcyUndoManager`).
- Checks made before writing the code also rejected member names I had assumed: `selectObject` and `clearSelection`
  are on `ILcdLayer`, not `ILcdSelection`, and `TLspEditContext` has no `getLayer` (the code uses `getCurrentLayer()`).
- One batch ran out of budget: it left modifiers and usage rules uncomputed for some members, and the last symbols
  unchecked. The unchecked ones were re-run before the first compile; 36 members missing modifiers and rules were
  only re-run after it (12:43). No code change followed from them.
- The last code edit (two log warnings) added only `java.util.logging`, so no new Luciad name.
- Compile of all sources; XML parse of `map_centric_addons.xml`; `git status`.
- Rules: Luciad evidence came from the MCP server only. The SDK install was used only as the javac classpath.
  No tool call read another folder under `D:/tmp`, and nothing was browsed online.
- **Not run.** The development license expired, so no behaviour is verified.

## Could not verify

Most important first.

1. **Whether the line-of-sight add-ons are loaded.** Coverage needs both `TLcyLOSAddOn` (record 8dadf195644d66880d10f2e8f943e6b4182e64462bebbea80de297040465bd1a) and
   `TLcyLspLOSAddOn` (record ba3fb9df8523dddb6fc0cf397db2441bf756ecaff60d1b0fbe0d177ae7b1234c). Neither is named in `map_centric_addons.xml`; it includes the SDK's
   `lucy/addons.xml`, whose contents no record I found shows. If they are missing, no coverage appears and a warning is logged;
   add both to the add-ons file with their SDK config files. I did not add entries blind: an entry replaces the
   included one for the same class (record 538f108e891effeaac1fd9928fc8207b15bd9fecbb7ae9aaabf65d0fac4a05c8), so an entry without the right `configFile` could break them.
2. **LOS centre point.** It is set on the coverage's properties after `addLOSCoverage`. The LOS add-on has its own
   centre-point provider and may override the value; the FAQ route is overriding `createCenterPointShapeProvider`
   (record 9d1bf27c4de48da4679dc09260c25f9c092912753323099c86c8424ed9819f12), which means replacing the default add-on. That the point's height is read as height above
   ground with `ABOVE_GROUND_LEVEL` is inferred from the API.
3. **Companion file name.** The decoder accepts `.obs` files only. I assume the auto-saved companion file gets the
   configured default extension `obs`; the Javadoc (d485e7c2ef0867a6767d0e9d2f78bbd08bc2077ceecb5737a5b0f8664632cc38) only says a name is picked automatically. If the
   assumption is wrong, restoring a workspace fails.
4. **Coverage after restoring a workspace.** It appears when a site is selected. Whether the LOS add-on also saves its
   own coverage, leaving a duplicate or stale one, is unknown.
5. **Terrain data.** The coverage needs elevation data loaded in Lucy.
6. **UI configuration.** Action bar and pane keys follow the tutorial and the existing configs (icon `draw_point`,
   groups `ControlsGroup`, `MenuGroup`, `DefaultGroup`, pane location 3). Where the entries show up is untested.
7. **Runtime behaviour** of the create controller with our own layer, reuse of a restored layer, undo, deleting
   sites and unplugging.

## Approved explanations used

| Record | Used for |
|---|---|
| 2b53df4869cf59b453eee5e58431292161a8c5e1a6d7aec1249048bb506b9254 | Which terrain analysis add-ons exist |
| b286400068378ef9427bb9aa5ff3a92d69306670b60aed210112c7f4cf04789e | LOS coverages through `TLcyLOSManager` and `TLspLOSProperties` |
| 8121e9762a6698c293e1182f197d5aa7cdb0c398f4f9cce948f80289eee47a32 | Add-on registration and priorities |
| e5b68076131f75d6eac9f6f0ff65c8e377735efd7527c628ced03c6b1e6bb47e | Workspace save and restore |
| 7cf81b4af5ef04ca004c45f0b65b75e61fcb6a0d3509da397b61565fcfee4b60 | Action bar configuration |
| cca5839ff00b9f1b0c66c1f69466b1f4d46056da1cbf512d8b9371ca922e6bd0 | Selection handling |
| edf1c37e2d66f1ee6984ce405b9d2606fd3154fd4ea1fb4c43a8c88000348800 | Custom format structure |

## Other main sources

| Record | What |
|---|---|
| 1b66b318b622f7631af099f82fb74782df83fe6eae82d26c668b8f16ebd11111 | Lightspeed editable format tutorial (both add-ons, formats, create controller, configs) |
| 29df117482e25e656069d9bcc7c2eb4c7c73dee3a471c7c154ab4fb3b499e303 | LOS guide: changing a coverage's properties |
| 55d5716d8d9631f081bb254347fae96f9d9c2719604d275895b449dec0195c36 | LOS tutorial: `TLcyLOSManager` |
| f9f41fa7fe83c3fde0bc394aa4f4206e4ddc4e473515fc46ef42c09b67060ac4 | FAQ: changing the LOS centre point |
| a6e13f47e7ae877da9ac7545f7f419bb1fe6799db2bf612edded269f3b829594 | Threading and locking guide |
| 538f108e891effeaac1fd9928fc8207b15bd9fecbb7ae9aaabf65d0fac4a05c8 | `addons.xml` include and override rules |

## Every Luciad type and member used, with its record

SDK 2024.0, build `b-832fc279712cb1f20086d9ecb155ef0c831d72d92d0bd059624979545b189d3c`.
The record is the one `check_symbols` selected. Inherited members are listed under their declaring type.

### Types (69)

- `com.luciad.gui.TLcdSymbol` 92583fd1701218c312a65ab68c4ddc4e1188838e9842a309537a3c056b84e835
- `com.luciad.lucy.ILcyLucyEnv` 504a6f211b078ea4f84dfd10555ad83be1b9f5fe4f772481d58cc11aec0affb4
- `com.luciad.lucy.addons.ALcyFormatAddOn` 7cd36cc54d9e1779c6ec365355112278c991f3a025852f507b2ce68a6fbcfb50
- `com.luciad.lucy.addons.lightspeed.ALcyLspFormatAddOn` d9c5e25ae9df3a01ce0b86c913d5327cc7b45166549631299ebfdac43ab0a5bf
- `com.luciad.lucy.addons.tea.lineofsight.TLcyLOSDomainObject` d7b9f7dce8e59722b729ec7dbbf28376a8e53597e255ccde118e7e4e692b6fcf
- `com.luciad.lucy.addons.tea.lineofsight.TLcyLOSManager` 62882bf956144e5e4943ecd806bee3e37002ce648cc29eb40da2cc586cc32335
- `com.luciad.lucy.format.ALcyFileFormat` 91a3fc52628f6a2583c1134a046f15ef809c5fe5c46498512af2194caf02afaf
- `com.luciad.lucy.format.ALcyFormat` d4c04cb248db324101e1b9ba1f65c98b2edeee2c0f2cea2db62538af4fa0e2a5
- `com.luciad.lucy.format.TLcyMutableFileFormatWrapper` 71f27a34aa74996a240778394a058862aca636a8e5daf84ba18be9bda5563e55
- `com.luciad.lucy.format.TLcySafeGuardFormatWrapper` 75191d9ddbb8e0451d597a86c7ace9cff5036d81d36cf15737beff81e4ede364
- `com.luciad.lucy.format.lightspeed.ALcyLspFormat` dc97ba028764ecb95966ab3b5bba29d082d6eae0cfd80c3d8cab92369618c97a
- `com.luciad.lucy.format.lightspeed.ALcyLspStyleFormat` 5422dffe2e0e86ebdd998327fb2655cb6a79663ef283d415d45097e0524b3060
- `com.luciad.lucy.format.lightspeed.TLcyLspSafeGuardFormatWrapper` 9d3d8082e43c9673bac65365c75631832d52622a2408ec85972bd19a9d227310
- `com.luciad.lucy.gui.ALcyApplicationPaneTool` 45ccd3e94e01afa43cda291c3cac3570e8bc1f1a0c67387aedd665f059e15c1f
- `com.luciad.lucy.gui.TLcyActionBarUtil` 7f865d71865c792531522f3b0fba224843133fe2ca4da719b6f5747969f0a4a9
- `com.luciad.lucy.map.ILcyGXYLayerTypeProvider` 323474c41591870688eb928516621863bc150fb3fc5651098ca3794998e2c913
- `com.luciad.lucy.map.ILcyGenericMapComponent` 2a65c3b69b565e31d0fc858b6e04e3053295e2bc9744bc57cc1ec5379fe9c27d
- `com.luciad.lucy.map.ILcyGenericMapManagerListener` 8fd20966a5008ff215e17ca14d5cfdae20a4a4c20f7451fcb786c614221995fb
- `com.luciad.lucy.map.action.lightspeed.TLcyLspCreateLayerAction` 34c3efe8bc3b002a30fd0fbc5f87177a4f7259cbaac19dacdcad618763efe430
- `com.luciad.lucy.map.action.lightspeed.TLcyLspSetControllerActiveSettable` 8ba6379a803df8f0cb4be46e94589a5b4b92e1ffb95fbaa35023c3293b7a3d7e
- `com.luciad.lucy.map.lightspeed.ILcyLspMapComponent` 2a3125bce03fc4c0765ba3a0b33e7d27726adb8d3eaf7c967b7a88f517406ba7
- `com.luciad.lucy.map.lightspeed.TLcyLspMapComponent` fa69d733b419eebd7d407f0a2b6bebdc668d45510db63563fe7556f71b6e270a
- `com.luciad.lucy.map.lightspeed.TLcyLspMapComponentFactory` 1e4df39592df0c9d06b0dce62bb58f6ca172732af4e2d9a9426805f395150769
- `com.luciad.lucy.map.lightspeed.controller.ALcyLspCreateControllerModel` 43cfa97b826814474d3319c23355f05fd1c4873ce6e2af8a73bfcb06857a3d2f
- `com.luciad.lucy.model.ALcyDefaultModelDescriptorFactory` 3f807b08d56bb81a3c0d65117afd8dc45775ee5ddb3761f4bf96509d448719b2
- `com.luciad.lucy.model.ILcyModelContentType` 003879a6e67f845d3163c32c5a29804ab162c3f0e08bfc7a6e2dbe05dbd4364b
- `com.luciad.lucy.model.ILcyModelContentTypeProvider` 0a278fc07e2294854ddbee41afd519a98bf335fa57ca5868a4d25ad1f9de1d34
- `com.luciad.lucy.util.ALcyTool` 6f8d89bdb7290d3857bfa6e30da68666a43215f944828d2755213d31e778d20f
- `com.luciad.lucy.util.language.TLcyLang` 2e2eb19c4883d3a112cd94e0df55001b4528daef69804537d18109e8565ae7f1
- `com.luciad.lucy.util.properties.ALcyProperties` 06c7cce93fafef4e045371654745bb65fd7d405c79f09b2cef8690bbcae9b773
- `com.luciad.model.ILcdModel` 7413ea195489fe1ca24d7e49238583f57b826e081f754081d64598ba62fd9a12
- `com.luciad.model.ILcdModelDecoder` 5caf6f081d69361499a1264ab8eb219fc69435ddf40d2cb22e2737fe6aa0d980
- `com.luciad.model.ILcdModelDescriptor` fba5cafaea837571e254c019b10926eb6729d9f52b719e409917e6ccbaeb83da
- `com.luciad.model.ILcdModelEncoder` b6762decc496a7591d1ed92f774db7b63784825b44af87d1d46519ca3ec84db7
- `com.luciad.model.ILcdModelFactory` c56577f6cd2977263bed8154c339451ce9522ca65f6dd5af56ff145851757128
- `com.luciad.model.ILcdModelListener` dc2eac2456b7a95f127239dccf1d1eae6fb0d1df38a9da04c81b325b75f0e910
- `com.luciad.model.ILcdModelReference` 29f2dbfd571a52df1a2557aab5588a62a73e1c9b8b12efe00a12458bf4dcf5bf
- `com.luciad.model.TLcd2DBoundsIndexedModel` 60402bd609c05e165f26bfafc740037f8c7cc419036aaabb4c59c11685df31d4
- `com.luciad.model.TLcdModelDescriptor` ec51381a6223ce252501333ad0086f873323e03a8fffe8bfb26b4e68d0a0f7a2
- `com.luciad.reference.ILcdGeoReference` 34d2772f925cb8dfd0e4495d8a5359241a41b2b929385eb32d4fee0930dd2454
- `com.luciad.reference.TLcdGeodeticReference` 324fb74a76356f4ae9256378465be2bab24875637902bf21c895047f52e8d047
- `com.luciad.shape.shape2D.TLcdLonLatPoint` 055525fc356ff6b31c0d6763aedb91eb91b408271f1fb321632f505b6769fdbd
- `com.luciad.shape.shape3D.TLcdLonLatHeightPoint` 2c4d3f817421af998f33f94ecd8105991183f7772158d4452d7d5e812d50206d
- `com.luciad.tea.TLcdCoverageAltitudeMode` b91fed28eb5f5ca1aff411bb247fdb3ddf82e6b76d8108244a273eda88e4e635
- `com.luciad.tea.lightspeed.los.TLspLOSProperties` 6efe808c259185abf3c2db2b960fb3bc11ba60b08a21af0c3446b36df48dfdb4
- `com.luciad.util.ILcdFilter` 671bc2e4f14214d39fc4cd7200b21efefb5ab42a782aed768d6c7756892d56c7
- `com.luciad.util.ILcdFireEventMode` eaeaf8fe2ca41e7b465c6b67510028774e765b02cfc5414be0967696ab9b5c76
- `com.luciad.util.ILcdSelectionListener` 89e83fe74813779437646f9c37e1ba5ff22bb406b37331085f134f012853712b
- `com.luciad.util.concurrent.TLcdLockUtil` c7f7fd28e56b23820c02eb5d5dba76a6cfec7a1fb628d4d77e2318528e59a9bf
- `com.luciad.view.ILcdLayer` 5847aabf584d62d051358650fb27e8db0311d3a426fc3b287ac6679bf37d1b7b
- `com.luciad.view.ILcdLayeredListener` 94ce1fad6110787422cc0300c5befe3a7a61a5bd9ef860b3db335c88e9f41859
- `com.luciad.view.ILcdView` 32d424c5216999bdb58173aa7748428587b096fd8420e07394a92b7439c7f753
- `com.luciad.view.TLcdDomainObjectContext` 4af6857c3c9c83f0eeb20af73b345af9c48ebdf6c34154af0910ee7f629e0646
- `com.luciad.view.TLcdLayerTreeNodeUtil` b0d6dd2ecd1f2eaa3772b220dbd4a07de3e4bacb77c507b4d7820159bb42b3f5
- `com.luciad.view.gxy.ILcdGXYLayerFactory` 68588228da534a4f8cf5cfe2498a9432aa40bfba4bbea466dcc3b568d15c7ffa
- `com.luciad.view.lightspeed.ILspView` 4d1291bc3a404674614a824dc90e77967e9457fc9067eb96a9dc05dba7b89497
- `com.luciad.view.lightspeed.action.TLspSetControllerAction` 3eea26e8bb6d230917df9da793068e024811a54791ce500f461b6068bdab3931
- `com.luciad.view.lightspeed.controller.manipulation.TLspCreateController` 21782c8a7bb60a8224e436b6037c307f6b78aaf3b18040cd939b72f15f3db9ca
- `com.luciad.view.lightspeed.editor.TLspEditContext` a3305d68a2a551ae7e973aae0073474d7f7dd292449ad319b24875298790fc91
- `com.luciad.view.lightspeed.layer.ALspSingleLayerFactory` cd07ce40990e2946d7c67c6abb0ef03c79e4def1b95c77ba0822c8c68dc3a572
- `com.luciad.view.lightspeed.layer.ILspInteractivePaintableLayer` d0f452cf4b44f92e46cdf9a5b54687749931611833291dd8abde3148b2f37c3b
- `com.luciad.view.lightspeed.layer.ILspLayer` 0118fabd502707e50261137339701f793316e2aba63030c96c5d346294d6ca67
- `com.luciad.view.lightspeed.layer.ILspLayerFactory` 61c19b299a65ccfe564ab6cefdee67995833176b6e714a6e99427e5c7fd2fd8d
- `com.luciad.view.lightspeed.layer.TLspPaintState` d304c95dc67df2a09f578cdaefe835e48bc1244be245ba0c72f06168e1064f76
- `com.luciad.view.lightspeed.layer.shape.TLspShapeLayerBuilder` 4afd2cd82232457103c249e840d3c248001b51e108e9aedca8c3a4734657bfef
- `com.luciad.view.lightspeed.style.TLspIconStyle` 150a3719ab1dea5fdc9ba7e5f7c73edd39015b9dbe35c81670166e8b0d8c6465
- `com.luciad.view.lightspeed.style.TLspTextStyle` befc0fb89c7b9e58d19b3e531f80ec2d836aefe6257133754cc7f7539ed2ebef
- `com.luciad.view.lightspeed.style.styler.TLspCustomizableStyler` 3595106ca1bcd9200763e599cfae5e1ae672a229c9ff2cc17c869c7dee5a6792
- `com.luciad.util.concurrent.TLcdLockUtil.Lock` 8fe993b9cdb2e4281717e0d48cbb1082ee31229d71f1de6e44ab9c99fa448fee

## Members (145)

### Add-ons and formats

- `ALcyFormatAddOn#ALcyFormatAddOn(String,String)` 4a04d6b59e509d9fdedf1c0b1993e23644c3fdba555d335f6a420539a5a78db8
- `ALcyFormatAddOn#createBaseFormat()` 6e4e556b828b4c3a54bbba8cf12f84dd464432d732225e98e2f95c6ba916c1f6
- `ALcyFormatAddOn#createFormatWrapper(ALcyFormat)` 5ec8ab2438f84232617a1f7be256e65204baa31034a577697edc8871f4afbeb4
- `ALcyFormatAddOn#getFormat()` a06ea6cd5747177a41913700fe02b2935af32f95dba30b640cf4af49c5eee4a7
- `ALcyLspFormatAddOn#ALcyLspFormatAddOn(String,String)` 50ad9b92aef1ffb4f1f12ec8b9e769beecaebff9b1094a599793bd2dbf911639
- `ALcyLspFormatAddOn#createBaseFormat()` f8f27882e136e59e7642d0e8a5b8f59f42e1670d53f2039f5ed39ab58f69d255
- `ALcyLspFormatAddOn#createFormatWrapper(ALcyLspFormat)` fc158bcbd0c4e61ba789ffdf67f2b3f427377603c9cdec87cbf24d797e0a78c5
- `ALcyLspFormatAddOn#plugInto(ILcyLucyEnv)` b67a713e4d68595a1ae00dcad2eba7013fcff1f8f9c29f50cd99be4c95724896
- `ALcyLspFormatAddOn#unplugFrom(ILcyLucyEnv)` 4758f721aba98c5f8536f9e718c8420e81beb94186c538176a00d28cc962786c
- `ALcyPreferencesAddOn#getLucyEnv()` eb28bc1cd085691ea12d5ce26737de03a17b754862e26472668c4885bab825e0
- `ALcyPreferencesAddOn#getLongPrefix()` 5d159947f3f1d644b9ff648fe8c8ab67d0a1459f427aad7e174cc2bc880229bc
- `ALcyPreferencesAddOn#getShortPrefix()` ecec6ff57e35764a6345d63fe9031b53feb91f0e3701b945c3a0e4a658efb8cb
- `ALcyPreferencesAddOn#getPreferences()` c1a7ef0d090511e7df3b5ba3968bd0d999746216e5e4a9b417300bd55e17e646
- `ALcyTool#getLongPrefix(Class)` 723bf9509b78c3743f1c8ef00d644d50e30b616ea2da8ee320233cd3bf5b9bba
- `ALcyTool#getShortPrefix(Class)` 016e04cd012a613f21f3e8bfee2288c8592deb67eaa47b961ccb117477570b77
- `ALcyFileFormat#ALcyFileFormat(ILcyLucyEnv,String,String,ALcyProperties)` 2baa6b86df09eb2f057ff373912ce22c89e9421d16b624a8ba341b6e431150a1
- `ALcyFormat#isModelOfFormat(ILcdModel)` 19382d9725163be602f7bb06bccbdde4de4ca07bb8d5860ce0dc9fa1b0707c52
- `ALcyFormat#createModelDecoders()` fdcc5b5837cf58c53f565aab3287b890f569957068b0cb6ef42172001edddb82
- `ALcyFormat#createModelEncoders()` 14e4d6a70fdb9e0d3d3b4a3d412b9405c4b27ce2692d5357ae94c671a0965cc0
- `ALcyFormat#createModelContentTypeProvider()` 347b1079dd1e1ae112b6f3c957b253ebeccbb1f9af8fc9d9350ee959cad5ccb6
- `ALcyFormat#createGXYLayerTypeProvider()` 1cf66060eb200850ee5c1a61630ce9165eb8dfc09d43235cba7c776bb3574cea
- `ALcyFormat#createGXYLayerFactory()` a0a07fa61e27dd3a84ba12347bdd6e6045d859d2c3a1eb8e18870a889c6dd6b9
- `ALcyFormat#createDefaultModelDescriptorFactories()` 569738afd06379886b2287d1bb8edd23798c3d62fd2fa7dcdc5b0dbd9d3d081f
- `ALcyFormat#createModelFactory()` 9ed9469187a8916f6f076a4f9a260873c8f39d2bd785ce5c4124fc88d4e1127e
- `ILcyModelContentTypeProvider#getModelContentType(ILcdModel)` a5b935c01902f01f8597d045af6e0b64e190dcc33cf6c7724c380f3da22609ef
- `ILcyModelContentType#POINT` a8efe3c174c9b3be6a387c911cd4d807deb2264ae0c7e695e7877b396baa58d5
- `ALcyDefaultModelDescriptorFactory#createDefaultModelDescriptor()` c3f6b378ac38d8d429a8c4070078fc3eeacd4ee3b90c6e02727dbb0acf305cea
- `TLcySafeGuardFormatWrapper#TLcySafeGuardFormatWrapper(ALcyFormat)` 54c16fff4831bafe86c4c06adb8c0774e18c066066b5069e1d5f7dba10074efc
- `TLcyMutableFileFormatWrapper#TLcyMutableFileFormatWrapper(ALcyFormat,boolean,boolean)` d485e7c2ef0867a6767d0e9d2f78bbd08bc2077ceecb5737a5b0f8664632cc38
- `TLcyLspSafeGuardFormatWrapper#TLcyLspSafeGuardFormatWrapper(ALcyLspFormat)` 122c1e730983a3254df63ad898b72de96dbb4f87ef2b07001fd46fa7d5a6ef98
- `ALcyLspStyleFormat#ALcyLspStyleFormat(ILcyLucyEnv,String,String,ALcyProperties,ILcdFilter)` 321d807a63fec957554520873014833eb4392404136d966b29c0c11d4c81c465
- `ALcyLspStyleFormat#createLayerFactoryImpl()` a706879eb4a10e1ce1ff491c572563bc2a09b467ebc3fb8f702609a21ede6ea4

### Lucy environment, action bar, panel, map

- `ILcyLucyEnv#getService(Class)` 613e7d1ebdf6038d888f7edff45cc5d47f443b67de1d76b8576de2d1e2393eca
- `ILcyLucyEnv#getCombinedMapManager()` c8ab4d3580882ad0d7b612a204a659be80852b92e23926284c29d81dd378e07d
- `ILcyLucyEnv#getUndoManager()` 7bba164797e1bca223707d5f0139ba206540b341beea858b3458b64db8955284
- `ILcyLucyEnv#getUserInterfaceManager()` 6873a8486918cc2dabe9baedb400cc285684c5a8efc6a40e5e7764116f0da89d
- `ILcyLucyEnv#retrieveAddOnByClass(Class)` da3417af87ec313ec355a7bfe3de9715b041087bbcc78dd3a0b8c5c2c7ceef4b
- `TLcyUserInterfaceManager#getActionBarManager()` 4cbeffab5f07a3328359b450f2eba11662b67653e145d4f0b0beff7dad6705c4
- `ILcyGenericMapManagerListener#onMapAdded(Class,Consumer)` 551a26b7841d53af0607f29511ae143bdca06617d67fcde0483eabbf38252e9d
- `TLcyCombinedMapManager#addMapManagerListener(ILcyGenericMapManagerListener,boolean)` 6e823f84ebec2387382d2e8b29f311cd52962d3891772c85101a71553ccce460
- `TLcyCombinedMapManager#removeMapManagerListener(ILcyGenericMapManagerListener)` a4f97fd97fa3c54f92a40a2c56e3e6828efcfba6e8b9b2a815a7ec983a06146e
- `TLcyLspMapComponent#getMainView()` a68cd5da991a6c2165be6a001f60ddd2ad60f9b1d0bbd2d073b746497c12d7a7
- `TLcyLspMapComponent#retrieveAvailableController(int)` 2732b3fc9482c203a787e0c1c6860ba6e82d6feb8e3df9160a7b2290b3fbabbc
- `TLcyLspMapComponentFactory#SELECTION_PAN_CONTROLLER` 773bed4f2daf75a7b9e5056b92378f76b65f44c0f18c3d818603c7f7e7703e79
- `ALcyApplicationPaneTool#create(ALcyProperties,String,String,Supplier)` 06a367a3f976fa57eb7e0a1ae158bd8c8e173aa97e491a32a63207defd69c123
- `ALcyApplicationPaneTool#plugInto(ILcyLucyEnv)` 87ac70dfb5dd7ddc716e170ca5d0107e9a4bf9de13bdb1c77dfb54ad8cb65451
- `ALcyApplicationPaneTool#unplugFrom(ILcyLucyEnv)` b2d5250b1cb309249ea5dedc05da0c527723b5896cddfc25a2c3f71e5f981259
- `ALcyApplicationPaneTool#setApplicationPaneActive(boolean)` 513972acc8f1eb9ba6481e60573f44c8a518dabb80f254caefdda84d82c3dbf3
- `TLcyActionBarUtil#ID_KEY` d9ff66deb99eb877be40fa174d48af3e5dd785a48a06ea163dd9d06e6ecf73c7
- `TLcyActionBarUtil#insertInConfiguredActionBars(ILcyActiveSettable,Object,TLcyActionBarManager,ALcyProperties,boolean)` 5a7efcf5c478b297c1854e9560667ac755a687e1bcae31f2ac8e558639fdb7ed
- `TLcyLspSetControllerActiveSettable#TLcyLspSetControllerActiveSettable(ILspController,ILspView,ILcyLucyEnv)` 2a0c08cb4ab99e5a52ab6aa59005ef6bf9dccd67978d45c886eb14dd4a31d75a
- `TLcyLspSetControllerActiveSettable#putValue(String,Object)` 3b91b09cc7a165b0a2f2e36d15bef3cbaec7d4b63fea0e80acec21fb9707d65d
- `TLcyLang#getStringTranslator()` 8b744599a3a69f33e57a014e3475cc6de706ec8466a21c2ee70363717b000bdf

### Creating a site on the map

- `TLcyLspCreateLayerAction#TLcyLspCreateLayerAction(ALcyFormat,ILcyGenericMapComponent)` 1d8a6a64d4d4e7a692b929a10b9e812e0be5de61e18d9c15adbde8106414abb6
- `ALcyCreateLayersAction#addUndoableListener(ILcdUndoableListener)` 629ee35c6014c38e4d029fbb36309a91a49b2745a7684ef4e8195540d3b7604a
- `ALcyLspCreateControllerModel#ALcyLspCreateControllerModel(ILcyLspMapComponent,TLcyLspCreateLayerAction)` b393ff3b0a3a657d7eea45232e868b0fca1f63d1e79975ae4f3d049fca69becb
- `ALcyLspCreateControllerModel#getLayer(ILspView)` 3627061b49dfb6c812a87d329e1fc3590803bb40e0b06fd2c5b67a806afc2b4e
- `ALcyLspCreateControllerModel#setCurrentLayer(ILspInteractivePaintableLayer)` 4226c0eba2da029c45720b825e9953c07a25235f104c7db1bce277e4d7662710
- `ALcyLspCreateControllerModel#getCurrentLayer()` 2239d32e1bf41e0878df54a7bec509615a11c923dee5cbff112292cf83d23e64
- `ALspCreateControllerModel#create(ILspView,ILspLayer)` 3d6c0596059b226862c8b6136c68bdb3c97611447fbac9114c684a591f1fe61a
- `ALspCreateControllerModel#finished(TLspEditContext)` 8037770bbe14a36266cc41a6fecbae430348e0501ecd8d2926d3673ee96cedfd
- `TLspEditContext#getObject()` ffd0e578f1c93e52d44ef87086f8c2ab7b305702dc35b443c10ed4b81eba7dd9
- `TLspCreateController#TLspCreateController(ALspCreateControllerModel)` b45d8c990ff2d0cbb8d661669bf98f012d442f7c90f5092986e564efaa87a79a
- `TLspCreateController#setStringTranslator(ILcdStringTranslator)` 7d618887ae168b44e04e7452516b59e201df40c8b476cc03a70e61160801ecdc
- `TLspCreateController#addUndoableListener(ILcdUndoableListener)` d046f5e1814075e784b31371ae070eef29181d701417f709de19cd76eb560ac5
- `TLspCreateController#setActionToTriggerAfterCommit(ILcdAction)` ac207730028ad564b177b89834fbfb94138b19b483d0007a8ef69d1a26dee60f
- `TLspSetControllerAction#TLspSetControllerAction(ILspView,ILspController)` 93ca1270a01be6ea10ea884219d730ad1acf5e00aba7e02cf29cc282397ec2f0

### Model, locking, points

- `ILcdModel#addElement(Object,int)` 7596f744f543cd6768800c6212059e74e5594cce0666a8a864ac2f92eefe371a
- `ILcdModel#elementChanged(Object,int)` 0ba5dc021c012227a402b991eb08f8b63a8b819f38a0c6c051a93d5437d4eda6
- `ILcdModel#fireCollectedModelChanges()` 06a7f3eb8e38451772f9a3a2115d39067e80975aead1a2782cd09de121b83c17
- `ILcdModel#addModelListener(ILcdModelListener)` b0edf6db116864f97edb9fd8890bd35d556e5d5a5c2dfc264477ac2fb0035d28
- `ILcdModel#removeModelListener(ILcdModelListener)` e318d564104e41e00a870dbd19d23a7b76d687549731b4455302397cf12a43f4
- `ILcdModel#elements()` 02856f4ecc0ea01fa7617fc41fcda649a6719cb13290c6a2d519c16849007994
- `ILcdModel#getModelReference()` 1a80266b8eae0b92ef8692a8166125a3232b85257291026e556414412375f86c
- `ILcdModel#getModelDescriptor()` 2f21c85515d89c2c13af17243e9880d72e250a81cd7524619a94ed0d11daa4c1
- `ILcdModel#NO_EVENT` 3896440791a83daa1f41b000f99b20622fb6390c5e55ce8040f4dd6e4aa97d80
- `ILcdModel#FIRE_LATER` 1e861c59a94a2aa31c96791f5ad08b7efb4a90eb34ecfd5f106858c2e920062c
- `ILcdModelDescriptor#getTypeName()` c7d0b86b01230ab85b0f8193d1519f2f18de75f9cf9dabfd6c685f8e08841255
- `ILcdModelDescriptor#getSourceName()` e7ff38d6c01272f9d15f0b9d528ae76191bb6f6d069a5e33898afaf6049b3909
- `TLcdModelDescriptor#TLcdModelDescriptor(String,String,String)` df47099ff06d70bfca9f5cddd63d51d90f388345c69f5047c93587df0cd6e03a
- `TLcdModelDescriptor#setSourceName(String)` 9599fdb04a4588fb7d4b42b7b8f0c909468564b6c5ce9eb797cb90842f6b1894
- `ILcdModelDecoder#getDisplayName()` 4549ad176bde6df369cc8cc59e4e2a84ee3963d28e7f207ed0def68aaf2fc3f8
- `ILcdModelDecoder#canDecodeSource(String)` 503e5961130d7592f62818c0628b09d84c48a57ddd92448be2ea9002aca9c049
- `ILcdModelDecoder#decode(String)` c25a7ba071c4a12be44584fa3c7de4341a64d2e9914902597498151bb516fb4a
- `ILcdModelEncoder#getDisplayName()` 6fce894f3443ecc6489a3595d577c655dec288f0d3510f794e39339a5df92a8b
- `ILcdModelEncoder#canSave(ILcdModel)` b4bc14efe9fc0652441e8cbbe6e3f3d0cb0f630ccff6c2c0225b7b49e2cc3dcf
- `ILcdModelEncoder#save(ILcdModel)` 40904f336068cb1c00115f3a38a1c9747977abc2f8e621cb37f36b20b4288d56
- `ILcdModelEncoder#canExport(ILcdModel,String)` 9af73f5d6ca12e03256f4b9123c73e2263dfec1e31f0b6b37b56a101d135ad29
- `ILcdModelEncoder#export(ILcdModel,String)` 9668e714c2bca7cefa3ebe365d5df134d9683b8a4f1c1f761ca63b7631800c9d
- `ILcdModelFactory#createModel(ILcdModelDescriptor,ILcdModelReference)` 9318927902e9fe8726ca94869933d1fa10814b8fa40b3e408f07586b507f1978
- `TLcd2DBoundsIndexedModel#TLcd2DBoundsIndexedModel(ILcdModelReference,ILcdModelDescriptor)` a9151360b67145bdbb4a6e86bc08faebb46612c6200637b45d62e75ebe0d79f5
- `TLcdGeodeticReference#TLcdGeodeticReference()` 7ff5ffb87327d43a6567594f947ff8951090a791c1ff07d1bbec2e4ee665962b
- `TLcdLonLatPoint#TLcdLonLatPoint(double,double)` 9a6ef1908fd7c55821293d42119fb5cd89f2c0bcfa8c22c6908ee4529fd8bc70
- `TLcdLonLatPoint#getX()` 266e94d8d48fcd2c49372db2195a6105b6b80b6f87d86e6442aaaea1fe8fd38e
- `TLcdLonLatPoint#getY()` 299df35790e881619d2ca685b0672f14dfba33d20328be1980d3f432c5cb399c
- `TLcdLonLatPoint#equals(Object)` b9b788158569e1f74d4d3be1e5228c09e2b3e797e522f4b1c9c83db3aa38dbfc
- `ALcdPoint#hashCode()` 4a3d2c5e95396a109bcb12ea309309885c318a054a8cc46e11aa6fb0d4733ddb
- `ALcd2DEditablePoint#toString()` 0179b943fe23ef6f6b40aad3244551dd9c435ffa4501bcf9dbdc59b802fe8e49
- `TLcdLockUtil#readLock(Object)` 3476bea4b50ad7d7c2eaf8c4df02968fa42bf510e7e8484244f713a77c0f33e2
- `TLcdLockUtil#writeLock(Object)` 068c9ba7bcb5119fbc95e1257ed8d0521eac1b77b1e72cae3292958e0924765a

### Layer, style, view, selection

- `ALspSingleLayerFactory#createLayer(ILcdModel)` 4d378f38ff3e567d4af6f66b6fc4abdb1fe9759f14168e6bce1ec947a7ca7dc0
- `ILspLayerFactory#canCreateLayers(ILcdModel)` 120c52f9c7a647bc7ae1936891988a06e942ffb500325050c19e5e45688b411b
- `TLspShapeLayerBuilder#newBuilder()` 1a15b82eb5258c011b2303d20aa9b7c317e0cd14b26702a66b56dbb3c64ed39b
- `TLspShapeLayerBuilder#model(ILcdModel)` f4dcf37908399e010b42500f22580e71b0918e3eaa72ec86b884b377b2c52d7f
- `TLspShapeLayerBuilder#bodyEditable(boolean)` 0e386facb7c659c9d476b593d2afbe9f9b9b3225027dbe6d0af20168069b2a51
- `TLspShapeLayerBuilder#bodyStyler(TLspPaintState,ILspStyler)` da6b2e53c10e24f0c143c317d4de5988a749fd6a9b67cb328071cfe5b66a4715
- `TLspShapeLayerBuilder#labelStyler(TLspPaintState,ILspStyler)` 8b90ff9431a13c8255d3004356bee4762caed7a1b7aab75b61e896ec13ffbb74
- `TLspShapeLayerBuilder#build()` 521ec56eaecd04f4dfab8be32c4f58940ca73e010c285b8b6a525d11c493002d
- `TLspPaintState#REGULAR` 0eece0ec819a8afeedeca3e6c926d0f2204c1a3c402aa479ae68d3db8899452c
- `TLspIconStyle#newBuilder()` ae2cf368157576b081586e819ef2af5b772001d97afe934cda9d5222b8716b6d
- `TLspIconStyle.Builder#icon(ILcdIcon)` aa6e9fadb55562d05174d35efee098d089de1b7e57d43080584c12c3d411c00e
- `TLspIconStyle.Builder#build()` 0eea3312da04300ae1cdfcadac2a3bf525f796da85da410327c8cafcd035d484
- `TLspTextStyle#newBuilder()` 98ba23da89bab317a8fd0063f8b20789c6ae812fc0c7f2a03de1914b79f384e5
- `TLspTextStyle.Builder#build()` 487633f50ab0da8c661f19c040ec0ca0780fe74cf059c376b373502e3faceb16
- `TLspCustomizableStyler#TLspCustomizableStyler(ALspStyle[])` 6e5b2dd1ff644678872af56dedeb42142bf09ffb26dc6de1ec6a310334b2425c
- `TLcdSymbol#TLcdSymbol(int,int,Color,Color)` f606be7cd2ee3c5152f107f20e6d350567a850633d4fbf3e6968e8b2536508b6
- `TLcdSymbol#FILLED_CIRCLE` ff1904ac9d816b6695101d821f781b58e41846aad4244c747fb0f5cc5dc2de8f
- `ILcdTreeLayered#getRootNode()` e339a1313c71e47c983b8d48e74f4f89a5c5aa73bff228e5abb601576fac06c3
- `ILcdTreeLayered#addLayeredListener(ILcdLayeredListener)` 40afce222b52f9765b4f809cb12d07dc8b045f05dc7b9b6937aab565557d5f62
- `ILcdTreeLayered#removeLayeredListener(ILcdLayeredListener)` e3d3b753227bf95fece0b595a9701cd7ee50504a2c72f80129ce53c93d94a4c7
- `ILspView#addLayerSelectionListener(ILcdSelectionListener)` 76bdd8dbd45420c71134a0507ebdec31c621d564851ed08ace00c5128f5fc877
- `ILspView#removeLayerSelectionListener(ILcdSelectionListener)` d532604f34facf417e42862a49d0d94e8b48e9689d11d26c63132c50a24c3424
- `TLcdLayerTreeNodeUtil#getLayers(ILcdLayerTreeNode)` 131fd0831e747f91d911dfbb0237f6a77d4cca8a1d2c5e5a9a2a82ede96a81eb
- `ILcdLayer#getModel()` 2fd4562e67a30b0d08e175035932c7895784bed9595345b948a353277fb3e1b4
- `ILcdLayer#selectObject(Object,boolean,int)` 7f82be663640c7c72eb8afd1844dad6d921bf86be08b1721a9f52837c4ca1eba
- `ILcdLayer#clearSelection(int)` 38019c05b81460ee3c3c23de8b3bda8c8453a300a667ae9522dabe0cd3e61f70
- `ILcdLayer#fireCollectedSelectionChanges()` fc81350b14c8caff0aa38c5870dc1791c6e649462ff5762309e74b4485a4e372
- `ILcdSelection#selectedObjects()` 550754ba1218f66082701680b1d40a721e33e59106a7e16933bd1a6057ea9d61
- `ILcdFireEventMode#FIRE_LATER` 578a4c6e83a2c5d0090ea94971a39fdc0843a755701507aefb742af7607782c7

### Line of sight

- `TLcyLOSManager#removeLOSCoverage(TLcdDomainObjectContext)` a06f3858a5c42ec023cb62bb59adf039848cacef57ac8c42a4d9744624c376ca
- `TLcyLOSManager#canAddLOSCoverageFor(TLcdDomainObjectContext)` a491a55a5f3be4ee6b40ab4ca557418054d07e6164ece46cc26257f50939acc7
- `TLcyLOSManager#addLOSCoverage(TLcdDomainObjectContext)` 6d06c3d14a7e636580c73866bb14cfaeff1cc6f77af6919245fa263302d19aa9
- `TLcyLOSManager#getLOSModel(TLcyLOSDomainObject)` 26e75c566b26ac728ee8443667d64a69b15fd8ee9a75d49a63c418b47e57f07d
- `TLcyLOSDomainObject#getLOSProperties()` c0d6d591c265e658aec4c5b72da23f073b95164e0e731b74b5772f761f35383e
- `TLcyLOSDomainObject#setLOSProperties(TLspLOSProperties)` 78cb2d64b8f12451f56ca98ded8379a847b1a9adb50ce9dbaa18599abd79b737
- `TLspLOSProperties#TLspLOSProperties(TLspLOSProperties)` 01b3a5f27ad8ed0b8d79860cbaeef1646314d62638cd8d0f1eced1dfb44b8507
- `TLspLOSProperties#setRadius(double)` e219d4f58455c29a6295ef828c204a487cf52c28682eb14cd10f273b7126cd2a
- `TLspLOSProperties#setCenterPoint(ILcdPoint)` 1201de21bb836f6cda452989caedd29816e39f85de887904286991b1f9d94fbd
- `TLspLOSProperties#setCenterPointAltitudeMode(TLcdCoverageAltitudeMode)` a91b646d0d2b2b69b8af011f72a304e614e36280dcb14635bd75be84e8cbc453
- `TLspLOSProperties#setCenterPointReference(ILcdGeoReference)` 183e9994d138c36d3b4c4a79f4485cdca2953a16eaf9dac41559a39141eab8c3
- `TLcdLonLatHeightPoint#TLcdLonLatHeightPoint(double,double,double)` 3d729967bb7432f37665f1d54226f22abc8d242e4fcb9f99ac3e333827cb25b8
- `TLcdCoverageAltitudeMode#ABOVE_GROUND_LEVEL` 65849bd1ccd4f99a0a4f0da95b69cf857e3bb5e0b09216378dfc9b202954b68c
- `TLcdDomainObjectContext#TLcdDomainObjectContext(Object,ILcdModel,ILcdLayer,ILcdView)` 48f79236695e6e0fd2d27c4261dbfccee186d75a987dd2040ab9eb1ef4d9f266
- `TLcdDomainObjectContext#getDomainObject()` eb50ca3ee4ad26b98ee33338be17df6b192500d269103d3c1ba86ffa88f50b8c
- `TLcdDomainObjectContext#getLayer()` 0df70f085271f5ab1fe3aac232cef055fbb17e4911c35b22fdbc26020f80b5be
