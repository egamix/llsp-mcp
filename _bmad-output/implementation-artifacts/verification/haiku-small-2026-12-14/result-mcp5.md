# Result: Observer sites, points 1-2

Status: the add-on is written, registered and compiles (javac exit 0). It is not run: the bundled development license expired 2024-11-17 and was not bypassed. Nothing is committed.

## Timing (wall clock)

- Start: 2026-12-14 19:10:50 +08:00 (2026-12-14T11:10:50.524Z), recorded in `.task_start.txt` before any other step.
- End: 2026-12-14 19:17:26 +08:00 (2026-12-14T11:17:26.080Z).
- Elapsed: 395.6 s.

## MCP calls (server `plugin:luciad:luciad`, contract `read-tools/5`)

| Tool | Calls | Notes |
|---|---|---|
| search_knowledge | 20 | |
| resolve_symbol | 12 | |
| get_record | 10 | |
| check_symbols | 10 | Run on the finished files and again after the compile fix. |
| index_status | 2 | The first call failed with INVALID_REQUEST (no `contractVersion`); the retry with `read-tools/5` returned sdkVersion 2024.0, state ACTIVE. |
| get_relationships | 0 | |
| **Total** | **54** | |

The `server-1788164661031` MCP connector failed to connect (ECONNREFUSED). It was not used; the luciad plugin server answered normally.

Evidence rules: no installed SDK docs, samples or config were read directly. The only use of the SDK install path was the `-cp ...\lib\*` classpath in javac.

## Files changed or created

- `src/samples/lucy/frontend/mapcentric/observersites/ObserverSitesAddOn.java` (new): the add-on.
- `src/samples/lucy/frontend/mapcentric/observersites/ObserverSite.java` (new): the site point (`TLcdLonLatHeightPoint` subclass with name and observer height).
- `resources/samples/frontend/mapcentric/observersites/ObserverSitesAddOn.cfg` (new): configuration.
- `resources/samples/frontend/mapcentric/map_centric_addons.xml` (modified): one `<addon>` entry added after the On-boarding help add-on.
- `sources.txt` (regenerated, gitignored): 67 entries, the 65 existing sources plus the 2 new ones. The earlier 76-line file was overwritten and not reconstructed.
- `compile_attempt1.log`, `compile_attempt2.log`, `.task_start.txt` (new, scratch): can be deleted.

## Compile attempts

1. **Attempt 1: failed (1 error).**
   `ObserverSitesAddOn.java:161: error: unreported exception TLcdOutOfBoundsException; must be caught or declared to be thrown`, at `worldTransformation.worldPoint2modelSFCT(worldPoint, lonLatHeight)`.
   Cause: the method declares `throws TLcdOutOfBoundsException` (record `7536f95869cf0acd`, "if the world point is outside the valid area of the projection").
   Fix: imported `com.luciad.util.TLcdOutOfBoundsException` (record `97ea043477b006c7`) and wrapped the call in try/catch. A click outside the valid area creates no site.
2. **Attempt 2: succeeded (exit 0).** Only the usual "unchecked or unsafe operations" note from the existing sample code.
3. **Extra lint run** (`javac -Xlint:all` on the two new files, output to scratch): exit 0, 11 warnings, none fixed: missing `serialVersionUID` on the serializable-by-inheritance classes, and an unused try-with-resources variable `lock` in `addSite`.

Symbol-check corrections during writing (not compile errors): the first checks used the wrong package for `TLspShapeLayerBuilder` (`layer` instead of `layer.shape`) and for `TLcdLockUtil` (`com.luciad.util` instead of `com.luciad.util.concurrent`); both were UNKNOWN_IN_SCOPE and were corrected to EXACT. `ILcyUserInterfaceManager` was corrected to `TLcyUserInterfaceManager`. The three-argument `TLcyActionBarManager#insertInConfiguredActionBars` was UNKNOWN_IN_SCOPE, so the code uses `TLcyActionBarUtil` instead. `ILcdFireEventMode#NO_EVENT` and `TLspDataObjectLabelTextProviderStyle#newBuilder` were not used in the final code.

