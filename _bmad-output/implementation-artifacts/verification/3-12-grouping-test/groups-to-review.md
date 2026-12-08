# 3.12 grouping test: groups to review

Each topic shows the groups that hold the most of its first 50 search hits. A = vector grouping only (RAPTOR-style). B = vectors plus shared API types (GraphRAG-style).
Reason: `vector` = closer to the other members than 95% of random pairs; `shared API` = uses an API type another member uses (types used by over 5% of all units are ignored); `weak` = neither.

## labelling data on the map

14 of the 50 hits are article sections, training sections or samples.

### A17: 17 members (2 article, 15 sample); 4 search hits
Most shared API types: ILcdBounds, ILcdGXYContext, TLcdLonLatBounds, ILcdGXYLayerFactory, TLcdLayer, TLcdGXYPainterColorStyle

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | GXY — Street Labeling (hit) | both | ILcdGXYMultiLabelPriorityProvider, TLcdGXYCurvedPathLabelLocation, TLcdGXYCurvedPathLabelPainter, ALcdGXYLabelStamp |
| sample | GXY — Creating AIS objects using a geodetic reference | both | ILcdGXYMultiLabelPainter, ILcdGXYLabelPainterProvider, ILcdGXYLabelPainter, TLcdStrokeLineStyle |
| sample | GXY — Offset icons | both | ILcdCollectedLabelInfoDependencyProvider, TLcdCollectedLabelInfo, TLcdCollectedLabelInfoList, TLcdLabelIdentifier |
| sample | GXY — Labeling (gxy.labels.placement) | both | ILcdGXYMultiLabelPriorityProvider, TLcdGXYCurvedPathLabelLocation, TLcdGXYCurvedPathLabelPainter, ALcdGXYDiscretePlacementsLabelingAlgorithm |
| sample | GXY — Contours | both | TLcdGXYCurvedPathLabelLocation, TLcdGXYCurvedPathLabelPainter, TLcdGXYAsynchronousLabelPlacer, TLcdGXYCurvedPathLabelingAlgorithm |
| sample | Realtime / GXY — Displaying dynamic data | both | TLcdGXYAsynchronousLabelPlacer, ALcdLabelLocations, ILcdGXYLabelingAlgorithm, ILcdGXYEditableLabelsLayer |
| sample | GXY — Painter styles | both | TLcdGXYComplexStroke, TLcdDomainObjectContext, ILcdGXYEditorProvider, ILcd2DEditablePointList |
| sample | GXY — Icons | both | TLcdGXYDataObjectLabelPainter, TLcdGXYLabelPainter, TLcdDataTypeBuilder, TLcdGXYIconPainter |
| sample | GXY — Interactive labels (hit) | both | ALcdGXYLabelStamp, TLcdGXYAsynchronousLabelPlacer, ILcdGXYMultiLabelPainter, TLcdGXYStampLabelPainter |
| sample | Realtime / GXY — Dynamically offset icons (realtime.gxy.offsetIcon) (hit) | both | ILcdCollectedLabelInfoDependencyProvider, Conflict, TLcdLabelPlacement, TLcdCollectedLabelInfo |
| sample | GXY — Element densities | both | TLcdSHPModelDecoder, ILcdGXYPainterStyle, TLcdInterval, ALcdGXYPen |
| sample | GXY — Labeling (gxy.labels.createalgorithm) (hit) | both | Conflict, TLcdLabelPlacement, ILcdGXYMultiLabelPriorityProvider, TLcdCollectedLabelInfo |
| sample | GXY — Painter implementations | both | ALcdGXYLabelStamp, TLcdGXYStampLabelPainter, TLcdGXYPainterColorStyle, ALcdGXYPen |
| sample | GXY — Highlighting | both | TLcdDomainObjectContext, ILcdGXYLayerSubsetList, TLcdG2DLineStyle, TLcdGXYContext |
| sample | GXY — Painter, shape composition | both | ILcdGXYEditorProvider, ILcdGXYPen, TLcdGXYPainterColorStyle, TLcdGXYPointListPainter |
| article | articles/tutorial/performance/gxy_performance.html — Performance guidelines for GXY views | shared API | TLcdGXYViewJPanel |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — Advanced GXY labeling topics | weak |  |

### A38: 19 members (19 article); 4 search hits
Most shared API types: TLspLayer, TLspPaintState, ILcdGXYAsynchronousLayerWrapper, ALspStyle, TLcdSymbol, TLspContext

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/tutorial/vectorpainting/labeling/basic_labeling.html — The full code | both | TLspLabelLocationProvider, TLspOnPathLabelingAlgorithm, ILspLabelingAlgorithm, TLspPinLineStyle |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — The full code (hit) | both | TLcdBoxIcon, TLcdGXYInPathLabelingAlgorithm, TLcdGXYOnPathLabelingAlgorithm, ILcdGXYLabelPainterProvider |
| article | articles/tutorial/vectorpainting/basicbodystyler.html — The full code | both | TLcdLayerTree, TLspLayer, TLcdSymbol, TLspFillStyle |
| article | articles/tutorial/vectorpainting/basicpainterprovider.html — The full code | both | TLcdBoxIcon, TLcdStrokeLineStyle, ILcdGXYPainterStyle, TLcdGXYPainterColorStyle |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — Cities layer: distinct labels for distinct cities at custom locations | both | ILcdGXYLabelPainterProvider, ILcdGXYLabelPainter, TLcdGXYDataObjectLabelPainter, ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — Background layer: use a fixed property as label (hit) | both | TLcdGXYInPathLabelingAlgorithm, ILcdGXYLabelingAlgorithm, TLcdGXYDataObjectLabelPainter, ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling.html — Rivers layer: labels along a line | both | TLspOnPathLabelingAlgorithm, ILspLabelingAlgorithm, TLspDataObjectLabelTextProviderStyle, TLspLabelStyler |
| article | articles/tutorial/vectorpainting/basicbodystyler.html — Background layer: the same styling for all objects | both | TLspLayer, TLspFillStyle, ALspStyle, TLspPaintState |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling.html — Cities layer: distinct labels for distinct cities at a custom location | both | TLspLabelLocationProvider, TLspPinLineStyle, TLspDataObjectLabelTextProviderStyle, ALspLabelStyleCollector |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling.html — Background layer: use a fixed property as label (hit) | both | TLspDataObjectLabelTextProviderStyle, TLspTextStyle, TLspLayer, ALspStyle |
| article | articles/tutorial/vectorpainting/basicbodystyler.html — Cities layer: distinct icons for distinct cities | both | TLcdSVGIcon, TLcdImageIcon, TLspLayer, TLcdSymbol |
| article | articles/tutorial/vectorpainting/basicpainterprovider.html — Background layer: same styling for all objects | both | ILcdGXYPainterStyle, TLcdGXYPainterColorStyle, ALcdGXYAreaPainter, TLcdGXYShapePainter |
| article | articles/tutorial/vectorpainting/basicpainterprovider.html — Cities layer: different icons for different cities | both | TLcdBoxIcon, TLcdSVGIcon, TLcdGXYIconPainter, ILcdGXYPainterProvider |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — Rivers layer: labels along a line | both | TLcdGXYOnPathLabelingAlgorithm, ILcdGXYLabelingAlgorithm, TLcdGXYDataObjectLabelPainter, ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/vectorpainting/basicpainterprovider.html — Rivers layer: different styling for selected objects | both | TLcdStrokeLineStyle, ILcdGXYPainterStyle, TLcdGXYShapePainter, ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling.html — Goal (hit) | vector |  |
| article | articles/tutorial/vectorpainting/basicbodystyler.html — Rivers layer: different styling for selected objects | both | TLspLayer, ALspStyle, TLspPaintState, TLspLineStyle |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — Goal | vector |  |
| article | articles/guide/vectorpainting/vectorstyles.html — Defining vector styles: TLspLineStyle, TLspFillStyle,TLspIconStyle, and more | weak |  |

