# Observer sites add-on - result (MCP run)

## Time
Start 2026-12-11 17:18:31 (MPST), end 17:26:26. Elapsed 475 s (epoch 1796980711 to 1796981186).

## MCP calls (29 delivered, plus 1 call rejected by the client for bad JSON)
- index_status 1
- search_knowledge 11
- get_record 8 (one of them included a record ID I made up, answered NOT_FOUND)
- get_relationships 1
- resolve_symbol 3
- check_symbols 5 (one failed INVALID_REQUEST: 52 names, limit is 50; re-sent as 50)

## Compile attempts: 2
1. `cannot find symbol: TLcdAWTUtil.isEventDispatchThread()` (my guess, not an MCP-verified name). Fix: `javax.swing.SwingUtilities.isEventDispatchThread()` (JDK).
2. Compiles (only the unchecked-operations note from sample code).

Corrections made before compiling, from check_symbols verdicts:
- `TLspLOSProperties#setCenterPointAltitudeMode` takes `TLcdCoverageAltitudeMode`, not ILcdAltitudeMode.
- `TLcdCoverageAltitudeMode.ABOVE_TERRAIN` does not exist; found ABOVE_ELLIPSOID, ABOVE_GEOID, ABOVE_OBJECT.
- `TLcdLockUtil.writeLock` takes Object, not ILcdModel.
- `TLcyActionBarUtil.insertInConfiguredActionBars(ILcdAction, Object, TLcyActionBarManager, ALcyProperties)`.
- `ILspView.removeLayer` is inherited as ILcdTreeLayered#removeLayer(ILcdLayer) (not used in the end).
- TLcdModelChangedEvent#ELEMENTS_ADDED etc. not found in the index, so the model listener does not use event codes; it names unnamed sites and re-syncs the list.

## Files
- src/samples/lucy/frontend/mapcentric/observersites/ObserverSite.java
- src/samples/lucy/frontend/mapcentric/observersites/ObserverSitesAddOn.java
- resources/samples/frontend/mapcentric/observersites/ObserverSitesAddOn.cfg
- resources/samples/frontend/mapcentric/map_centric_addons.xml (add-on registered at the end of the list)

## Luciad API used and where it was verified (check_symbols EXACT unless noted)
- ALcyPreferencesAddOn (plugInto, unplugFrom, getPreferences, getLongPrefix, getShortPrefix, getLucyEnv): record 2f2491d5..., check_symbols; constructor (String,String) from the shipped sample MapCentricModelCustomizerAddOn (workspace copy, EXAMPLE 4a82c03f...).
- ALcyApplicationPaneTool.create(ALcyProperties,String,String,Supplier), plugInto, unplugFrom: records 06a367a3..., 45ccd3e9... (class doc has the add-on template and the cfg keys).
- TLcyActionBarUtil.insertInConfiguredActionBars + ID_KEY: records d9ff66de..., cf10a3d3... (Lucy training, "Insert in action bar"), check_symbols overload list. The cfg key pattern `<ID>.toolBar.item/groups` copied from existing map-centric cfg files in the workspace.
- ALcdAction, ILcdAction.NAME: check_symbols.
- TLcyLOSManager (getService via ILcyLucyEnv, canAddLOSCoverageFor, addLOSCoverage, removeLOSCoverage, getLOSModel): records 62882bf9..., ee017bed..., 6d06c3d1..., a491a55a..., a06f3858..., 26e75c56...
- TLcyLOSDomainObject (getLOSProperties, setLOSProperties): record d7b9f7dc....
- TLspLOSProperties (copy constructor, setRadius, getCenterPoint, setCenterPoint(ILcdPoint), setCenterPointAltitudeMode(TLcdCoverageAltitudeMode)): record 6efe808c..., check_symbols; modify pattern (write lock, new properties, setLOSProperties, elementChanged, fireCollectedModelChanges) from guide record 29df1174... and sample 4cba06d8....
- TLcdCoverageAltitudeMode.ABOVE_OBJECT: search hit dabab608... (doc: "heights relative to a reference object").
- TLcdDomainObjectContext(Object,ILcdModel,ILcdLayer,ILcdView): check_symbols, resolve_symbol.
- TLcdLockUtil.Lock / writeLock(Object) / readLock(Object): check_symbols, guide 29df1174....
- ILcdFireEventMode FIRE_NOW/FIRE_LATER, ILcdModel.elementChanged(Object,int), fireCollectedModelChanges, elements(), removeAllElements(int), addModelListener: check_symbols.
- TLcdVectorModel(ILcdModelReference,ILcdModelDescriptor), addElement(Object,int), TLcdModelDescriptor(String,String,String), TLcdGeodeticReference (class only; no-arg constructor not checked, compiles): check_symbols.
- TLcdLonLatHeightPoint (ctor(double,double,double), getX/getY/getZ, move3D): check_symbols.
- TLspShapeLayerBuilder (newBuilder, model, label, layerType, selectable, bodyEditable, bodyEditor, bodyStyler, build), ILspLayer.LayerType.EDITABLE, TLspPaintState REGULAR/SELECTED, TLspShapeEditor, TLspLayer: records 70541e76... (editable layer guide), 60fc1219... (LOS sample layer), check_symbols.
- TLspIconStyle.newBuilder().icon(..).build(), TLcdSymbol(int,int,Color,Color), FILLED_CIRCLE: records 2c763e10..., d29f187d..., check_symbols.
- TLspCreateController(ALspCreateControllerModel), setActionToTriggerAfterCommit, addUndoableListener, ALspCreateControllerModel.getLayer/create, TLspSetControllerAction(ILspView,ILspController), ILspView getController/setController/addLayer: records 1c346502..., 2938cd5a... (samples), check_symbols.
- ILcdLayer selection API (addSelectionListener, selectedObjects, selectObject(Object,boolean,int), clearSelection(int), fireCollectedSelectionChanges), ILcdSelectionListener, TLcdSelectionChangedEvent: check_symbols (ILspLayer toImplement list).
- ILcdModelListener, TLcdModelChangedEvent#elements: check_symbols.
- TLcyCombinedMapManager (getActiveMapComponent, addMapManagerListener(listener,boolean)), ILcyLspMapComponent#getMainView, TLcyGenericMapManagerEvent: check_symbols and the workspace sample SideBarFormatBarAddOn.
- TLcyWorkspaceManager#addWorkspaceCodecDelegate, ALcyWorkspaceCodecDelegate (getUID, encode, decode), ALcyWorkspaceCodec: records c548f62d..., check_symbols; pattern from workspace sample MapCentricWorkspaceCodecDelegate (used in Main).
- TLcyStringProperties.putString, ALcyProperties.getString, TLcyStringPropertiesCodec.encode/decode: check_symbols.
- TLcdAWTUtil.invokeLater/invokeAndWait, TLcdXYZPoint(double,double,double): check_symbols.