## Luciad classes and members used

All names below were returned as `EXACT` by `check_symbols` (record ID given). A path is given only where the MCP output tied it to that record; "not captured" means the record ID is verified but I did not keep its path.

**Lucy add-on and environment**

| Name | Record ID | Source path |
|---|---|---|
| `com.luciad.lucy.addons.ALcyPreferencesAddOn` (class) | 2f2491d56b55fb22 | com/luciad/lucy/addons/ALcyPreferencesAddOn.html |
| `ALcyPreferencesAddOn(String,String)` (constructor) | c098fb2b1aefddc8 | not captured |
| `ALcyPreferencesAddOn#getPreferences()` | c1a7ef0d090511e7 | not captured |
| `ALcyPreferencesAddOn#getLucyEnv()` | eb28bc1cd085691e | not captured |
| `ALcyAddOn#plugInto(ILcyLucyEnv)` | 4f911260a57a854c | not captured |
| `ALcyAddOn#unplugFrom(ILcyLucyEnv)` | ee8cc11a6f47d941 | not captured |
| `com.luciad.lucy.ILcyLucyEnv#getCombinedMapManager()` | c8ab4d3580882ad0 | com/luciad/lucy/ILcyLucyEnv.html |
| `ILcyLucyEnv#getUserInterfaceManager()` | 6873a8486918cc2d | com/luciad/lucy/ILcyLucyEnv.html |
| `com.luciad.lucy.map.TLcyCombinedMapManager#getActiveMapComponent()` | a89bfc14ef32fa08 | not captured |
| `com.luciad.lucy.gui.TLcyUserInterfaceManager#getActionBarManager()` | 4cbeffab5f07a332 | not captured |

**Action bars**

| Name | Record ID | Source path |
|---|---|---|
| `com.luciad.lucy.gui.TLcyActionBarManager` (class) | 51bf7fc0fd5a3a9e | com/luciad/lucy/gui/TLcyActionBarManager.html |
| `com.luciad.lucy.gui.TLcyActionBarUtil.ID_KEY` | d9ff66deb99eb877 | not captured |
| `TLcyActionBarUtil#insertInConfiguredActionBars(ILcdAction,Object,TLcyActionBarManager,ALcyProperties)` | 3deef97c7433191f | com/luciad/lucy/gui/TLcyActionBarUtil.html |
| `TLcyActionBarUtil#removeFromConfiguredActionBars(ILcdAction,Object,TLcyActionBarManager,ALcyProperties)` | 1d131425c460193e | com/luciad/lucy/gui/TLcyActionBarUtil.html |
| `com.luciad.lucy.util.properties.ALcyProperties#getDouble(String,double)` | 379bcd022b7ee7f1 | com/luciad/lucy/util/properties/ALcyProperties.html |

**Actions and events**

| Name | Record ID | Source path |
|---|---|---|
| `com.luciad.gui.ALcdAction` (class) | 8c6817929d51bca8 | com/luciad/gui/ALcdAction.html |
| `ALcdAction()` (constructor) | 77569f7e1b9917ef | not captured |
| `ALcdAction#actionPerformed(ActionEvent)` (override) | none returned | not captured |
| `com.luciad.gui.ILcdAction#NAME` | 47ed8fe740e3de01 | not captured |
| `ILcdAction#putValue(String,Object)` | 94e85bb85009e289 | not captured |
| `com.luciad.gui.TLcdActionAtLocationEvent` (class) | db97f0f25acf3862 | com/luciad/gui/TLcdActionAtLocationEvent.html |
| `TLcdActionAtLocationEvent#getLocation()` | e65f6638d0e69da1 | com/luciad/gui/TLcdActionAtLocationEvent.html |

**Lightspeed view, map and controllers**