### B122: 18 members (11 article, 7 sample); 4 search hits
Most shared API types: ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds, TLcdGXYLabelPainter, ILcdGXYEditableLabelsLayer

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | GXY — Labeling (gxy.labels.placement) | both | ILcdGXYMultiLabelPriorityProvider, TLcdGXYCurvedPathLabelLocation, TLcdGXYCurvedPathLabelPainter, ALcdGXYDiscretePlacementsLabelingAlgorithm |
| sample | GXY — Offset icons | both | TLcdGXYCompositeLabelPainter, TLcdGXYLabelPainterAdapter, ILcdCollectedLabelInfoDependencyProvider, TLcdCollectedLabelInfo |
| article | articles/guide/gxylabeling/gxylabeling.html — Working with label locations | both | TLcdGXYAsynchronousLabelPlacer, TLcdGXYCurvedPathLabelingAlgorithm, TLcdGXYLocationListLabelingAlgorithm, ALcdLabelLocations |
| sample | GXY — Street Labeling (hit) | both | ILcdGXYMultiLabelPriorityProvider, TLcdGXYCurvedPathLabelLocation, TLcdGXYCurvedPathLabelPainter, ALcdGXYDiscretePlacementsLabelingAlgorithm |
| article | articles/guide/gxylabeling/gxylabeling.html — A typical labeling scenario | both | TLcdGXYLocationListLabelingAlgorithm, ILcdGXYLabelPainter2, ILcdGXYLabelPainterProvider, ILcdGXYLabelingAlgorithm |
| article | articles/guide/gxylabeling/gxylabeling.html — Painting labels | both | TLcdGXYCompositeLabelPainter, TLcdGXYLabelPainterAdapter, ALcdGXYLabelStamp, TLcdGXYStampLabelPainter |
| sample | GXY — Labeling (gxy.labels.createalgorithm) (hit) | both | Conflict, TLcdLabelPlacement, ILcdGXYMultiLabelPriorityProvider, ILcdLabelConflictChecker |
| sample | Realtime / GXY — Dynamically offset icons (realtime.gxy.offsetIcon) (hit) | both | ILcdCollectedLabelInfoDependencyProvider, Conflict, TLcdLabelPlacement, TLcdGXYContinuousLabelingAlgorithm |
| sample | Realtime / GXY — Displaying dynamic data | both | TLcdGXYAsynchronousLabelPlacer, ALcdLabelLocations, ILcdGXYLabelingAlgorithm, ILcdGXYEditableLabelsLayer |
| sample | GXY — Interactive labels (hit) | both | ALcdGXYLabelStamp, TLcdGXYAsynchronousLabelPlacer, ILcdGXYMultiLabelPainter, TLcdGXYStampLabelPainter |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — The labeling process | both | ALcdLabelLocations, ILcdGXYLabelPainter2, ILcdGXYLabelPainter, ILcdGXYEditableLabelsLayer |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — Implementing your own placement algorithm | both | ILcdLabelConflictChecker, ALcdGXYDiscretePlacementsLabelingAlgorithm, ILcdGXYLabelingAlgorithm |
| article | articles/guide/gxylabeling/gxylabeling.html — Labeling vector data in a GXY view | vector |  |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — Implementing your own label painter | both | ILcdGXYLabelPainter2 |
| article | articles/guide/lucy/gxymap/label_placement.html — Customizing label placement | both | ILcdGXYLabelingAlgorithm |
| article | articles/guide/realtime/label_decluttering.html — Label decluttering in a GXY view | both | TLcdGXYContinuousLabelingAlgorithm, TLspContinuousLabelingAlgorithm |
| article | articles/guide/realtime/label_decluttering.html — Continuous label decluttering | shared API | TLcdGXYContinuousLabelingAlgorithm, TLspContinuousLabelingAlgorithm |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — Advanced GXY labeling topics | weak |  |

### B34: 24 members (24 article); 2 search hits; split from p34
Most shared API types: ILcdGXYAsynchronousLayerWrapper, TLcdMapJPanel, TLcdLayerTree, ILcdGXYPainterStyle, TLcdGXYShapePainter, TLcdGXYDataObjectLabelPainter

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/tutorial/vectorpainting/basicpainterprovider.html — The full code | both | TLcdBoxIcon, TLcdStrokeLineStyle, ILcdGXYPainterStyle, TLcdGXYPainterColorStyle |
| article | articles/tutorial/gxyrasterpainting/basicgxyrasterstyling.html — The full code | both | TLcdGXYHatchedFillStyle, TLcdGXYImagePainter, TLcdLayerTree, TLcdMapJPanel |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — The full code (hit) | both | TLcdBoxIcon, TLcdGXYInPathLabelingAlgorithm, TLcdGXYOnPathLabelingAlgorithm, ILcdGXYLabelPainterProvider |
| article | articles/tutorial/wms/gxy_wms_visualization.html — Visualize WMS data on a GXY map | both | TLcdWMSProxyGXYLayerFactory, TLcdGXYTiledWMSProxyPainter, TLcdOGCWMSProxyModelDecoder, TLcdWMSDataSource |
| article | articles/tutorial/wcs/gxy_wcs_visualization.html — Visualize WCS data on a GXY map | both | ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/wmts/gxy_wmts_visualization.html — Visualize WMTS data on a GXY map | both | ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/osmrastertiles/gxy_osm_raster_tiles_visualization.html — Visualize OpenStreetMap raster tiles data on a GXY map | both | TLcdGXYImagePainter, ILcdGXYAsynchronousLayerWrapper, TLcdGeodeticReference |
| article | articles/guide/wms/tiled_wms.html — GXY view: switching between tiled and single image requests | both | TLcdWMSProxyGXYLayerFactory, TLcdGXYTiledWMSProxyPainter, TLcdOGCWMSProxyModelDecoder, TLcdWMSDataSource |
| article | articles/tutorial/gxyrasterpainting/basicgxyrasterstyling.html — Apply custom styling to the Treviso layer | both | TLcdGXYHatchedFillStyle, TLcdGXYImagePainter, ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — Background layer: use a fixed property as label (hit) | both | TLcdGXYInPathLabelingAlgorithm, ILcdGXYLabelingAlgorithm, TLcdGXYDataObjectLabelPainter, ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/fusionclient/gxy_fusionclient_visualization.html — Visualize LuciadFusion coverages data on a GXY map | both | ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/mgcp/gxy_mgcp_visualization.html — Visualize MGCP data on a GXY map | both | ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/vectorpainting/basicpainterprovider.html — Background layer: same styling for all objects | both | ILcdGXYPainterStyle, TLcdGXYPainterColorStyle, ALcdGXYAreaPainter, TLcdGXYShapePainter |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — Cities layer: distinct labels for distinct cities at custom locations | both | ILcdGXYLabelPainterProvider, ILcdGXYLabelPainter, TLcdGXYDataObjectLabelPainter, ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/gxyrasterpainting/basicgxyrasterstyling.html — Apply default styling to the background layer | both | ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/milsym/gxy_milsym_visualization.html — Visualize MilSym data on a GXY map | both | ILcdGXYAsynchronousLayerWrapper, TLcdGeodeticReference |
| article | articles/tutorial/mbtiles/mbtiles.html — Visualizing image tiles | both | ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/selection/gxy_selection.html — Initial setup | both | TLcdLayerTree, TLcdMapJPanel, ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/vectorpainting/basicpainterprovider.html — Cities layer: different icons for different cities | both | TLcdBoxIcon, TLcdGXYIconPainter, ILcdGXYPainterProvider, TLcdSymbol |
| article | articles/tutorial/panoramics/gxy_pano_visualization.html — Visualize Panoramic image data locations on a GXY map | shared API | ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/pegasus/gxy_pegasus_visualization.html — Visualize Pegasus data on a GXY map | shared API | ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/vectorpainting/basicpainterprovider.html — Rivers layer: different styling for selected objects | shared API | TLcdStrokeLineStyle, ILcdGXYPainterStyle, TLcdGXYShapePainter, ILcdGXYAsynchronousLayerWrapper |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — Rivers layer: labels along a line | shared API | TLcdGXYOnPathLabelingAlgorithm, ILcdGXYLabelingAlgorithm, TLcdGXYDataObjectLabelPainter, ILcdGXYAsynchronousLayerWrapper |
| article | articles/howto/wms/server_rotation.html — How to keep labels upright when rotating maps | weak |  |

## let the user create and edit shapes

12 of the 50 hits are article sections, training sections or samples.

### A69: 26 members (6 article, 19 sample, 1 training); 5 search hits
Most shared API types: TLcdIconFactory, ILcdPoint, ILspAWTView, TLcdModelDescriptor, ILspController, ILcdIcon

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | Lightspeed — Custom controllers | both | TLspTouchAndHoldActionController, TLcdTouchDevice, TLspTouchNavigateController, TLspDomainObjectContext |
| sample | Lightspeed — Balloon | both | TLspBalloonManager, ALcdBalloonDescriptor, ILcdBalloonContentProvider, TLcdModelElementBalloonDescriptor |
| sample | GXY touch editing (hit) | both | ALcdGXYController, TLcdDeleteSelectionAction, TLcdGXYSetControllerAction, ILcdGXYChainableController |
| sample | Lightspeed custom touch controllers | both | TLspTouchAndHoldActionController, TLcdTouchDevice, TLspTouchNavigateController, TLcdTouchPoint |
| sample | GXY — Editing shapes (hit) | both | ALcdGXYSmartController, TLcdXYPolygon, TLcdDeleteSelectionAction, TLcdGXYSetControllerAction |
| sample | GXY — Balloon | both | TLcdGXYBalloonManager, ALcdBalloonDescriptor, ILcdBalloonContentProvider, TLcdSWIcon |
| sample | JavaFX Lightspeed editing | both | TLcdRedoAction, TLcdUndoAction, TLcdUndoManager, TLspSetControllerAction |
| sample | JavaFX Lightspeed balloons | both | TLspFXBalloonManager, ILcdFXBalloonContentProvider, ALcdBalloonDescriptor, TLcdModelElementBalloonDescriptor |
| sample | Lightspeed — Interactive labels | both | ALspController, TLspEditController, TLspPaintRepresentationState, TLspPaintRepresentation |
| sample | Lightspeed — Editing - shapes (hit) | both | TLspEditOperation, TLspEditContext, TLcdExtrudedShape, TLcdAWTEventFilterBuilder |
| sample | JavaFX Lightspeed touch editing (hit) | both | TLspFXView, TLspLayer |
| sample | GXY — Undo sample | both | ALcdGXYSmartController, ALcdGXYController, TLcdDeleteSelectionAction, TLcdGXYSetControllerAction |
| sample | GXY — Tooltips | both | TLcdDomainObjectContext, TLcdIconFactory, TLcdDataProperty, ILcdLayer |
| sample | Lightspeed touch editing (hit) | both | ILspController, ILspInteractivePaintableLayer, ILspAWTView |
| sample | GXY — Multi-mode painter/editor | both | TLcdXYPolygon, ILcd2DEditablePointList, ILcdGXYEditorProvider, ILcdCloneable |
| sample | Lightspeed — Adding a custom shape to a Lightspeed view | both | TLspEditOperation, TLspEditContext, TLcdExtrudedShape, ALspCreateControllerModel |
| sample | GXY touch navigation | both | TLcdLonLatBounds, ILcdBounds |
| sample | Lightspeed touch navigation | vector |  |
| sample | GXY touch event simulation | both | TLcdTouchPoint, ILcdGXYChainableController, ILcdGXYController, TLcdImageIcon |
| article | articles/howto/view/balloons.html — Creating balloons | both | TLspFXBalloonManager, TLspBalloonManager, ILcdFXBalloonContentProvider, ALcdBalloonDescriptor |
| article | articles/guide/controllers/createtooltipcontroller.html — Creating a tooltip controller | both | ALspViewXYZWorldTransformation |
| article | articles/howto/gxyview/balloons.html — How to add balloons to a GXY view | shared API | TLcdGXYBalloonManager, TLspBalloonManager |
| article | articles/howto/view/balloons.html — How to add balloons to the view | weak |  |
| training | Lucy Training (with notes).md — Exercise 6.1 (Hints) | weak |  |
| article | articles/howto/view/balloons.html — Using labels instead of balloons | weak |  |
| | … 1 more | | |