## Approved explanations (DERIVED_EXPLANATION) found and used
- 2b53df48... (terrain analysis add-ons: TLcyLOSManager via getService, EDT only, lock LOS model, new TLspLOSProperties, center point/altitude mode come from createCenterPointShapeProvider): used for the LOS design.
- b2864000... (LOS coverages configured through TLspLOSProperties): used.
- 7cf81b4a... (action bar API), 54bfe124... (application pane tool + workspace/preferences), e5b68076... (workspaces): read as snippets in search results, used for the structure. The explanations only gave structure; exact signatures came from API records and check_symbols.

## Not verified / differences
- Not run (license expired), so behaviour is untested: create controller finishing after one click, reset of the previous controller, selection sync, LOS result, workspace round trip.
- Altitude mode: I set ABOVE_OBJECT so Z is the observer height above the terrain. The index only says "relative to a reference object"; whether that means terrain under the point is not confirmed. Fallback would be overriding TLcyLOSAddOn#createCenterPointShapeProvider (documented in guide f9f41fa7...).
- Center point reference: I keep the one Lucy sets and only change Z; not verified that it matches the sites model reference.
- cfg keys: `toolBar` for the action (menu path "Data, Observer sites") and `menuBar...insert=false, active=true`, location=1 for the panel, copied from existing map-centric cfgs. I did not verify that the toolbar shows both a menu entry and a button; the entry has no icon.
- Workspace: stored through ALcyWorkspaceCodecDelegate (name, lon, lat, height per site). Whether the delegate is called before or after the new map exists on load is unknown; sites are kept pending and applied when a Lightspeed map component is added (map manager listener). The listener's generic type uses ILcdView/ILcdLayer as in the sample.
- Selected site is not saved in the workspace; coverage shows again after the user selects a site.
- Creating a site via TLspCreateController relies on the layer's TLspShapeEditor handling TLcdLonLatHeightPoint (3D editable point). Not verified by documentation.
- On every move/height change the coverage is removed and re-added (simple, but slower than updating in place).
- TLcdModelChangedEvent codes and TLcdAWTUtil.isEventDispatchThread were not found; handled as described above.
- Not done differently: "menu and toolbar" is a single configured action bar entry in the map-centric front end; no separate toolbar icon.