| Name | Record ID | Source path |
|---|---|---|
| `com.luciad.lucy.map.lightspeed.ILcyLspMapComponent` (class) | 2a3125bce03fc4c0 | com/luciad/lucy/map/lightspeed/ILcyLspMapComponent.html |
| `ILcyLspMapComponent#getMainView()` | 3e357dcdfa8ec70b | not captured |
| `com.luciad.view.lightspeed.ILspView` (class) | 8815f95b2fc90483 | com/luciad/view/lightspeed/ILspView.html |
| `ILspView#getViewXYZWorldTransformation()` | 5b6939998924c795 | com/luciad/view/lightspeed/ILspView.html |
| `ILspView#getXYZWorldReference()` | 8815f95b2fc90483 | com/luciad/view/lightspeed/ILspView.html |
| `ILspView#getController()` | a19e91493acd1098 | not captured |
| `ILspView#setController(ILspController)` | 74c6762af98b9823 | not captured |
| `ILspView#addLayer(ILspLayer)` | 2e1f2de10413c0bc | not captured |
| `ILspView#removeLayer(ILcdLayer)` (inherited from `ILcdTreeLayered`) | d227d3260603147e | com/luciad/view/ILcdTreeLayered.html |
| `ALspViewXYZWorldTransformation#toolkitPoint2WorldSFCT(Point,ILcd3DEditablePoint)` | 37b8d168b5351fe5 | com/luciad/view/lightspeed/camera/ALspViewXYZWorldTransformation.html |
| `com.luciad.view.lightspeed.controller.ILspController` (type) | 09223ff309b9111a | com/luciad/view/lightspeed/controller/ILspController.html |
| `ALspController#appendController(ILspController)` | efe1633a8e910d75 | com/luciad/view/lightspeed/controller/ALspController.html |
| `com.luciad.view.lightspeed.controller.TLspClickActionController(ILcdAction,int)` | 51f7a55100c0aa85 | com/luciad/view/lightspeed/controller/TLspClickActionController.html |
| `com.luciad.view.lightspeed.layer.ILspLayer` (type) | 0118fabd502707e5 | not captured |

**Layer and styles**

| Name | Record ID | Source path |
|---|---|---|
| `TLspShapeLayerBuilder.newBuilder()` | 1a15b82eb5258c01 | com/luciad/view/lightspeed/layer/shape/TLspShapeLayerBuilder.html |
| `TLspShapeLayerBuilder#model(ILcdModel)` | f4dcf37908399e01 | com/luciad/view/lightspeed/layer/shape/TLspShapeLayerBuilder.html |
| `TLspShapeLayerBuilder#label(String)` | ba5a7220eb16ade3 | com/luciad/view/lightspeed/layer/shape/TLspShapeLayerBuilder.html |
| `TLspShapeLayerBuilder#labelStyles(TLspPaintState,ALspStyle[])` | 741c67f9ec1976ab | com/luciad/view/lightspeed/layer/shape/TLspShapeLayerBuilder.html |
| `TLspShapeLayerBuilder#build()` | 521ec56eaecd04f4 | not captured |
| `com.luciad.view.lightspeed.layer.TLspPaintState#REGULAR` | 0eece0ec819a8afe | not captured |
| `com.luciad.view.lightspeed.style.TLspTextStyle#newBuilder()` | 98ba23da89bab317 | com/luciad/view/lightspeed/style/TLspTextStyle.html |
| `TLspTextStyle.Builder#build()` | 487633f50ab0da8c | com/luciad/view/lightspeed/style/TLspTextStyle.html |

**Models, references and points**