### A104: 21 members (13 article, 6 sample, 2 training); 2 search hits
Most shared API types: TLspContext, TLspLineStyle, ALspStyleTargetProvider, ALspStyler, ALspStyle, ALspStyleCollector

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | Lightspeed — Highlighted style | both | ALspViewTouchInfo, TLspIsTouchedQuery, ILspPaintingOrder, ALspWorldTouchInfo |
| sample | Lightspeed — Stroked line styles | both | TLcdShapeUtil, ALspComplexStroke, TLspComplexStrokedLineStyle, TLcdEllipsoid |
| sample | Lightspeed — Editing - handle styling (hit) | both | TLspEditHandleStyler, ALspComplexStroke, TLspComplexStrokedLineStyle, TLspEditController |
| sample | Lightspeed — Animated style | both | ALcdAnimation, ALcdAnimationManager, TLcdSHPModelDescriptor, TLspFillStyle |
| sample | Lightspeed — Custom paint representation (hit) | both | TLspPaintRepresentation, TLspStyler, ALspStyleTargetProvider, ILspInteractivePaintableLayer |
| sample | Lightspeed — Fill style | both | TLcdExtrudedShape, TLcdLonLatPolygon, TLspStyler, TLspFillStyle |
| article | articles/howto/vectorpainting/roundedlines.html — Full code | both | TLcdRoundedPolyline, TLcdShapeUtil, TLcdRoundedPolygon, TLcdLonLatPolygon |
| article | articles/guide/plotpainting/acceleratedplotpainting.html — Styling and filtering your plot domain objects | both | TLspPlotStyle, TLspLabelStyler, ALspStyleTargetProvider, TLspIconStyle |
| article | articles/howto/vectorpainting/roundedlines.html — How to do it? | shared API | TLcdShapeUtil, ILcdPolygon, ILcdPolyline, ALspStyleTargetProvider |
| article | articles/guide/vectorpainting/parameterized_versus_regular_styling.html — When not to use parameterized styling ? | shared API | TLspPlotStyle, ILcdExpression |
| training | LuciadLightspeed Training (with notes).md — Edit handle styler | shared API | TLspEditHandleStyler, TLspEditController, ALspStyle |
| article | articles/howto/view/getpaintedobjectsinfo.html — Retrieve visualization information about objects | shared API | ALspViewTouchInfo, TLspIsTouchedQuery, ILspPaintingOrder, ALspWorldTouchInfo |
| article | articles/guide/vectorpainting/parameterized_versus_regular_styling.html — Introduction | shared API | ILcdExpression, TLspFillStyle, TLspIconStyle, TLspLineStyle |
| article | articles/guide/styles/styles.html — Using styles | shared API | ALspStyle |
| article | articles/guide/vectorpainting/parameterized_versus_regular_styling.html — When to use parameterized styling? | shared API | ILcdPoint |
| article | articles/guide/vectorpainting/vectorstyles.html — Painting shapes in view coordinates | shared API | TLspAWTView, ALspStyleTargetProvider, ILspStyler |
| article | articles/howto/vectorpainting/adjust_selection_colors.html — How to change the default orange selection color ? | shared API | TLspPaintRepresentationState, TLspLayer, TLspIconStyle, ALspStyler |
| article | articles/howto/view/animations.html — Using animations | shared API | ALcdAnimation, ALcdAnimationManager, ALspViewXYZWorldTransformation |
| training | LuciadLightspeed Training (with notes).md — Builder design pattern | shared API | TLspAWTView, TLspViewBuilder |
| article | articles/howto/vectorpainting/roundedlines.html — Rounding polygons and polylines | shared API | TLcdRoundedPolyline, TLcdRoundedPolygon, ILcdPolygon, ILcdPolyline |
| article | articles/guide/vectorpainting/parameterized_versus_regular_styling.html — When to use regular styling ? | weak |  |

### B173: 12 members (7 article, 1 sample, 4 training); 3 search hits; split from p200
Most shared API types: TLspEditController, ILspEditor, TLspShapeEditor, TLspEditHandleStyler, ILcdPoint, ILspController

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/guide/controllers/objectcreationediting.html — Working with editors and controllers | both | TLspCircleEditor, TLspShapeEditor, ILspEditor, TLspEditController |
| article | articles/guide/controllers/objectcreationediting.html — The editing process in a Lightspeed view | both | TLspHandleGeometryType, ALspCreateHandle, TLspPointToPointSnapper, TLspSnapOperation |
| article | articles/guide/controllers/objectcreationediting.html — Customizing the editing behavior | both | TLspCircleEditor, ALspOutlineResizeHandle, TLspObjectTranslationHandle, TLspPointSetHandle |
| article | articles/guide/controllers/objectcreationediting.html — The creation process in a Lightspeed view (hit) | both | ALspCreateHandle, TLspStaticCreateHandle, ALspEditHandle, ILspEditor |
| sample | Lightspeed — Editing - shapes (hit) | both | TLspPointToPointSnapper, TLspSnapOperation, TLspEditOperation, TLspEditContext |
| article | articles/tutorial/controllers/create_and_edit.html — Editing data on the map | both | TLspShapeEditor, ILspEditor, TLspEditController |
| training | LuciadLightspeed Training (with notes).md — Optionally: | both | TLspLabelEditor, TLspShapeEditor, ILspEditor |
| training | LuciadLightspeed Training (with notes).md — Step 2: Prepare the layer for editing (hit) | vector |  |
| article | articles/guide/controllers/objectcreationediting.html — Creating and editing domain objects in a Lightspeed view | vector |  |
| article | articles/guide/vectorpainting/labeling/lightspeedlabeling.html — Interacting with labels | both | TLspLabelEditor, ILspEditor, TLspEditController, ILspController |
| training | LuciadLightspeed Training (with notes).md — Step 1: Add an edit controller to the chain | both | TLspEditController |
| training | LuciadLightspeed Training (with notes).md — Edit handle styler | both | TLspHandleGeometryType, TLspEditHandleStyler, TLspEditController |

### B42: 14 members (7 article, 2 sample, 5 training); 1 search hits; split from p47
Most shared API types: TLspFXView, TLspAWTView, TLspViewBuilder, TLspSwingView, ILspAWTView

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/tutorial/firstapp/first_application.html — Creating the map | both | TLspAWTView, TLspFXView, TLspViewBuilder, ILspAWTView |
| article | articles/faq/javafx/getstarted_fxview.html — How do I get started with JavaFX? | both | TLspFXView |
| article | articles/tutorial/firstapp/first_application.html — Creating the Swing application UI | vector |  |
| training | LuciadLightspeed Training (with notes).md — JavaFX Framework | both | TLspSwingView, TLspAWTView, TLspFXView, TLspViewBuilder |
| training | LuciadLightspeed Training (with notes).md — · TLspViewBuilder | both | TLspSwingView, TLspAWTView, TLspFXView |
| article | articles/tutorial/firstapp/first_application.html — Creating the JavaFX application UI | weak |  |
| sample | JavaFX Lightspeed touch editing (hit) | shared API | TLspFXView |
| training | LuciadLightspeed Training (with notes).md — JavaFX Framework | weak |  |
| article | articles/tutorial/firstappgxy/first_gxy_application.html — Creating the application UI | weak |  |
| sample | JavaFX Lightspeed data viewer | shared API | TLspFXView |
| article | articles/tutorial/lightspeedindotnet/lightspeedindotnet.html — Architecture overview | shared API | TLspAWTView |
| training | LuciadLightspeed Training (with notes).md — Builder design pattern | shared API | TLspAWTView, TLspViewBuilder |
| article | articles/tutorial/printing/printing_fx.html — Using the JavaFX printing API | shared API | TLspFXView |
| training | LuciadLightspeed Training (with notes).md — Builder design pattern | weak |  |