| Name | Record ID | Source path |
|---|---|---|
| `com.luciad.model.TLcdVectorModel(ILcdModelReference,ILcdModelDescriptor)` | c2bed9a7a0c652f2 | com/luciad/model/TLcdVectorModel.html |
| `TLcdVectorModel#addElement(Object,int)` | d24fb05cb8b66ced | com/luciad/model/TLcdVectorModel.html |
| `TLcdVectorModel#dispose()` | 65debb76c307830a | not captured |
| `com.luciad.model.TLcdModelDescriptor(String,String,String)` | df47099ff06d70bf | not captured |
| `com.luciad.model.ILcdModel#FIRE_LATER` | 1e861c59a94a2aa3 | com/luciad/model/ILcdModel.html |
| `ILcdModel#fireCollectedModelChanges()` | 06a7f3eb8e384517 | not captured |
| `com.luciad.util.concurrent.TLcdLockUtil#writeLock(Object)` | 068c9ba7bcb5119f | com/luciad/util/concurrent/TLcdLockUtil.html |
| `com.luciad.util.concurrent.TLcdLockUtil.Lock` | 8fe993b9cdb2e428 | not captured |
| `com.luciad.reference.TLcdGeodeticReference()` | 7ff5ffb87327d43a | not captured |
| `com.luciad.shape.shape3D.TLcdLonLatHeightPoint(double,double,double)` (superclass of ObserverSite) | 3d729967bb7432f3 | com/luciad/shape/shape3D/TLcdLonLatHeightPoint.html |
| `com.luciad.shape.shape3D.TLcdXYZPoint()` | 414464127330787a | not captured |
| `com.luciad.transformation.TLcdDefaultModelXYZWorldTransformation()` | 7b9f079c7938973e | not captured |
| `TLcdDefaultModelXYZWorldTransformation#setXYZWorldReference(ILcdXYZWorldReference)` | 865b9b406924cedf | not captured |
| `TLcdDefaultModelXYZWorldTransformation#setModelReference(ILcdModelReference)` | d5f0ca5f090a2d31 | not captured |
| `TLcdDefaultModelXYZWorldTransformation#worldPoint2modelSFCT(ILcdPoint,ILcd3DEditablePoint)` | 7536f95869cf0acd | com/luciad/transformation/TLcdDefaultModelXYZWorldTransformation.html |
| `com.luciad.util.TLcdOutOfBoundsException` | 97ea043477b006c7 | com/luciad/util/TLcdOutOfBoundsException.html |

Not checked with `check_symbols`, so unverified in this report: the getters on `TLcdXYZPoint` (`getX`, `getY`, `getZ`) and the `ILcdPoint` getters that `ObserverSite` inherits. The lon/lat meaning of x and y is described under unverified items.

## Not verified

- **Runtime.** Nothing was run. The license expired on 2024-11-17 and was not bypassed. Behaviour of the action, the click controller, the layers and the removal on unplug is checked by reading and by compile only.
- **Menu and tool bar placement.** The config keys `ObserverSitesAddOn.observerSitesAction.menuBar.item = Observer sites` and `...toolBar.item = Observer sites` follow the form in records `3dd2abdf93cab914` and `fc991c2bbe086bce`. I did not confirm that a single menu item name becomes a top-level menu entry in this build.
- **Geodetic axis order.** Site coordinates are stored as lon = x, lat = y, height = z, in a `TLcdGeodeticReference`. This was assumed from SDK usage, not confirmed against a record that states it.
- **Controller chaining.** A click controller is appended to the view's current controller and the previous one is restored after one click. The `appendController` behaviour (record `efe1633a8e910d75`) is verified as a signature only.
- **Threading.** The write lock and `FIRE_LATER` / `fireCollectedModelChanges()` pattern follows the usage rules in record `7413ea195489fe1c`. It compiles but has not been exercised on the painting thread.
- **Stale classes.** `classes/` contains class files from an earlier build (18:25) for `observersites` classes such as `ObserverSiteController`, `ObserverSiteFormat`, `ObserverSiteLOSAddOn`, `ObserverSitePanel`, `ObserverSiteModels`. No source matches them. They were not created or deleted by me and are still there. If `classes/` is on the runtime classpath they could be loaded instead of the new classes.
- **Site naming.** `Site N` numbering is per add-on lifetime; a re-plug starts again at `Site 1`. This is my interpretation of "created on first use" and is not confirmed with a user.

## Interpretive choices

- The action is global (null context), so it appears in the menu bar and in every map tool bar.
- The menu entry is top-level, named "Observer sites".
- One click places one site; the previous controller is restored afterwards.
- Clicks outside the valid area of the projection are ignored.
- The observer height default is 30 m, read from `ObserverSitesAddOn.defaultObserverHeight` in the config file.
- Layers are added once per view and removed on unplug, together with the model (`dispose()`).