## show terrain elevation in a 3D view

11 of the 50 hits are article sections, training sections or samples.

### A130: 28 members (27 article, 1 training); 8 search hits
Most shared API types: ILspTerrainSupport, ILcdHeightProvider, ILcdModelHeightProviderFactory, TLcyLOSAddOn, ILcdPoint, TLcdGXYViewBasedTerrainElevationProvider

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/guide/rasterpainting/terrainvisualization.html — Visualizing terrain elevation (hit) | both | ILspTerrainSupport, ILcdEarthTileSet |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Querying terrain data (hit) | both | ILspTerrainSupport, ILcdHeightProvider |
| article | articles/guide/tea/Tea_DeveloperGuide.html — Retrieving altitudes in a view (hit) | both | ILcdProfileView, TLcdGXYViewBasedTerrainElevationProvider |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Querying tile-based terrain data | both | ILspTerrainSupport, ILcdEarthTileSet |
| article | articles/guide/tea/Tea_DeveloperGuide.html — Computing distance over terrain | both | TLcdGXYViewBasedTerrainElevationProvider, ALcdTerrainElevationProvider |
| article | articles/faq/lucy/tea/shapevisibility/switch_altitude_provider.html — How to switch between fast and accurate height providers | both | ILcdAltitudeProvider, TLcyShapeVisibilityAddOn |
| article | articles/guide/tea/Tea_DeveloperGuide.html — Providing elevation data | both | TLcdGXYViewBasedTerrainElevationProvider, ALcdTerrainElevationProvider |
| article | articles/guide/vectorpainting/visualizeobjects3d.html — Visualizing objects in 3D (hit) | vector |  |
| article | articles/faq/lucy/tea/los/switch_altitude_provider.html — How to switch between fast and accurate height providers | both | TLcyLOSAddOn, ILcdAltitudeProvider |
| article | articles/guide/tea/hypsometry.html — Hypsometric calculations in a Lightspeed view | vector |  |
| article | articles/guide/rasterpainting/terrainvisualization.html — Visualizing terrain elevation in a Lightspeed view (hit) | vector |  |
| article | articles/howto/gxyview/retrieveheight.html — Using an ILcdHeightProvider | both | ALcdModelHeightProviderFactory, TLcdImageModelHeightProviderFactory, ILcdModelHeightProviderFactory, ILcdHeightProvider |
| article | articles/faq/lucy/tea/shapevisibility/specify_altitude_mode.html — How to adjust the interpretation of the elevation values | both | TLcyShapeVisibilityAddOn, ILcdPoint |
| article | articles/faq/lucy/tea/los/specify_altitude_mode.html — How to adjust the interpretation of the elevation values | both | TLcyLOSAddOn, ILcdPoint |
| article | articles/howto/gxyview/retrieveheight.html — Retrieving height data for 2D points | shared API | ILcdModelHeightProviderFactory, ILcdHeightProvider |
| article | articles/faq/elevation/altitude_exaggeration.html — How to apply vertical exaggeration | weak |  |
| article | articles/guide/lucy/customdata/support_custom_data.html — Registering and using ILcdModelHeightProviderFactory for height data | shared API | ALcdModelHeightProviderFactory, ILcdModelHeightProviderFactory, ILcdHeightProvider |
| training | LuciadLightspeed Training (with notes).md — Elevation mode | weak |  |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Determining a point on the terrain using intersection calculation (hit) | shared API | ILspTerrainSupport |
| article | articles/guide/tea/Tea_DeveloperGuide.html — Viewing a terrain cross-section (hit) | shared API | ILcdProfileView |
| article | articles/howto/gxyview/retrieveheight.html — Retrieving heights for an entire view | shared API | TLcdImageModelHeightProviderFactory, ILcdModelHeightProviderFactory, ILcdHeightProvider |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Retrieving terrain data from a Lightspeed view | shared API | ILspTerrainSupport |
| article | articles/guide/geodesy/geometric_calculations.html — Sampling line segments | weak |  |
| article | articles/faq/controllers/retrieve_values_at_screen_coordinates.html — How to retrieve the data values at the current mouse position | weak |  |
| article | articles/faq/lucy/tea/los/specify_shape.html — How to change the center point used in the line-of-sight calculations | shared API | TLcyLOSAddOn, ILcdPoint |
| | … 3 more | | |

### A27: 38 members (13 article, 25 sample); 2 search hits
Most shared API types: ILcdPoint, TLcdGeodeticReference, ILcdLayer, ILcdGeoReference, TLcdGeodeticDatum, TLcdLonLatPoint

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | Terrain analysis / GXY — Line-of-sight (hit) | both | TLcdViewBasedTerrainElevationProvider, TLcdIntervalContour, TLcdValuedContour, ILcdMatrixRasterValueMapper |
| sample | GXY — Vertical view | both | ALcdVVModel, ILcdVVCursorChangeEventListener, TLcdDefaultVVGridLineOrdinateProvider, TLcdVVCursorChangeEvent |
| sample | GXY — Geoid | both | TLcdMapLocation, ILcdStatusListener, ILcdGeodeticDatum, TLcdColorMap |
| sample | Terrain analysis / GXY — Hypsometry | both | ILcdHypsometricMultilevelRasterFactory, ILcdHypsometricRasterFactory, TLcdHypsometricCrease, TLcdHypsometricEarthPainter |
| sample | Terrain analysis / GXY — Visibility | both | TLcdViewBasedTerrainElevationProvider, TLcdVisibilityDescriptor, TLcdVisibilityInterpretation, TLcdRasterPainter |
| sample | Terrain analysis / Lightspeed — Contours | both | TLcdIntervalContour, TLcdValuedContour, ALcdMeasureProvider, ILcdMatrixView |
| sample | GXY raster rectification | both | ALcd3DEditablePoint, TLcdDEMModelDecoder, TLcdGeodetic2Grid, ILcd3DEditableBounds |
| sample | Terrain analysis / GXY — Extreme points | both | TLcdViewBasedTerrainElevationProvider, TLcdLonLatHeightPolygon, ILcdReferencedMatrixView, TLcdAltitudeMatrixViewFactory |
| sample | Terrain analysis / GXY — Positional Viewshed | both | TLcdDEMModelDescriptor, TLcdViewshedMultilevelRaster, ILcdViewshed, TLcdJetIndexColorModelFactory |
| sample | Terrain analysis / Lightspeed — Line-of-sight | both | ILcdLOSCoverageMatrix, TLcdCoverageAltitudeMode, TLcdAltitudeDescriptor, ILcdAltitudeProvider |
| sample | Lightspeed — Geoid | both | TLspRasterStyle, TLcdColorMap, TLcdInterval, ALspSingleLayerFactory |
| sample | Terrain analysis / Lightspeed — Extreme points | both | TLcdHeightProviderAdapter, ILcdReferencedMatrixView, TLcdAltitudeMatrixViewFactory, TLcdAltitudeDescriptor |
| sample | Terrain analysis / Lightspeed — Visibility | both | TLcdHeightProviderAdapter, TLcdVisibilityDescriptor, TLcdVisibilityInterpretation, ILcdVisibilityMatrixView |
| sample | Terrain analysis / Lightspeed — Hypsometric shading | both | ALspHypsometricShader, TLspHypsometricShadingStyle, TLspHypsometricShadingLayerBuilder, TLcdJetIndexColorModelFactory |
| sample | Terrain analysis / Lightspeed — Measuring distance over terrain | both | TLcdHeightProviderAdapter, TLcdDistanceFormat, TLspRulerController, ALcdGeoReference |
| sample | Terrain analysis / GXY — Directional Viewshed | both | TLcdDEMModelDescriptor, TLcdViewshedMultilevelRaster, ILcdViewshed, TLcdLonLatParser |
| sample | Terrain analysis / GXY — Measuring distance over terrain | both | TLcdGXYViewBasedTerrainElevationProvider, ILcdXYWorldReference, ALcdModel, TLcdModelDescriptor |
| sample | GXY — Military map grids | both | ALcdGXYPainter, ILcdCloneable, ILcdFunction, ILcdGXYPen |
| sample | GXY — Height | both | TLcdMapLocation, TLcdImageModelHeightProviderFactory, TLcdSharedBuffer, TLcdDMEDModelDecoder |
| sample | Lucy height-provider customization | both | ILcdGXYViewXYWorldTransformationProvider, TLcdGeodetic2Grid, TLcdAltitudeFormat, ILcdXYWorldReference |
| sample | GXY — Magnetic north | both | TLcdGXYCompassNavigationControl, TLcdIGRFModelDecoder, TLcdWMMModelDecoder, ILcdStatusListener |
| sample | GXY — Model-world and world-view transformations | both | ILcdGXYViewXYWorldTransformationProvider, ILcd3DEditableBounds, TLcdGXYContext, TLcdXYBounds |
| sample | GXY — Grid systems | both | TLcdLambertFrenchGridReference, ALcd3DEditablePoint, TLcdLonLatParser, TLcdLonLatFormatter |
| sample | Lucy terrain-analysis customization | both | TLcyLOSCoverageAddOn, TLcyLOSCoverageBackEnd, TLcyLOSCoverageGUIFactory, ILcdMatrixRasterValueMapper |
| article | articles/tutorial/verticalview/verticalview.html — A use case of the vertical view | both | ALcdVVModel, TLcdDefaultVVGridRenderer, TLcdDefaultVVRenderer, ILcdVVGridRenderer |
| | … 13 more | | |

### B105: 16 members (15 article, 1 sample); 4 search hits
Most shared API types: ILspTerrainSupport, TLcyLspStyleRepositoryAddOn, TLspContext, ILspStyler, ILcdEarthTileSet, ILspPaintingOrder

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/guide/rasterpainting/terrainvisualization.html — Visualizing terrain elevation (hit) | both | ILspTerrainSupport, ILcdEarthTileSet |
| article | articles/faq/lucy/lspmap/change_elevation_colors.html — How to change the elevation data color mapping on Lightspeed maps? | both | TLcyLspStyleRepositoryAddOn |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Retrieving terrain data from a Lightspeed view | both | ILspTerrainSupport |
| article | articles/guide/rasterpainting/terrainvisualization.html — Visualizing terrain elevation in a Lightspeed view (hit) | vector |  |
| article | articles/guide/lucy/lspmap/layer_styling.html — Application-wide elevation color mapping | both | TLcyLspStyleRepositoryAddOn, ILspStyler |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Querying terrain data (hit) | shared API | ILspTerrainSupport |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Querying tile-based terrain data | shared API | ILspTerrainSupport, ILcdEarthTileSet |
| sample | Lightspeed — Highlighted style | shared API | ALspViewTouchInfo, TLspIsTouchedQuery, ILspPaintingOrder, ALspWorldTouchInfo |
| article | articles/faq/lucy/lspmap/change_selection_colors.html — How to change the selection color on Lightspeed maps? | shared API | TLcyLspStyleRepositoryAddOn |
| article | articles/faq/lucy/data/use_elevation_styler.html — How to re-use the elevation colors of Lucy for your own elevation data? | shared API | TLcyLspStyleRepositoryAddOn |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Determining a point on the terrain using intersection calculation (hit) | shared API | ILspTerrainSupport |
| article | articles/faq/lucy/data/use_selection_styler.html — How to re-use the selection colors of Lucy for your own selectable data? | shared API | TLcyLspStyleRepositoryAddOn |
| article | articles/faq/elevation/altitude_exaggeration.html — How to apply vertical exaggeration | weak |  |
| article | articles/howto/view/imageprojection.html — Projecting images on a terrain in a Lightspeed view | weak |  |
| article | articles/howto/view/getpaintedobjectsinfo.html — Retrieve visualization information about objects | shared API | ALspViewTouchInfo, TLspIsTouchedQuery, ILspPaintingOrder, ALspWorldTouchInfo |
| article | articles/guide/vectorpainting/visualizeobjects3d.html — Draping 2D objects over the terrain | shared API | ILspTerrainSupport, TLspContext |

### B101: 14 members (10 article, 4 sample); 2 search hits
Most shared API types: TLcdGXYViewBasedTerrainElevationProvider, ILcdVVModel, ILcdVVXAxisRenderer, TLcdVVJPanel, TLcdGeodeticDatum, ALcdModel

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | GXY — Vertical view | both | ALcdVVModel, ILcdVVCursorChangeEventListener, TLcdDefaultVVGridLineOrdinateProvider, TLcdVVCursorChangeEvent |
| article | articles/tutorial/verticalview/verticalview.html — A use case of the vertical view | both | ALcdVVModel, TLcdDefaultVVGridRenderer, TLcdDefaultVVRenderer, ILcdVVGridRenderer |
| sample | Terrain analysis / Lightspeed — Measuring distance over terrain | both | TLcdGeodeticSegmentScanner, TLcdRhumblineSegmentScanner, ILcdSegmentScanner, TLcdDistanceFormat |
| article | articles/guide/tea/Tea_DeveloperGuide.html — Retrieving altitudes in a view (hit) | both | ILcdProfileView, TLcdTerrainProfileController, TLcdGXYViewBasedTerrainElevationProvider |
| sample | Lightspeed — Vertical view | both | TLcdVVTerrainModel, TLcdVVJPanel, TLcd3DEditablePointList, TLcdAWTEventFilterBuilder |
| sample | Terrain analysis / GXY — Measuring distance over terrain | both | TLcdFixedLevelBasedRasterElevationProvider, TLcdProfileViewJPanel, TLcdTerrainProfileController, TLcdTerrainRulerController |
| article | articles/tutorial/verticalview/verticalview.html — Rendering the profile | both | TLcdDefaultVVGridLineOrdinateProvider, TLcdDefaultVVGridRenderer, TLcdDefaultVVRenderer, ILcdVVGridLineOrdinateProvider |
| article | articles/tutorial/verticalview/verticalview.html — Modeling the profile | both | TLcdVVTerrainModel, ILcdVVModel |
| article | articles/tutorial/verticalview/verticalview.html — Adding the profile to the view | both | ILcdVVCursorChangeEventListener, TLcdVVCursorChangeEvent, ILcdVVGridLineOrdinateProvider, ILcdVVGridRenderer |
| article | articles/guide/tea/Tea_DeveloperGuide.html — Computing distance over terrain | both | TLcdFixedLevelBasedRasterElevationProvider, TLcdTerrainRulerController, TLcdAdvancedMapRulerController, TLcdGXYViewBasedTerrainElevationProvider |
| article | articles/guide/tea/Tea_DeveloperGuide.html — Viewing a terrain cross-section (hit) | both | ILcdProfileView, TLcdProfileViewJPanel |
| article | articles/tutorial/verticalview/verticalview.html — Creating a vertical view | vector |  |
| article | articles/guide/geodesy/geometric_calculations.html — Sampling line segments | both | TLcdGeodeticSegmentScanner, TLcdRhumblineSegmentScanner, ILcdSegmentScanner |
| article | articles/guide/tea/Tea_DeveloperGuide.html — Providing elevation data | shared API | TLcdGXYViewBasedTerrainElevationProvider, ALcdTerrainElevationProvider |

## display moving tracks that update in real time

13 of the 50 hits are article sections, training sections or samples.

### A116: 14 members (14 article); 4 search hits
Most shared API types: ILcdMultiDimensionalModel, ILcdModelReference, TLcdLonLatHeightPoint, ALcdTimeIndexedSimulatorModel, TLcdCoreDataTypes, TLcdDataModel

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Creating the model decoder (hit) | both | TLcdCSVDataSource, ALcdTimeIndexedSimulatorModel, TLcdCSVModelDecoder, ILcdMultiDimensionalModel |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Full code (hit) | both | TLcdCSVDataSource, TLcdDimensionAxis, ALcdTimeIndexedSimulatorModel, TLcdCSVModelDecoder |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Creating the tracks model (hit) | both | TLcdDimensionAxis, ALcdTimeIndexedSimulatorModel, ILcdDimension, TLcdDimensionFilter |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — The ILcdMultiDimensionalModel interface | both | ILcdMultiDimensionalModel |
| article | articles/guide/realtime/dynamic_data.html — ILcdSimulatorModel | shared API | ALcdTimeIndexedSimulatorModel, ILcdSimulatorModel, TLcdSimulator |
| article | articles/tutorial/model/customvector/decode_custom_format.html — Creating the model decoder | shared API | TLcdCoreDataTypes, TLcdDataModelDescriptor, TLcdInputStreamFactory, TLcd2DBoundsIndexedModel |
| article | articles/guide/realtime/dynamic_data.html — TLcdSimulator | shared API | ILcdSimulatorModel, TLcdSimulator |
| article | articles/guide/lucy/previewer/time_dependent_data.html — Displaying time dependent data (hit) | shared API | TLcyPreviewAddOn, TLcdSimulator, ILcdMultiDimensionalModel |
| article | articles/tutorial/model/customvector/decode_custom_format.html — Full code | shared API | TLcdHasGeometryAnnotation, TLcdCoreDataTypes, TLcdDataModelDescriptor, TLcdDataTypeBuilder |
| article | articles/faq/lucy/previeweraddon/add_realtime_data.html — How to add real-time data | shared API | TLcyPreviewAddOn, ILcdSimulatorModel, ILcdMultiDimensionalModel |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Goal | weak |  |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Structure of the custom format | weak |  |
| article | articles/guide/realtime/dynamic_data.html — Working with dynamic data | weak |  |
| article | articles/tutorial/model/customvector/decode_custom_format.html — The custom file format | weak |  |

### A48: 23 members (13 article, 10 sample); 3 search hits
Most shared API types: TLcdDataType, TLcdLonLatBounds, TLcdModelList, ILcdFilter, ILcdInputStreamFactory, TLcdInputStreamFactory

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | ASTERIX / Lightspeed — Static radar sample | both | TLcdSimulatorModelList, ALcdASTERIXDecoder, TLcdASTERIXTrackModelDescriptor, ILcdSimulatorModel |
| sample | ASDI — Decoding ASDI live streams (hit) | both | ALcdASDIDecoder, TLcdASDIFileReplayInputStream, TLcdASDIFlightPlanModelDescriptor, TLcdASDILiveDecoder |
| sample | ASDI — Decoding ASDI | both | ALcdASDIDecoder, ILcdASDIMessageFilter, TLcdASDIFacility, TLcdASDIFlightPlanHistoryModelDescriptor |
| sample | Realtime / Lightspeed — Radar Video | both | TLspRadarVideoStyle, TLspRadarVideoLayerBuilder, ILspEditableStyledLayer, ILcdDataModelDescriptor |
| sample | ASTERIX / Lightspeed — Lightspeed Track Display (hit) | both | TLcdASTERIXTrackModelDescriptor, TLcdASTERIXTrack, TLspLabelingAlgorithm, TLspLabelPainter |
| sample | ASTERIX — Decoding ASTERIX live streams (hit) | both | TLcdGXYLabelPlacer, TLcdASTERIXTrackModelDescriptor, TLcdGXYViewJPanel, TLcdMapJPanel |
| sample | ASTERIX — Decoding ASTERIX | both | ALcdASTERIXDecoder, ILcdModelProducerListener, TLcdModelProducerEvent, TLcdGXYLabelPlacer |
| sample | AIXM / GXY — Decoding AIXM | both | ILcdInputStreamFactory, TLcdModelList, ILcdLogger, TLcdAWTUtil |
| sample | ASDI — ASDI Data Model Viewer | both | TLcdASDIDataTypes, TLcdDataType |
| article | articles/guide/asdi/ASDI_DeveloperGuide.html — ASDI data decoding | both | ILcdASDIMessageFilter, TLcdASDIDataTypes, TLcdASDIFacility, TLcdASDIFileReplayInputStream |
| article | articles/userguide/lucy/Lucy_UserGuide.html — Radar Connectors | vector |  |
| sample | ASTERIX — ASTERIX Data Model Viewer | both | TLcdDataType |
| article | articles/guide/asdi/ASDI_DeveloperGuide.html — ASDI data modeling | both | TLcdASDIFlightPlan, TLcdASDIFlightPlanDataTypes, TLcdASDIFlightPlanHistory, TLcdASDIMessageDataTypes |
| article | articles/guide/realtime/radar.html — Creating a radar model | shared API | TLcdRadar, TLcdDataType, TLcdGeodeticDatum |
| article | articles/guide/realtime/radar.html — Creating a radar layer | shared API | TLspRadarVideoStyle, TLspRadarVideoLayerBuilder, ILspEditableStyledLayer |
| article | articles/guide/realtime/radar.html — Adding radar sweeps | shared API | TLcdRadar, TLcdLockUtil |
| article | articles/guide/realtime/radar.html — Connecting to a custom radar feed | shared API | TLcdRadar |
| article | articles/userguide/lucy/Lucy_UserGuide.html — Real-time Engine | weak |  |
| article | articles/guide/asdi/ASDI_DeveloperGuide.html — Introduction | weak |  |
| article | articles/howto/bufr/retrieve_data_model_properties.html — How to retrieve data model properties | shared API | ILcdDataModelDescriptor, TLcdDataType |
| article | articles/guide/realtime/radar.html — Visualizing radar video | weak |  |
| article | articles/guide/realtime/radar.html — Handling variable data resolutions | shared API | TLspRadarVideoLayerBuilder |
| article | articles/guide/s57/performance.html — Do not filter the M_COVR object class | weak |  |

### B107: 13 members (11 article, 1 sample, 1 training); 2 search hits
Most shared API types: ILcdMultiDimensionalModel, TLcdDimensionInterval, TLcdDimensionFilter, ILcdDimension, TLcdLockUtil, TLcdDimensionAxis

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Creating the tracks model (hit) | both | TLcdDimensionAxis, ALcdTimeIndexedSimulatorModel, ILcdDimension, TLcdDimensionFilter |
| sample | Lucy trajectory creation | both | ILcdDimension, TLcdDimensionFilter, ILcdMultiDimensionalModel, TLcdDimensionInterval |
| article | articles/tutorial/model/multidimdata/working_with_multidim_data.html — Modeling multi-dimensional data | both | TLcdDimensionFilter, ILcdMultiDimensionalModel, TLcdDimensionInterval, TLcdLockUtil |
| article | articles/guide/realtime/dynamic_data.html — ILcdSimulatorModel | both | ALcdTimeIndexedSimulatorModel, ILcdSimulatorModel, TLcdSimulator |
| article | articles/guide/nvg/time_filtering.html — Filtering NVG models on a time value | both | TLcdDimensionAxis, ILcdDimension, TLcdDimensionFilter, ILcdMultiDimensionalModel |
| article | articles/guide/lucy/previewer/time_dependent_data.html — Displaying time dependent data (hit) | shared API | TLcyPreviewAddOn, TLcdSimulator, ILcdMultiDimensionalModel |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — The ILcdMultiDimensionalModel interface | shared API | ILcdMultiDimensionalModel |
| article | articles/faq/lucy/previeweraddon/add_realtime_data.html — How to add real-time data | shared API | TLcyPreviewAddOn, ILcdSimulatorModel, ILcdMultiDimensionalModel |
| article | articles/howto/ows/layer_with_dimensions.html — Requesting WMS or WMTS data for a given dimension | shared API | ILcdDimension, TLcdDimensionFilter, ILcdMultiDimensionalModel, TLcdDimensionInterval |
| article | articles/howto/netcdf/filter_measurement_data.html — How to filter measurement data | shared API | TLcdDimensionAxis, ILcdDimension, TLcdDimensionFilter, ILcdMultiDimensionalModel |
| training | LuciadLightspeed Training (with notes).md — Shape layer builder | shared API | TLcdDimensionInterval |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Goal | weak |  |
| article | articles/guide/realtime/dynamic_data.html — Working with dynamic data | weak |  |

### B60: 31 members (28 article, 2 sample, 1 training); 2 search hits; split from p68
Most shared API types: TLcdDataModel, TLcdDataModelBuilder, TLcdDataType, TLcdCoreDataTypes, TLcdDataTypeBuilder, TLcdDataObject

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Creating the model decoder (hit) | both | TLcdCSVDataSource, TLcdCSVModelDecoder, ALcdTimeIndexedSimulatorModel, ILcdMultiDimensionalModel |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Full code (hit) | both | TLcdCSVDataSource, TLcdCSVModelDecoder, ALcdTimeIndexedSimulatorModel, ILcdMultiDimensionalModel |
| article | articles/tutorial/model/customvector/decode_custom_format.html — Creating the model decoder | both | TLcdCoreDataTypes, TLcdDataModelDescriptor, TLcdInputStreamFactory, TLcd2DBoundsIndexedModel |
| sample | Lucy editable tables | both | TLcdAltitudeFormat, TLcdDataObject, TLcdDataModelDescriptor, TLcd2DBoundsIndexedModel |
| article | articles/tutorial/gxycontrollers/create_and_edit.html — Initial setup | both | TLcdShapeDataTypes, TLcdHasGeometryAnnotation, TLcdDataObject, TLcdCoreDataTypes |
| article | articles/tutorial/controllers/create_and_edit.html — Initial setup | both | TLcdShapeDataTypes, TLcdHasGeometryAnnotation, TLcdDataObject, TLcdCoreDataTypes |
| sample | GML model transformation | both | TLcdGML32DataTypes, TLcdHasGeometryAnnotation, TLcdDataObject, TLcdDataModelDescriptor |
| article | articles/tutorial/model/customvector/decode_custom_format.html — Full code | both | TLcdShapeDataTypes, TLcdHasGeometryAnnotation, TLcdCoreDataTypes, TLcdDataModelDescriptor |
| article | articles/tutorial/model/customvector/decode_custom_format.html — Modeling the domain objects | both | TLcdShapeDataTypes, TLcdHasGeometryAnnotation, TLcdCoreDataTypes, TLcdDataTypeBuilder |
| article | articles/tutorial/xml/integratexml.html — Custom XML decoding | both | TLcdXMLSchemaBasedMapping, TLcdXMLSchemaMappingAnnotation, ILcdXMLSchemaBasedDecoderLibrary, TLcdXMLSchemaElementIdentifier |
| article | articles/tutorial/xml/integratexml.html — Creating a data model based on an XML schema | shared API | TLcdXMLSchemaMappingAnnotation, TLcdXMLSchemaBasedDecoder, TLcdXMLDataModelBuilder, TLcdDataObject |
| article | articles/tutorial/xml/integratexml.html — Introduction to XML | shared API | TLcdXMLSchemaElementIdentifier, TLcdXMLSchemaTypeIdentifier |
| article | articles/howto/meshup/custom_metadata.html — Customizing what metadata ends up in your dataset | shared API | ILcd3DTilesProcessorMetadataMapper, TLcdPrimaryKeyAnnotation, TLcd3DTilesProcessorBuilder, TLcdDataObject |
| article | articles/howto/meshup/custom_metadata.html — Special data types | shared API | ILcd3DTilesProcessorMetadataMapper, TLcdPrimaryKeyAnnotation, TLcd3DTilesProcessorBuilder, TLcdDataObject |
| article | articles/tutorial/model/customvector/decode_custom_format.html — Prerequisites | shared API | TLcdDataModel, TLcdDataType |
| article | articles/tutorial/model/isometadata/iso_metadata_extensions.html — Define the data model | shared API | TLcdISO19115DataTypes, TLcdISO19139MetadataEncoder, TLcdXMLDataModelBuilder, TLcdISO19139MetadataDecoder |
| article | articles/faq/milsym/extended_data_type.html — How to add custom properties to the military symbology data objects? | shared API | TLcdDataObject, TLcdCoreDataTypes, TLcdDataTypeBuilder, TLcdDataModelBuilder |
| article | articles/tutorial/model/isometadata/iso_metadata.html — ISO 19139: an XML implementation | shared API | TLcdISO19115DataTypes, TLcdXMLEntityResolver, TLcdISO19139MetadataEncoder, TLcdXMLDataModelBuilder |
| article | articles/howto/textnotams/visualize_textnotams.html — Code | shared API | TLcdAltitudeFormat, TLcdDataObject, TLcdCoreDataTypes, TLcdDataModelDescriptor |
| article | articles/guide/aixm5/domain_modeling.html — LuciadLightspeed API | shared API | TLcdAIXM51DataTypes, TLcdAIXM51AbstractAIXMFeature, TLcdDataModel, TLcdDataType |
| article | articles/howto/wfs/decode_getfeaturetype_response.html — How to manually send a DescribeFeatureType request and process its result | shared API | TLcdGML32DataTypes, TLcdXMLEntityResolver, TLcdXMLDataModelBuilder, TLcdDataModel |
| training | LuciadLightspeed Training (with notes).md — Exercise 7.2 (Bonus) | shared API | TLcdDataObject, TLcdDataModelDescriptor, TLcdDataModelBuilder, TLcdDataModel |
| article | articles/tutorial/xml/integratexml.html — Integrating XML data into your application | weak |  |
| article | articles/tutorial/xml/integratexml.html — Decoding XML documents | shared API | TLcdXMLSchemaBasedMapping, TLcdISO19115DataTypes, ILcdXMLSchemaBasedDecoderLibrary, TLcdXMLSchemaBasedDecoder |
| article | articles/guide/wms/WMS_Ecdis.html — Embedding S-52 display settings in a WMS GetMap request using SLD | shared API | TLcdXMLEntityResolver, TLcdXMLDataModelBuilder, TLcdDataObject, TLcdDataModelBuilder |
| | … 6 more | | |

## load and show data from a WMS server

19 of the 50 hits are article sections, training sections or samples.

### A51: 36 members (35 article, 1 sample); 7 search hits
Most shared API types: TLcdOWSInputStream, TLcdWFSClient, TLcdWMTSLayer, TLcdWMTSClient, TLcdOGCWMSProxyModelDecoder, ALcdWMSNamedLayer

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/guide/wmsserver/configure_wms_server.html — Configuring a WMS (hit) | both | ILcdGXYViewEncoder, ILcdWMSCapabilitiesDecoder |
| article | articles/guide/wmsserver/wms_sample.html — Configuring the server’s capabilities | both | ILcdGXYViewEncoder, ILcdWMSCapabilitiesDecoder |
| article | articles/guide/ows/low_level_wms_requests.html — Requesting WMS data (hit) | both | ALcdOGCWMSCapabilities, TLcdWMSClient, TLcdOWSInputStream, TLcdOWSOperation |
| article | articles/guide/ows/wms_proxy_model.html — Exploring and configuring a WMS proxy model | both | ALcdOGCWMSDimension, ALcdWMSNamedLayer |
| article | articles/guide/wfsserver/configure_wfs_server.html — Configuring a WFS | both | ILcdWFSCapabilitiesProvider, ILcdOGCModelDecoderFactory, ILcdBounds |
| article | articles/howto/wms/custom_transport.html — Configuring the custom transport on the model decoder (hit) | both | TLcdOGCWMSProxyModelDecoder |
| article | articles/tutorial/wms/find_available_data.html — Discover the available WMS layers (hit) | both | ALcdOGCWMSCapabilities, ALcdWMSNamedLayer, TLcdWMSClient |
| article | articles/tutorial/wfs/find_available_data.html — Discover the available WFS feature types | both | TLcdWFSCapabilities, TLcdWFSClient |
| article | articles/guide/ows/wfs_proxy_model.html — The WFS proxy model | both | TLcdWFSModelDecoderDecorator |
| article | articles/howto/wfs/custom_transport.html — Configuring the custom transport on the model decoder | shared API | TLcdWFSModelDecoderDecorator |
| article | articles/guide/ows/wcs_proxy_model.html — Creating a WCS proxy model | shared API | TLcdWCSClient, ILcdBounds |
| article | articles/guide/ows/wms_proxy_model.html — The WMS proxy model (hit) | shared API | TLcdOGCWMSProxyModelDecoder |
| article | articles/tutorial/wmts/find_available_data.html — Discover the available WMTS layers (hit) | shared API | TLcdWMTSLayer, TLcdWMTSClient |
| article | articles/howto/wmts/custom_transport.html — Configuring the custom transport on the model decoder | shared API | TLcdWMTSModelDecoder |
| article | articles/guide/ows/low_level_wmts_requests.html — Requesting WMTS data | shared API | TLcdWMTSLayer, TLcdWMTSClient |
| article | articles/howto/ows/layer_with_dimensions.html — How to load multi-dimensional WMS and WMTS layers (hit) | weak |  |
| article | articles/guide/ows/wcs_proxy_model.html — The WCS proxy model | shared API | TLcdWCSCoverageModelDecoder |
| article | articles/tutorial/wcs/find_available_data.html — Discover the available WCS coverages | shared API | TLcdWCSClient |
| article | articles/guide/ows/low_level_wfs_requests.html — Requesting WFS data | shared API | TLcdWFSDescribeFeatureTypeRequest, TLcdWFSCapabilities, TLcdWFSClient, TLcdOWSInputStream |
| article | articles/guide/ows/wfs_proxy_model.html — Creating a WFS proxy model | shared API | TLcdWFSProxyModel |
| article | articles/guide/ogcserver/wms_performance_tips.html — Restrict the map width and height in WMS requests | weak |  |
| article | articles/howto/wcs/custom_transport.html — Configuring the custom transport on the model decoder | shared API | TLcdWCSCoverageModelDecoder |
| article | articles/howto/wfs/model_filter.html — How to filter WFS data | weak |  |
| article | articles/howto/ows/layer_with_dimensions.html — Discovering the available dimensions | shared API | ALcdOGCWMSDimension, TLcdWMTSLayer, ALcdWMSNamedLayer, TLcdWMTSModelDecoder |
| article | articles/guide/ows/low_level_wfs_requests.html — How to perform your own WFS requests | weak |  |
| | … 11 more | | |

### A83: 9 members (1 article, 8 sample); 5 search hits
Most shared API types: TLcdAWTUtil, ILcdBounds, TLcdLonLatBounds, ALcdWMSProxy, ILspAWTView, TLcdGXYViewJPanel

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | WMS / Lightspeed — WMS client (hit) | both | TLspWMSLayerFactory, TLcdWMSGetFeatureInfoContext, ALcdWMSProxy, TLcdModelChangedEvent |
| sample | WMS / GXY — WMS client (hit) | both | TLcdWMSGetFeatureInfoContext, TLcdWMSProxyGXYLayerFactory, ALcdWMSProxy, ILcdGXYChainableController |
| sample | WMS / GXY — WMS client with integrated ECDIS support (hit) | both | TLcdWMSProxyGXYLayerFactory, ALcdWMSProxy, ILcdGXYChainableController, TLcdGXYAsynchronousLayerWrapper |
| sample | WMS / Lightspeed — WMS client with integrated ECDIS support - Lightspeed view (hit) | both | TLspWMSLayerFactory, ALcdWMSProxy, TLspViewNavigationUtil, Lock |
| sample | GXY — WFS client | both | TLcdWFSFeatureType, ILcdExceptionHandler, TLcdWFSProxyModel, TLcdAWTUtil |
| sample | Lightspeed — WFS client | both | TLcdWFSFeatureType, ILcdExceptionHandler, TLcdWFSProxyModel, TLspViewNavigationUtil |
| sample | WCS client | both | TLcdGXYViewJPanel, TLcdGXYLabelPainter, ILcdGXYPainterStyle, ALcdGXYPen |
| sample | WMS configuration editor (hit) | both | TLcdAWTUtil |
| article | articles/guide/ogcserver/performance_tips.html — Run the server in a headless environment | vector |  |

### B95: 25 members (24 article, 1 sample); 6 search hits; split from p108
Most shared API types: TLcdOGCWMSProxyModelDecoder, TLcdWMTSClient, TLcdWMSDataSource, TLcdWMTSLayer, ALcdWMSNamedLayer, TLcdWMTSModelDecoder

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/howto/wms/custom_transport.html — Configuring the custom transport on the model decoder (hit) | both | TLcdOGCWMSProxyModelDecoder |
| sample | WMS / Lightspeed — WMS client (hit) | both | TLspWMSGetFeatureInfoContextQuery, TLcdWMSGetFeatureInfoContext, ALcdWMSProxy |
| article | articles/tutorial/wms/lls_wms_visualization.html — Visualize WMS data on a Lightspeed map | both | TLspWMSLayerBuilder, TLcdOGCWMSProxyModelDecoder, TLcdWMSDataSource |
| article | articles/guide/ows/wms_proxy_model.html — Exploring and configuring a WMS proxy model | both | TLspWMSGetFeatureInfoContextQuery, ALcdOGCWMSDimension, TLcdWMSGetFeatureInfoContext, ALcdWMSNamedLayer |
| article | articles/howto/wmts/custom_transport.html — Configuring the custom transport on the model decoder | both | TLcdWMTSModelDecoder |
| article | articles/guide/ows/wms_proxy_model.html — The WMS proxy model (hit) | both | TLcdOGCWMSProxyModelDecoder, TLcdWMSDataSource |
| article | articles/howto/wfs/custom_transport.html — Configuring the custom transport on the model decoder | both | TLcdWFSModelDecoderDecorator |
| article | articles/tutorial/wmts/find_available_data.html — Discover the available WMTS layers (hit) | both | TLcdWMTSLayer, TLcdWMTSClient |
| article | articles/guide/wms/tiled_wms.html — Lightspeed view: switching between tiled and single image requests | both | TLspWMSLayerBuilder, TLcdOGCWMSProxyModelDecoder, TLcdWMSDataSource |
| article | articles/guide/ows/low_level_wmts_requests.html — Requesting WMTS data | both | TLcdWMTSLayer, TLcdWMTSClient |
| article | articles/tutorial/wms/find_available_data.html — Discover the available WMS layers (hit) | both | ALcdWMSNamedLayer |
| article | articles/howto/ows/layer_with_dimensions.html — How to load multi-dimensional WMS and WMTS layers (hit) | vector |  |
| article | articles/howto/wms/decode_string.html — How to specify the data directly in the server URL | shared API | TLcdOGCWMSProxyModelDecoder, TLcdWMSDataSource |
| article | articles/guide/ows/wfs_proxy_model.html — The WFS proxy model | shared API | TLcdWFSModelDecoderDecorator |
| article | articles/howto/wcs/custom_transport.html — Configuring the custom transport on the model decoder | shared API | TLcdWCSCoverageModelDecoder |
| article | articles/guide/ows/wcs_proxy_model.html — The WCS proxy model | shared API | TLcdWCSCoverageModelDecoder |
| article | articles/guide/ows/low_level_wmts_requests.html — How to perform your own WMTS requests | weak |  |
| article | articles/guide/ows/low_level_wms_requests.html — How to perform your own WMS requests | weak |  |
| article | articles/guide/ows/low_level_wfs_requests.html — How to perform your own WFS requests | weak |  |
| article | articles/howto/wmts/perform_getFeatureInfo_request.html — How to perform a GetFeatureInfo request | shared API | TLcdWMTSClient, TLcdWMTSModelDecoder |
| article | articles/guide/ows/low_level_wcs_requests.html — How to perform your own WCS requests | weak |  |
| article | articles/howto/ows/layer_with_dimensions.html — Discovering the available dimensions | shared API | ALcdOGCWMSDimension, TLcdWMTSLayer, ALcdWMSNamedLayer, TLcdWMTSModelDecoder |
| article | articles/guide/ows/low_level_wmts_requests.html — Setting up a WMTS client | shared API | TLcdWMTSClient |
| article | articles/guide/wms/tiled_wms.html — What is it ? | weak |  |
| article | articles/howto/wmts/custom_transport.html — Configuring the custom transport on the TLcdWMTSClient | shared API | TLcdWMTSClient |

### B71: 30 members (29 article, 1 sample); 3 search hits; split from p83
Most shared API types: ILcyLucyEnv, TLcyDataFormatManager, ILcyGenericMapComponent, ILcdDataSource, ALcyDataSourceHandler, TLcyCompositeModelDecoder

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/howto/lucy/wmsclientaddon/adding_wms_data_to_map.html — How to add WMS data to a map using the API (hit) | both | TLcdWMSDataSource, ILcdDataSource, TLcyDataFormatManager, ILcyGenericMapComponent |
| article | articles/howto/lucy/wmtsclientaddon/adding_wmts_data_to_map.html — How to add WMTS data to a map using the API | both | TLcdWMTSDataSource, ILcdDataSource, TLcyDataFormatManager, ILcyGenericMapComponent |
| article | articles/howto/lucy/data/open_datasource_api.html — How to open an ILcdDataSource using the API (hit) | both | TLcdWMSDataSource, ILcdDataSource, TLcyDataFormatManager, ILcyGenericMapComponent |
| article | articles/howto/lucy/wfsclientaddon/adding_wfs_data_to_map.html — How to add WFS data to a map using the API | both | TLcdWFSDataSource, ILcdDataSource, TLcyDataFormatManager, ILcyGenericMapComponent |
| article | articles/howto/lucy/wcsclientaddon/adding_wcs_data_to_map.html — How to add WCS data to a map using the API | both | TLcdWCSDataSource, ILcdDataSource, TLcyDataFormatManager, ILcyGenericMapComponent |
| article | articles/tutorial/lucy/data/data_loading.html — Introduction to the data loading mechanism of Lucy | both | ALcyMapComponentChooser, ALcyHandlerChooser, ALcyDataSourceHandler, TLcyDataFormatManager |
| article | articles/howto/lucy/wmsclientaddon/create_wms_model.html — How to create a WMS model through the API | both | TLcyCompositeModelDecoder, TLcdWMSDataSource, ILcdDataSource, ILcyLucyEnv |
| article | articles/howto/lucy/wfsclientaddon/create_wfs_model.html — How to create a WFS model through the API | both | TLcdWFSDataSource, TLcyCompositeModelDecoder, ILcdDataSource, ILcyLucyEnv |
| article | articles/howto/lucy/wmtsclientaddon/create_wmts_model.html — How to create a WMTS model through the API | both | TLcdWMTSDataSource, TLcyCompositeModelDecoder, ILcdDataSource, ILcyLucyEnv |
| article | articles/howto/lucy/wmsclientaddon/open_wms_connection_ui.html — How to open the WMS connection dialog (hit) | both | TLcyDataFormatManager, ILcyGenericMapComponent, ILcyLucyEnv |
| article | articles/guide/lucy/customdata/support_custom_data.html — Working with the Lucy add-ons for model decoding | both | ALcyFileTypeDescriptor, TLcyDefaultDecodersAddOn, ALcyDataSourceHandler, ILcyLucyEnv |
| article | articles/howto/lucy/data/open_data_api.html — How to open data using the API | both | ALcyHandlerChooser, TLcyDataFormatManager, ILcyGenericMapComponent, ILcyLucyEnv |
| article | articles/howto/lucy/wcsclientaddon/create_wcs_model.html — How to create a WCS model through the API | both | TLcdWCSDataSource, TLcyCompositeModelDecoder, ILcdDataSource, ILcyLucyEnv |
| article | articles/howto/wcs/decode_string.html — How to specify the data directly in the server URL | both | TLcdWCSDataSource |
| article | articles/howto/wfs/decode_string.html — How to specify the data directly in the server URL | both | TLcdWFSDataSource |
| article | articles/guide/lucy/customdata/support_custom_data.html — Opening a file in Lucy | both | ALcyMapComponentChooser, ALcyHandlerChooser, ALcyDataSourceHandler, TLcyDataFormatManager |
| article | articles/howto/lucy/wmtsclientaddon/open_wmts_connection_ui.html — How to open the WMTS connection dialog | both | TLcyDataFormatManager, ILcyGenericMapComponent, ILcyLucyEnv |
| article | articles/howto/wms/decode_string.html — How to specify the data directly in the server URL | both | TLcdWMSDataSource |
| article | articles/howto/lucy/wfsclientaddon/open_wfs_connection_ui.html — How to open the WFS connection dialog | both | TLcyDataFormatManager, ILcyGenericMapComponent, ILcyLucyEnv |
| article | articles/howto/wmts/decode_string.html — How to specify the data directly in the server URL | both | TLcdWMTSDataSource |
| article | articles/howto/lucy/data/decode_model.html — How to decode a model through the API | both | TLcyCompositeModelDecoder, ILcyLucyEnv |
| article | articles/howto/lucy/wcsclientaddon/open_wcs_connection_ui.html — How to open the WCS connection dialog | both | TLcyDataFormatManager, ILcyGenericMapComponent, ILcyLucyEnv |
| sample | Lucy data repository | shared API | ALcyFileTypeDescriptor, TLcyCompositeModelDecoder, TLcyDataFormatManager, ILcyLucyEnv |
| article | articles/howto/lucy/data/add_data_to_model.html — How to add data to an existing model | shared API | ALcyDataSourceHandler |
| article | articles/howto/lucy/wmtsclientaddon/wmts_data_startup.html — How to add WMTS data to the start-up Lightspeed map | shared API | TLcdWMTSDataSource |
| | … 5 more | | |
