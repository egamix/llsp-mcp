# 3.12 grouping test: groups to review

Each topic shows the groups that hold the most of its first 20 search hits. A = vector grouping only (RAPTOR-style). B = vectors plus shared API types (GraphRAG-style).
Reason: `vector` = closer to the other members than 95% of random pairs; `shared API` = uses an API type another member uses (types used by over 5% of all units are ignored); `weak` = neither.

## labelling data on the map

8 of the 20 hits are article sections, training sections or samples.

### A17: 17 members (2 article, 15 sample); 3 search hits
Most shared API types: ILcdBounds, ILcdGXYContext, TLcdLonLatBounds, ILcdGXYLayerFactory, TLcdLayer, TLcdGXYPainterColorStyle

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | GXY — Street Labeling | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYContext, ILcdGXYLayerFactory |
| sample | GXY — Creating AIS objects using a geodetic reference | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYContext, ILcdGXYLayerFactory |
| sample | GXY — Offset icons | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYLayerFactory, TLcdLayer |
| sample | GXY — Labeling (gxy.labels.placement) | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYContext, ILcdGXYLayerFactory |
| sample | GXY — Contours | both | ILcdBounds, ILcdGXYContext, ILcdGXYLayerFactory, TLcdLayer |
| sample | Realtime / GXY — Displaying dynamic data | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYContext, ILcdGXYLayerFactory |
| sample | GXY — Painter styles | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYContext, ALcdGXYPen |
| sample | GXY — Icons | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYLayerFactory, ILcdIcon |
| sample | GXY — Interactive labels (hit) | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYContext, TLcdLayer |
| sample | Realtime / GXY — Dynamically offset icons (realtime.gxy.offsetIcon) (hit) | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYContext, TLcdLabelIdentifier |
| sample | GXY — Element densities | both | ILcdGXYContext, ILcdGXYLayerFactory, TLcdLayer, ALcdGXYPen |
| sample | GXY — Labeling (gxy.labels.createalgorithm) (hit) | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYContext, ILcdGXYLayerFactory |
| sample | GXY — Painter implementations | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYContext, ILcdGXYLayerFactory |
| sample | GXY — Highlighting | both | TLcdGXYPainterColorStyle, ILcdIcon, ILcdGXYPainter, ILcdGXYPainterProvider |
| sample | GXY — Painter, shape composition | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYContext, TLcdLayer |
| article | articles/tutorial/performance/gxy_performance.html — Performance guidelines for GXY views | shared API | TLcdGXYViewJPanel |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — Advanced GXY labeling topics | weak |  |

### A38: 19 members (19 article); 2 search hits
Most shared API types: TLspLayer, TLspPaintState, ILcdGXYAsynchronousLayerWrapper, ALspStyle, TLcdSymbol, TLspContext

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/tutorial/vectorpainting/labeling/basic_labeling.html — The full code | both | TLspLayer, TLspPaintState, ALspStyle, TLcdSymbol |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — The full code | both | ILcdGXYAsynchronousLayerWrapper, TLcdSymbol, ILcdIcon, ILcdGXYPainterStyle |
| article | articles/tutorial/vectorpainting/basicbodystyler.html — The full code | both | TLspLayer, TLspPaintState, TLcdSymbol, TLspContext |
| article | articles/tutorial/vectorpainting/basicpainterprovider.html — The full code | both | ILcdGXYAsynchronousLayerWrapper, TLcdSymbol, ILcdIcon, ILcdGXYPainterStyle |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — Cities layer: distinct labels for distinct cities at custom locations | both | ILcdGXYAsynchronousLayerWrapper, TLcdGXYDataObjectLabelPainter, ILcdGXYLabelPainter, ILcdGXYLabelPainterProvider |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — Background layer: use a fixed property as label | both | ILcdGXYAsynchronousLayerWrapper, TLcdGXYDataObjectLabelPainter, ILcdGXYLabelingAlgorithm, TLcdGXYInPathLabelingAlgorithm |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling.html — Rivers layer: labels along a line | both | TLspLayer, TLspPaintState, ALspStyle, TLspDataObjectLabelTextProviderStyle |
| article | articles/tutorial/vectorpainting/basicbodystyler.html — Background layer: the same styling for all objects | both | TLspLayer, TLspPaintState, ALspStyle, TLspLineStyle |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling.html — Cities layer: distinct labels for distinct cities at a custom location | both | TLspLayer, TLspPaintState, ALspStyle, TLspContext |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling.html — Background layer: use a fixed property as label (hit) | both | TLspLayer, TLspPaintState, ALspStyle, TLspContext |
| article | articles/tutorial/vectorpainting/basicbodystyler.html — Cities layer: distinct icons for distinct cities | both | TLspLayer, TLspPaintState, ALspStyle, TLcdSymbol |
| article | articles/tutorial/vectorpainting/basicpainterprovider.html — Background layer: same styling for all objects | both | ILcdGXYAsynchronousLayerWrapper, ILcdGXYPainterStyle, TLcdGXYShapePainter, TLcdGXYPainterColorStyle |
| article | articles/tutorial/vectorpainting/basicpainterprovider.html — Cities layer: different icons for different cities | both | ILcdGXYAsynchronousLayerWrapper, TLcdSymbol, ILcdIcon, TLcdBoxIcon |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — Rivers layer: labels along a line | both | ILcdGXYAsynchronousLayerWrapper, TLcdGXYDataObjectLabelPainter, ILcdGXYLabelingAlgorithm, TLcdGXYOnPathLabelingAlgorithm |
| article | articles/tutorial/vectorpainting/basicpainterprovider.html — Rivers layer: different styling for selected objects | both | ILcdGXYAsynchronousLayerWrapper, ILcdGXYPainterStyle, TLcdGXYShapePainter, TLcdStrokeLineStyle |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling.html — Goal (hit) | vector |  |
| article | articles/tutorial/vectorpainting/basicbodystyler.html — Rivers layer: different styling for selected objects | both | TLspLayer, TLspPaintState, ALspStyle, TLspLineStyle |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling_gxy.html — Goal | vector |  |
| article | articles/guide/vectorpainting/vectorstyles.html — Defining vector styles: TLspLineStyle, TLspFillStyle,TLspIconStyle, and more | weak |  |

### B67: 121 members (84 article, 6 sample, 31 training); 3 search hits
Most shared API types: TLspPaintState, TLspContext, ILspStyler, ALspStyle, ALspStyleCollector, ALspStyler

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | Lightspeed — Label placement (hit) | both | TLspPaintState, TLspContext, ALspStyle, ILspStyler |
| article | articles/guide/vectorpainting/labeling/lightspeedlabeling.html — Customizing the label content and look | both | TLspPaintState, TLspContext, ILspStyler, ALspStyler |
| article | articles/guide/mgcp/mgcp_custom_style.html — Custom MGCP styling in Lightspeed views | both | TLspContext, ALspStyle, ILspStyler, ALspStyleCollector |
| sample | Lightspeed — Animated style | both | TLspContext, ALspStyle, ALspStyleCollector, ALspStyler |
| training | LuciadLightspeed Training (with notes).md — Summary | both | TLspLabelStyler |
| sample | Realtime / Lightspeed — Offset icons sample | both | TLspPaintState, TLspContext, ALspStyle, ALspLabelStyler |
| sample | Lucy customizable Lightspeed styles | both | TLspContext, ALspStyle, ALspStyleCollector, TLspLineStyle |
| sample | Lightspeed — Thematic mapping | both | TLspContext, ALspStyle, ALspStyleCollector, ALspStyler |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling.html — The full code | both | TLspPaintState, TLspContext, ALspStyle, ILspStyler |
| article | articles/guide/vectorpainting/labeling/lightspeedlabeling.html — Positioning labels | both | TLspContext, ILspStyler, ALspStyleCollector, ALspStyler |
| sample | Lightspeed — Editable style | both | TLspContext, ALspStyle, ALspStyleCollector, ALspStyler |
| training | LuciadLightspeed Training (with notes).md — Step 2: Build a styled layer | both | TLspPaintState, ILspStyler, TLcdMapScale, TLcdDimensionInterval |
| training | LuciadLightspeed Training (with notes).md — Summary | both | ALspLabelStyler |
| article | articles/guide/plotpainting/acceleratedplotpainting.html — Styling and filtering your plot domain objects | both | TLspContext, ILspStyler, ALspStyleCollector, ALspStyler |
| article | articles/tutorial/vectorpainting/basicbodystyler.html — The full code | both | TLspPaintState, TLspContext, ILspStyler, ALspStyleCollector |
| article | articles/guide/vectorpainting/ilspstyler.html — Choosing ILspStyler implementations | both | ALspStyle, ILspStyler, ALspStyleCollector, ALspStyleTargetProvider |
| article | articles/guide/ais/lls_styling.html — Visualizing AIS data on a Lightspeed view | both | TLspPaintState, ILspStyler, ALspLabelStyler, TLspAISStyler |
| article | articles/guide/vectorpainting/ilspstyler.html — Deriving geometry from objects | both | TLspContext, ILspStyler, ALspStyleCollector, ALspStyleTargetProvider |
| article | articles/guide/vectorpainting/labeling/lightspeedlabeling.html — Activating labeling | both | TLspPaintState, TLspLayer, ALspLabelStyler, TLspTextStyle |
| training | LuciadLightspeed Training (with notes).md — Summary | both | ALspStyler |
| article | articles/tutorial/view/visualizedomainobjects.html — What if you want to change the look of your object? | vector |  |
| training | LuciadLightspeed Training (with notes).md — Step 1: Implement a custom label styler | both | TLspContext, ALspLabelStyler, ALspLabelStyleCollector |
| training | LuciadLightspeed Training (with notes).md — Custom label styler example | both | TLspContext, ALspStyle, ALspLabelStyler, ALspLabelStyleCollector |
| article | articles/guide/vectorpainting/labeling/lightspeedlabeling.html — Advanced label placement | shared API | TLspContext, ALspLabelStyler, ALspLabelStyleCollector, TLspLabelPlacer |
| training | LuciadLightspeed Training (with notes).md — Style custom geometries | shared API | ALspStyleCollector |
| | … 96 more | | |

### B38: 18 members (11 article, 7 sample); 3 search hits
Most shared API types: ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds, TLcdGXYLabelPainter, ILcdGXYEditableLabelsLayer

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | GXY — Labeling (gxy.labels.placement) | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYContext, ILcdGXYEditableLabelsLayer |
| sample | GXY — Offset icons | both | ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds |
| article | articles/guide/gxylabeling/gxylabeling.html — Working with label locations | both | ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, ILcdGXYEditableLabelsLayer, TLcdLabelLocation |
| sample | GXY — Street Labeling | both | ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds |
| article | articles/guide/gxylabeling/gxylabeling.html — A typical labeling scenario | both | ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, TLcdGXYDataObjectLabelPainter, TLcdGXYLocationListLabelingAlgorithm |
| article | articles/guide/gxylabeling/gxylabeling.html — Painting labels | both | ILcdGXYLabelPainter2, TLcdGXYLabelPainter, TLcdGXYDataObjectLabelPainter, ALcdGXYLabelStamp |
| sample | GXY — Labeling (gxy.labels.createalgorithm) (hit) | both | ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds |
| sample | Realtime / GXY — Dynamically offset icons (realtime.gxy.offsetIcon) (hit) | both | ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds, ILcdGXYContext |
| sample | Realtime / GXY — Displaying dynamic data | both | ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds, ILcdGXYContext |
| sample | GXY — Interactive labels (hit) | both | ILcdGXYLabelPainter2, ILcdBounds, TLcdLonLatBounds, ILcdGXYContext |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — The labeling process | both | ILcdGXYLabelPainter2, ILcdGXYEditableLabelsLayer, ILcdGXYLabelPainter, ALcdLabelLocations |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — Implementing your own placement algorithm | both | ILcdGXYLabelingAlgorithm, ALcdGXYDiscretePlacementsLabelingAlgorithm, ILcdLabelConflictChecker |
| article | articles/guide/gxylabeling/gxylabeling.html — Labeling vector data in a GXY view | vector |  |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — Implementing your own label painter | both | ILcdGXYLabelPainter2 |
| article | articles/guide/lucy/gxymap/label_placement.html — Customizing label placement | both | ILcdGXYLabelingAlgorithm |
| article | articles/guide/realtime/label_decluttering.html — Label decluttering in a GXY view | both | TLcdGXYContinuousLabelingAlgorithm, TLspContinuousLabelingAlgorithm |
| article | articles/guide/realtime/label_decluttering.html — Continuous label decluttering | shared API | TLcdGXYContinuousLabelingAlgorithm, TLspContinuousLabelingAlgorithm |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — Advanced GXY labeling topics | weak |  |

## let the user create and edit shapes

8 of the 20 hits are article sections, training sections or samples.

### A69: 26 members (6 article, 19 sample, 1 training); 4 search hits
Most shared API types: TLcdIconFactory, ILcdPoint, ILspAWTView, TLcdModelDescriptor, ILspController, ILcdIcon

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | Lightspeed — Custom controllers | both | TLcdIconFactory, ILcdPoint, ILspAWTView, ILspController |
| sample | Lightspeed — Balloon | both | TLcdIconFactory, ILcdPoint, TLcdModelDescriptor, TLcdGeodeticDatum |
| sample | GXY touch editing (hit) | both | TLcdIconFactory, ILcdIcon, ILcdAction, ILcdBounds |
| sample | Lightspeed custom touch controllers | both | TLcdIconFactory, ILspAWTView, ILspController, ALspController |
| sample | GXY — Editing shapes (hit) | both | TLcdIconFactory, TLcdModelDescriptor, TLcdGeodeticDatum, ILcdIcon |
| sample | GXY — Balloon | both | ILcdPoint, TLcdModelDescriptor, TLcdGeodeticDatum, ALcdModel |
| sample | JavaFX Lightspeed editing | both | TLcdIconFactory, ILspController, ILcdIcon, ILcdAction |
| sample | JavaFX Lightspeed balloons | both | ILcdPoint, ILcd2DEditablePoint, ILcdLayer, ALcdBalloonDescriptor |
| sample | Lightspeed — Interactive labels | both | TLcdIconFactory, ILspAWTView, ILspController, ILcdIcon |
| sample | Lightspeed — Editing - shapes (hit) | both | ILcdPoint, TLcdModelDescriptor, ILspAWTView, ILspController |
| sample | JavaFX Lightspeed touch editing | both | TLspFXView, TLspLayer |
| sample | GXY — Undo sample | both | TLcdIconFactory, ILcdPoint, TLcdModelDescriptor, TLcdGeodeticDatum |
| sample | GXY — Tooltips | both | TLcdIconFactory, ILcdLayer, TLcdDataProperty, TLcdDomainObjectContext |
| sample | Lightspeed touch editing (hit) | both | ILspAWTView, ILspController, ILspInteractivePaintableLayer |
| sample | GXY — Multi-mode painter/editor | both | TLcdIconFactory, ILcdPoint, TLcdModelDescriptor, TLcdGeodeticDatum |
| sample | Lightspeed — Adding a custom shape to a Lightspeed view | both | TLcdIconFactory, ILcdPoint, TLcdModelDescriptor, ILspAWTView |
| sample | GXY touch navigation | both | ILcdBounds, TLcdLonLatBounds |
| sample | Lightspeed touch navigation | vector |  |
| sample | GXY touch event simulation | both | ILcdIcon, ILcdBounds, TLcdLonLatBounds, TLcdImageIcon |
| article | articles/howto/view/balloons.html — Creating balloons | both | ALcdBalloonDescriptor, TLspBalloonManager, ILcdBalloonContentProvider, TLcdModelElementBalloonDescriptor |
| article | articles/guide/controllers/createtooltipcontroller.html — Creating a tooltip controller | both | ALspViewXYZWorldTransformation |
| article | articles/howto/gxyview/balloons.html — How to add balloons to a GXY view | shared API | TLspBalloonManager, TLcdGXYBalloonManager |
| article | articles/howto/view/balloons.html — How to add balloons to the view | weak |  |
| training | Lucy Training (with notes).md — Exercise 6.1 (Hints) | weak |  |
| article | articles/howto/view/balloons.html — Using labels instead of balloons | weak |  |
| | … 1 more | | |

### A104: 21 members (13 article, 6 sample, 2 training); 2 search hits
Most shared API types: TLspContext, TLspLineStyle, ALspStyleTargetProvider, ALspStyler, ALspStyle, ALspStyleCollector

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | Lightspeed — Highlighted style | both | TLspContext, TLspLineStyle, ALspStyler, ALspStyle |
| sample | Lightspeed — Stroked line styles | both | TLspContext, TLspLineStyle, ALspStyleTargetProvider, ALspStyler |
| sample | Lightspeed — Editing - handle styling (hit) | both | TLspContext, ALspStyleTargetProvider, ILcdPoint, ILcdPolyline |
| sample | Lightspeed — Animated style | both | TLspContext, TLspLineStyle, ALspStyler, ALspStyle |
| sample | Lightspeed — Custom paint representation (hit) | both | TLspContext, TLspLineStyle, ALspStyleTargetProvider, ALspSingleLayerFactory |
| sample | Lightspeed — Fill style | both | TLspLineStyle, ALspSingleLayerFactory, TLspFillStyle, TLcdVectorModel |
| article | articles/howto/vectorpainting/roundedlines.html — Full code | both | TLspContext, TLspLineStyle, ALspStyleTargetProvider, ALspStyler |
| article | articles/guide/plotpainting/acceleratedplotpainting.html — Styling and filtering your plot domain objects | both | TLspContext, ALspStyleTargetProvider, ALspStyler, ALspStyleCollector |
| article | articles/howto/vectorpainting/roundedlines.html — How to do it? | shared API | TLspContext, TLspLineStyle, ALspStyleTargetProvider, ALspStyler |
| article | articles/guide/vectorpainting/parameterized_versus_regular_styling.html — When not to use parameterized styling ? | shared API | ILcdExpression, TLspPlotStyle |
| training | LuciadLightspeed Training (with notes).md — Edit handle styler | shared API | ALspStyle, TLspEditController, TLspEditHandleStyler |
| article | articles/howto/view/getpaintedobjectsinfo.html — Retrieve visualization information about objects | shared API | TLspContext, ILspInteractivePaintableLayer, ILspPaintingOrder, ALspViewTouchInfo |
| article | articles/guide/vectorpainting/parameterized_versus_regular_styling.html — Introduction | shared API | TLspLineStyle, TLspFillStyle, TLspIconStyle, ILspStyler |
| article | articles/guide/styles/styles.html — Using styles | shared API | ALspStyle |
| article | articles/guide/vectorpainting/parameterized_versus_regular_styling.html — When to use parameterized styling? | shared API | ILcdPoint |
| article | articles/guide/vectorpainting/vectorstyles.html — Painting shapes in view coordinates | shared API | ALspStyleTargetProvider, ILspStyler, TLspAWTView |
| article | articles/howto/vectorpainting/adjust_selection_colors.html — How to change the default orange selection color ? | shared API | ALspStyler, ALspStyle, TLspIconStyle, ILspStyler |
| article | articles/howto/view/animations.html — Using animations | shared API | ALcdAnimation, ALcdAnimationManager, ALspViewXYZWorldTransformation |
| training | LuciadLightspeed Training (with notes).md — Builder design pattern | shared API | TLspAWTView, TLspViewBuilder |
| article | articles/howto/vectorpainting/roundedlines.html — Rounding polygons and polylines | shared API | ILcdPolyline, ILcdPolygon, TLcdRoundedPolygon, TLcdRoundedPolyline |
| article | articles/guide/vectorpainting/parameterized_versus_regular_styling.html — When to use regular styling ? | weak |  |

### B6: 74 members (39 article, 6 sample, 29 training); 2 search hits
Most shared API types: ILcdAction, ILspController, TLspCreateController, TLspEditController, TLspSetControllerAction, TLcdSWAction

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | Lightspeed — Custom controllers | both | ILcdAction, ILspController, ILspInteractivePaintableLayer, TLcdIconFactory |
| sample | JavaFX Lightspeed editing | both | ILcdAction, ILspController, TLspCreateController, TLspSetControllerAction |
| sample | Lightspeed — Editing - shapes (hit) | both | ILspController, TLspCreateController, TLspSetControllerAction, TLspEditController |
| training | LuciadLightspeed Training (with notes).md — Steps to take | both | TLspCreateController, ALspCreateControllerModel |
| training | LuciadLightspeed Training (with notes).md — Step 2 : Wrap controller in an action | both | ILspController, TLspSetControllerAction |
| training | LuciadLightspeed Training (with notes).md — Summary | both | ILcdAction, TLcdSWAction, TLspSetControllerAction |
| training | LuciadLightspeed Training (with notes).md — Controller model example | both | ALspCreateControllerModel, ILspInteractivePaintableLayer |
| article | articles/tutorial/controllers/create_and_edit.html — Full code | both | ILcdAction, ILspController, TLspCreateController, TLcdSWAction |
| article | articles/tutorial/firstapp/navigation.html — Using a controller to make the view interactive | both | ILspController, TLspViewBuilder |
| sample | Lightspeed — Lightspeed: Constructive Geometry | both | ILcdAction, ILspController, ALspController, ILspAWTView |
| training | LuciadLightspeed Training (with notes).md — Controller | both | ILspController, TLspEditController, TLspSelectController, TLspPanController |
| training | LuciadLightspeed Training (with notes).md — Exercise 12.2 | both | ALspCreateControllerModel |
| training | LuciadLightspeed Training (with notes).md — Selecting objects | both | TLspSelectController |
| article | articles/guide/controllers/objectcreationediting.html — The editing process in a Lightspeed view | both | ILspController, TLspCreateController, TLspEditController, ILspEditor |
| sample | Lightspeed touch editing (hit) | both | ILspController, ILspInteractivePaintableLayer, ILspAWTView |
| article | articles/guide/controllers/controllerchaining.html — Chaining controllers | both | ILspController, TLcdIconFactory, ALspController, TLcdAWTEventFilterBuilder |
| training | LuciadLightspeed Training (with notes).md — Step 3: Add an ILcdAction to the toolbar | both | ILcdAction, TLcdSWAction, TLspSetControllerAction |
| article | articles/guide/controllers/objectcreationediting.html — Customizing the editing behavior | both | ILspEditor, ILcdPoint, TLspEditHandleStyler, TLspEditContext |
| training | LuciadLightspeed Training (with notes).md — Goal | vector |  |
| article | articles/guide/controllers/objectcreationediting.html — The creation process in a Lightspeed view | shared API | TLspCreateController, TLspEditController, ILspEditor, ALspEditHandle |
| article | articles/tutorial/controllers/controllers.html — Chaining controllers | shared API | TLcdIconFactory, ALspController, TLcdAWTEventFilterBuilder, TLspPanController |
| training | LuciadLightspeed Training (with notes).md — Steps to take | weak |  |
| training | LuciadLightspeed Training (with notes).md — Exercise 10.1 (Hints) | shared API | TLcdSWAction, TLspSetControllerAction, TLspPanController, TLspZoomController |
| article | articles/guide/controllers/objectcreationediting.html — Working with editors and controllers | shared API | TLspEditController, ILspEditor, TLspShapeEditor, TLspCircleEditor |
| training | LuciadLightspeed Training (with notes).md — Step 3: Add controller to the toolbar | shared API | TLspCreateController, TLcdSWAction, TLspSetControllerAction |
| | … 49 more | | |

### B89: 15 members (12 article, 2 sample, 1 training); 1 search hits
Most shared API types: TLspComplexStrokedLineStyle, ALspComplexStroke, TLspWorldSizedLineStyle, TLcdModelDescriptor, TLcdVectorModel, TLcdGeodeticReference

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/tutorial/vectorpainting/complexstroking.html — Building a complex stroke | both | TLspComplexStrokedLineStyle, ALspComplexStroke, TLcdModelDescriptor, TLcdVectorModel |
| article | articles/guide/vectorpainting/complexstroking/complexstroking.html — Painting symbology along lines with TLspComplexStrokedLineStyle | both | TLspComplexStrokedLineStyle, ALspComplexStroke |
| article | articles/tutorial/vectorpainting/complexstroking.html — Full code | both | TLspComplexStrokedLineStyle, ALspComplexStroke, TLcdModelDescriptor, TLcdVectorModel |
| sample | Lightspeed — Stroked line styles | both | TLspComplexStrokedLineStyle, ALspComplexStroke, TLcdModelDescriptor, TLcdVectorModel |
| article | articles/tutorial/vectorpainting/complexstroking.html — Goal | both | TLspComplexStrokedLineStyle |
| training | LuciadLightspeed Training (with notes).md — Advanced line styles | both | TLspComplexStrokedLineStyle, TLspWorldSizedLineStyle |
| article | articles/guide/gxypaintingediting/complexstrokes.html — Drawing complex strokes in GXY views | vector |  |
| sample | Lightspeed — Editing - handle styling (hit) | both | TLspComplexStrokedLineStyle, ALspComplexStroke, TLcdModelDescriptor, TLcdVectorModel |
| article | articles/guide/vectorpainting/vectorstyles.html — Visualizing simple lines with TLspLineStyle | both | TLspWorldSizedLineStyle, TLspLineStyle |
| article | articles/guide/styles/visualguide.html — Complex strokes | shared API | TLspComplexStrokedLineStyle |
| article | articles/tutorial/vectorpainting/complexstroking.html — How do complex strokes work? | weak |  |
| article | articles/guide/styles/visualguide.html — Lines | shared API | TLspWorldSizedLineStyle, ALspStyle |
| article | articles/guide/gxypaintingediting/complexstrokes.html — Using complex strokes | weak |  |
| article | articles/guide/vectorpainting/vectorstyles.html — Painting streets with their actual size with TLspWorldSizedLineStyle | shared API | TLspWorldSizedLineStyle |
| article | articles/guide/gxypaintingediting/complexstrokes.html — Known issues and limitations | weak |  |

## show terrain elevation in a 3D view

4 of the 20 hits are article sections, training sections or samples.

### A130: 28 members (27 article, 1 training); 4 search hits
Most shared API types: ILspTerrainSupport, ILcdHeightProvider, ILcdModelHeightProviderFactory, TLcyLOSAddOn, ILcdPoint, TLcdGXYViewBasedTerrainElevationProvider

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/guide/rasterpainting/terrainvisualization.html — Visualizing terrain elevation (hit) | both | ILspTerrainSupport, ILcdEarthTileSet |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Querying terrain data | both | ILspTerrainSupport, ILcdHeightProvider |
| article | articles/guide/tea/Tea_DeveloperGuide.html — Retrieving altitudes in a view | both | TLcdGXYViewBasedTerrainElevationProvider, ILcdProfileView |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Querying tile-based terrain data | both | ILspTerrainSupport, ILcdEarthTileSet |
| article | articles/guide/tea/Tea_DeveloperGuide.html — Computing distance over terrain | both | TLcdGXYViewBasedTerrainElevationProvider, ALcdTerrainElevationProvider |
| article | articles/faq/lucy/tea/shapevisibility/switch_altitude_provider.html — How to switch between fast and accurate height providers | both | TLcyShapeVisibilityAddOn, ILcdAltitudeProvider |
| article | articles/guide/tea/Tea_DeveloperGuide.html — Providing elevation data | both | TLcdGXYViewBasedTerrainElevationProvider, ALcdTerrainElevationProvider |
| article | articles/guide/vectorpainting/visualizeobjects3d.html — Visualizing objects in 3D (hit) | vector |  |
| article | articles/faq/lucy/tea/los/switch_altitude_provider.html — How to switch between fast and accurate height providers | both | TLcyLOSAddOn, ILcdAltitudeProvider |
| article | articles/guide/tea/hypsometry.html — Hypsometric calculations in a Lightspeed view | vector |  |
| article | articles/guide/rasterpainting/terrainvisualization.html — Visualizing terrain elevation in a Lightspeed view (hit) | vector |  |
| article | articles/howto/gxyview/retrieveheight.html — Using an ILcdHeightProvider | both | ILcdHeightProvider, ILcdModelHeightProviderFactory, ALcdModelHeightProviderFactory, TLcdImageModelHeightProviderFactory |
| article | articles/faq/lucy/tea/shapevisibility/specify_altitude_mode.html — How to adjust the interpretation of the elevation values | both | ILcdPoint, TLcyShapeVisibilityAddOn |
| article | articles/faq/lucy/tea/los/specify_altitude_mode.html — How to adjust the interpretation of the elevation values | both | TLcyLOSAddOn, ILcdPoint |
| article | articles/howto/gxyview/retrieveheight.html — Retrieving height data for 2D points | shared API | ILcdHeightProvider, ILcdModelHeightProviderFactory |
| article | articles/faq/elevation/altitude_exaggeration.html — How to apply vertical exaggeration | weak |  |
| article | articles/guide/lucy/customdata/support_custom_data.html — Registering and using ILcdModelHeightProviderFactory for height data | shared API | ILcdHeightProvider, ILcdModelHeightProviderFactory, ALcdModelHeightProviderFactory |
| training | LuciadLightspeed Training (with notes).md — Elevation mode | weak |  |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Determining a point on the terrain using intersection calculation (hit) | shared API | ILspTerrainSupport |
| article | articles/guide/tea/Tea_DeveloperGuide.html — Viewing a terrain cross-section | shared API | ILcdProfileView |
| article | articles/howto/gxyview/retrieveheight.html — Retrieving heights for an entire view | shared API | ILcdHeightProvider, ILcdModelHeightProviderFactory, TLcdImageModelHeightProviderFactory |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Retrieving terrain data from a Lightspeed view | shared API | ILspTerrainSupport |
| article | articles/guide/geodesy/geometric_calculations.html — Sampling line segments | weak |  |
| article | articles/faq/controllers/retrieve_values_at_screen_coordinates.html — How to retrieve the data values at the current mouse position | weak |  |
| article | articles/faq/lucy/tea/los/specify_shape.html — How to change the center point used in the line-of-sight calculations | shared API | TLcyLOSAddOn, ILcdPoint |
| | … 3 more | | |

### B49: 16 members (15 article, 1 sample); 3 search hits
Most shared API types: ILspTerrainSupport, TLcyLspStyleRepositoryAddOn, TLspContext, ILspStyler, ILcdEarthTileSet, ILspPaintingOrder

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/guide/rasterpainting/terrainvisualization.html — Visualizing terrain elevation (hit) | both | ILspTerrainSupport, ILcdEarthTileSet |
| article | articles/faq/lucy/lspmap/change_elevation_colors.html — How to change the elevation data color mapping on Lightspeed maps? | both | TLcyLspStyleRepositoryAddOn |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Retrieving terrain data from a Lightspeed view | both | ILspTerrainSupport |
| article | articles/guide/rasterpainting/terrainvisualization.html — Visualizing terrain elevation in a Lightspeed view (hit) | vector |  |
| article | articles/guide/lucy/lspmap/layer_styling.html — Application-wide elevation color mapping | both | TLcyLspStyleRepositoryAddOn, ILspStyler |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Querying terrain data | shared API | ILspTerrainSupport |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Querying tile-based terrain data | shared API | ILspTerrainSupport, ILcdEarthTileSet |
| sample | Lightspeed — Highlighted style | shared API | ILspTerrainSupport, TLspContext, ILspPaintingOrder, ALspViewTouchInfo |
| article | articles/faq/lucy/lspmap/change_selection_colors.html — How to change the selection color on Lightspeed maps? | shared API | TLcyLspStyleRepositoryAddOn |
| article | articles/faq/lucy/data/use_elevation_styler.html — How to re-use the elevation colors of Lucy for your own elevation data? | shared API | TLcyLspStyleRepositoryAddOn |
| article | articles/guide/rasterpainting/retrieveterraindata.html — Determining a point on the terrain using intersection calculation (hit) | shared API | ILspTerrainSupport |
| article | articles/faq/lucy/data/use_selection_styler.html — How to re-use the selection colors of Lucy for your own selectable data? | shared API | TLcyLspStyleRepositoryAddOn |
| article | articles/faq/elevation/altitude_exaggeration.html — How to apply vertical exaggeration | weak |  |
| article | articles/howto/view/imageprojection.html — Projecting images on a terrain in a Lightspeed view | weak |  |
| article | articles/howto/view/getpaintedobjectsinfo.html — Retrieve visualization information about objects | shared API | TLspContext, ILspPaintingOrder, ALspViewTouchInfo, ALspWorldTouchInfo |
| article | articles/guide/vectorpainting/visualizeobjects3d.html — Draping 2D objects over the terrain | shared API | ILspTerrainSupport, TLspContext |

### B67: 121 members (84 article, 6 sample, 31 training); 1 search hits
Most shared API types: TLspPaintState, TLspContext, ILspStyler, ALspStyle, ALspStyleCollector, ALspStyler

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | Lightspeed — Label placement | both | TLspPaintState, TLspContext, ALspStyle, ILspStyler |
| article | articles/guide/vectorpainting/labeling/lightspeedlabeling.html — Customizing the label content and look | both | TLspPaintState, TLspContext, ILspStyler, ALspStyler |
| article | articles/guide/mgcp/mgcp_custom_style.html — Custom MGCP styling in Lightspeed views | both | TLspContext, ALspStyle, ILspStyler, ALspStyleCollector |
| sample | Lightspeed — Animated style | both | TLspContext, ALspStyle, ALspStyleCollector, ALspStyler |
| training | LuciadLightspeed Training (with notes).md — Summary | both | TLspLabelStyler |
| sample | Realtime / Lightspeed — Offset icons sample | both | TLspPaintState, TLspContext, ALspStyle, ALspLabelStyler |
| sample | Lucy customizable Lightspeed styles | both | TLspContext, ALspStyle, ALspStyleCollector, TLspLineStyle |
| sample | Lightspeed — Thematic mapping | both | TLspContext, ALspStyle, ALspStyleCollector, ALspStyler |
| article | articles/tutorial/vectorpainting/labeling/basic_labeling.html — The full code | both | TLspPaintState, TLspContext, ALspStyle, ILspStyler |
| article | articles/guide/vectorpainting/labeling/lightspeedlabeling.html — Positioning labels | both | TLspContext, ILspStyler, ALspStyleCollector, ALspStyler |
| sample | Lightspeed — Editable style | both | TLspContext, ALspStyle, ALspStyleCollector, ALspStyler |
| training | LuciadLightspeed Training (with notes).md — Step 2: Build a styled layer | both | TLspPaintState, ILspStyler, TLcdMapScale, TLcdDimensionInterval |
| training | LuciadLightspeed Training (with notes).md — Summary | both | ALspLabelStyler |
| article | articles/guide/plotpainting/acceleratedplotpainting.html — Styling and filtering your plot domain objects | both | TLspContext, ILspStyler, ALspStyleCollector, ALspStyler |
| article | articles/tutorial/vectorpainting/basicbodystyler.html — The full code | both | TLspPaintState, TLspContext, ILspStyler, ALspStyleCollector |
| article | articles/guide/vectorpainting/ilspstyler.html — Choosing ILspStyler implementations | both | ALspStyle, ILspStyler, ALspStyleCollector, ALspStyleTargetProvider |
| article | articles/guide/ais/lls_styling.html — Visualizing AIS data on a Lightspeed view | both | TLspPaintState, ILspStyler, ALspLabelStyler, TLspAISStyler |
| article | articles/guide/vectorpainting/ilspstyler.html — Deriving geometry from objects | both | TLspContext, ILspStyler, ALspStyleCollector, ALspStyleTargetProvider |
| article | articles/guide/vectorpainting/labeling/lightspeedlabeling.html — Activating labeling | both | TLspPaintState, TLspLayer, ALspLabelStyler, TLspTextStyle |
| training | LuciadLightspeed Training (with notes).md — Summary | both | ALspStyler |
| article | articles/tutorial/view/visualizedomainobjects.html — What if you want to change the look of your object? | vector |  |
| training | LuciadLightspeed Training (with notes).md — Step 1: Implement a custom label styler | both | TLspContext, ALspLabelStyler, ALspLabelStyleCollector |
| training | LuciadLightspeed Training (with notes).md — Custom label styler example | both | TLspContext, ALspStyle, ALspLabelStyler, ALspLabelStyleCollector |
| article | articles/guide/vectorpainting/labeling/lightspeedlabeling.html — Advanced label placement | shared API | TLspContext, ALspLabelStyler, ALspLabelStyleCollector, TLspLabelPlacer |
| training | LuciadLightspeed Training (with notes).md — Style custom geometries | shared API | ALspStyleCollector |
| | … 96 more | | |

## display moving tracks that update in real time

6 of the 20 hits are article sections, training sections or samples.

### A116: 14 members (14 article); 3 search hits
Most shared API types: ILcdMultiDimensionalModel, ILcdModelReference, TLcdLonLatHeightPoint, ALcdTimeIndexedSimulatorModel, TLcdCoreDataTypes, TLcdDataModel

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Creating the model decoder | both | ILcdMultiDimensionalModel, ILcdModelReference, TLcdLonLatHeightPoint, TLcdCoreDataTypes |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Full code (hit) | both | ILcdMultiDimensionalModel, ILcdModelReference, TLcdLonLatHeightPoint, TLcdCoreDataTypes |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Creating the tracks model (hit) | both | ILcdMultiDimensionalModel, ILcdModelReference, TLcdLonLatHeightPoint, TLcd2DBoundsIndexedModel |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — The ILcdMultiDimensionalModel interface | both | ILcdMultiDimensionalModel |
| article | articles/guide/realtime/dynamic_data.html — ILcdSimulatorModel | shared API | ALcdTimeIndexedSimulatorModel, ILcdSimulatorModel, TLcdSimulator |
| article | articles/tutorial/model/customvector/decode_custom_format.html — Creating the model decoder | shared API | ILcdModelReference, TLcdLonLatHeightPoint, TLcdCoreDataTypes, TLcdDataModel |
| article | articles/guide/realtime/dynamic_data.html — TLcdSimulator | shared API | ILcdSimulatorModel, TLcdSimulator |
| article | articles/guide/lucy/previewer/time_dependent_data.html — Displaying time dependent data (hit) | shared API | ILcdMultiDimensionalModel, TLcdSimulator, TLcyPreviewAddOn |
| article | articles/tutorial/model/customvector/decode_custom_format.html — Full code | shared API | ILcdModelReference, TLcdLonLatHeightPoint, TLcdCoreDataTypes, TLcdDataModel |
| article | articles/faq/lucy/previeweraddon/add_realtime_data.html — How to add real-time data | shared API | ILcdMultiDimensionalModel, ILcdSimulatorModel, TLcyPreviewAddOn |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Goal | weak |  |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Structure of the custom format | weak |  |
| article | articles/guide/realtime/dynamic_data.html — Working with dynamic data | weak |  |
| article | articles/tutorial/model/customvector/decode_custom_format.html — The custom file format | weak |  |

### A108: 27 members (3 article, 22 sample, 2 training); 1 search hits
Most shared API types: TLcdVectorModel, TLcdModelDescriptor, TLcdGeodeticReference, ALcdModel, ILcdPoint, ILspAWTView

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | Lightspeed — Painting In View Coordinates | both | TLcdVectorModel, TLcdModelDescriptor, TLcdGeodeticReference, ALcdModel |
| sample | Lightspeed — Vertical view | both | TLcdVectorModel, TLcdModelDescriptor, TLcdGeodeticReference, ALcdModel |
| sample | GXY — Displaying shapes | both | TLcdVectorModel, TLcdModelDescriptor, TLcdGeodeticReference, ALcdModel |
| sample | Realtime / Lightspeed — Track simulator (hit) | both | TLcdVectorModel, ILcdPoint, ILspAWTView, TLspContext |
| sample | Terrain analysis / Lightspeed — Contours | both | TLcdModelDescriptor, TLcdGeodeticReference, ALcdModel, ILcdPoint |
| sample | Lightspeed — Non geographically referenced data | both | TLcdVectorModel, TLcdModelDescriptor, ILcdPoint, ILspAWTView |
| sample | GXY — GXY: Constructive Geometry | both | ILcdBounds, TLcdAWTUtil, TLcdIconFactory, TLcdLonLatBounds |
| sample | Lightspeed — Lightspeed: Constructive Geometry | both | ILspAWTView, ILspController, ILcdAction, ILcdView |
| sample | GXY — Overview map | both | ILcdBounds, TLcdLonLatBounds, TLcdMapJPanel, ILcdTreeLayered |
| sample | Lightspeed — Displaying shapes | both | TLcdVectorModel, TLcdModelDescriptor, TLcdGeodeticReference, ALcdModel |
| sample | Lightspeed — Image projection | both | TLcdVectorModel, TLcdModelDescriptor, TLcdGeodeticReference, ALcdModel |
| sample | Lightspeed — Tracking camera | both | TLcdVectorModel, TLcdModelDescriptor, TLcdGeodeticReference, ALcdModel |
| sample | Lightspeed — Navigation controls | both | TLcdOverlayLayout, TLspNavigationControlsBuilder |
| sample | Lightspeed — 3D icons | both | TLcdVectorModel, TLcdModelDescriptor, TLcdGeodeticReference, ALcdModel |
| sample | Lightspeed — Lightweight view | both | ILspAWTView, TLcdOverlayLayout, TLspViewBuilder, ALspAWTView |
| sample | Interactive topology | both | TLcdVectorModel, TLcdModelDescriptor, TLcdGeodeticReference, ALcdModel |
| sample | Panorama Viewer | both | TLcdVectorModel, ALcdModel, ILspAWTView, TLcdAWTUtil |
| sample | GXY — On Map Navigation Controls | vector |  |
| sample | Lightspeed — Map Overview | both | TLcdVectorModel, TLcdModelDescriptor, TLcdGeodeticReference, ILcdPoint |
| sample | Ellipsoidal Geometry | both | ILcdLayer, ILcdShape, TLcdSelectionChangedEvent, TLcdImageIcon |
| sample | Lightspeed — Day/night Map | both | TLcdVectorModel, TLcdModelDescriptor, TLcdGeodeticReference, ALcdModel |
| sample | Lightspeed — Limit Navigation | both | TLcdVectorModel, TLcdModelDescriptor, TLcdGeodeticReference, ILcdPoint |
| training | Lucy Training (with notes).md — Exercise 10.1 | vector |  |
| article | articles/faq/uiwidgets/navigation_controls_gxy.html — How to add navigation controls to a GXY view | both | TLcdGXYNavigationControlsFactory |
| article | articles/faq/uiwidgets/create_overlay_panel.html — How to add an overlay panel to a GXY view | shared API | TLcdOverlayLayout, TLcdMapJPanel, TLcdGXYNavigationControlsFactory |
| | … 2 more | | |

### B47: 13 members (11 article, 1 sample, 1 training); 2 search hits
Most shared API types: ILcdMultiDimensionalModel, TLcdDimensionInterval, TLcdDimensionFilter, ILcdDimension, TLcdLockUtil, TLcdDimensionAxis

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Creating the tracks model (hit) | both | ILcdMultiDimensionalModel, TLcdDimensionInterval, TLcdDimensionFilter, ILcdDimension |
| sample | Lucy trajectory creation | both | ILcdMultiDimensionalModel, TLcdDimensionInterval, TLcdDimensionFilter, ILcdDimension |
| article | articles/tutorial/model/multidimdata/working_with_multidim_data.html — Modeling multi-dimensional data | both | ILcdMultiDimensionalModel, TLcdDimensionInterval, TLcdDimensionFilter, TLcdLockUtil |
| article | articles/guide/realtime/dynamic_data.html — ILcdSimulatorModel | both | ALcdTimeIndexedSimulatorModel, ILcdSimulatorModel, TLcdSimulator |
| article | articles/guide/nvg/time_filtering.html — Filtering NVG models on a time value | both | ILcdMultiDimensionalModel, TLcdDimensionInterval, TLcdDimensionFilter, ILcdDimension |
| article | articles/guide/lucy/previewer/time_dependent_data.html — Displaying time dependent data (hit) | shared API | ILcdMultiDimensionalModel, TLcyPreviewAddOn, TLcdSimulator |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — The ILcdMultiDimensionalModel interface | shared API | ILcdMultiDimensionalModel |
| article | articles/faq/lucy/previeweraddon/add_realtime_data.html — How to add real-time data | shared API | ILcdMultiDimensionalModel, TLcyPreviewAddOn, ILcdSimulatorModel |
| article | articles/howto/ows/layer_with_dimensions.html — Requesting WMS or WMTS data for a given dimension | shared API | ILcdMultiDimensionalModel, TLcdDimensionInterval, TLcdDimensionFilter, ILcdDimension |
| article | articles/howto/netcdf/filter_measurement_data.html — How to filter measurement data | shared API | ILcdMultiDimensionalModel, TLcdDimensionInterval, TLcdDimensionFilter, ILcdDimension |
| training | LuciadLightspeed Training (with notes).md — Shape layer builder | shared API | TLcdDimensionInterval |
| article | articles/tutorial/model/customrealtime/decode_custom_format.html — Goal | weak |  |
| article | articles/guide/realtime/dynamic_data.html — Working with dynamic data | weak |  |

### B38: 18 members (11 article, 7 sample); 2 search hits
Most shared API types: ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds, TLcdGXYLabelPainter, ILcdGXYEditableLabelsLayer

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | GXY — Labeling (gxy.labels.placement) | both | ILcdBounds, TLcdLonLatBounds, ILcdGXYContext, ILcdGXYEditableLabelsLayer |
| sample | GXY — Offset icons | both | ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds |
| article | articles/guide/gxylabeling/gxylabeling.html — Working with label locations | both | ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, ILcdGXYEditableLabelsLayer, TLcdLabelLocation |
| sample | GXY — Street Labeling | both | ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds |
| article | articles/guide/gxylabeling/gxylabeling.html — A typical labeling scenario | both | ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, TLcdGXYDataObjectLabelPainter, TLcdGXYLocationListLabelingAlgorithm |
| article | articles/guide/gxylabeling/gxylabeling.html — Painting labels | both | ILcdGXYLabelPainter2, TLcdGXYLabelPainter, TLcdGXYDataObjectLabelPainter, ALcdGXYLabelStamp |
| sample | GXY — Labeling (gxy.labels.createalgorithm) | both | ILcdGXYLabelPainter2, ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds |
| sample | Realtime / GXY — Dynamically offset icons (realtime.gxy.offsetIcon) | both | ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds, ILcdGXYContext |
| sample | Realtime / GXY — Displaying dynamic data (hit) | both | ILcdGXYLabelingAlgorithm, ILcdBounds, TLcdLonLatBounds, ILcdGXYContext |
| sample | GXY — Interactive labels | both | ILcdGXYLabelPainter2, ILcdBounds, TLcdLonLatBounds, ILcdGXYContext |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — The labeling process | both | ILcdGXYLabelPainter2, ILcdGXYEditableLabelsLayer, ILcdGXYLabelPainter, ALcdLabelLocations |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — Implementing your own placement algorithm | both | ILcdGXYLabelingAlgorithm, ALcdGXYDiscretePlacementsLabelingAlgorithm, ILcdLabelConflictChecker |
| article | articles/guide/gxylabeling/gxylabeling.html — Labeling vector data in a GXY view | vector |  |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — Implementing your own label painter | both | ILcdGXYLabelPainter2 |
| article | articles/guide/lucy/gxymap/label_placement.html — Customizing label placement | both | ILcdGXYLabelingAlgorithm |
| article | articles/guide/realtime/label_decluttering.html — Label decluttering in a GXY view | both | TLcdGXYContinuousLabelingAlgorithm, TLspContinuousLabelingAlgorithm |
| article | articles/guide/realtime/label_decluttering.html — Continuous label decluttering (hit) | shared API | TLcdGXYContinuousLabelingAlgorithm, TLspContinuousLabelingAlgorithm |
| article | articles/guide/gxylabeling/gxylabeling_advanced.html — Advanced GXY labeling topics | weak |  |

## load and show data from a WMS server

12 of the 20 hits are article sections, training sections or samples.

### A83: 9 members (1 article, 8 sample); 4 search hits
Most shared API types: TLcdAWTUtil, ILcdBounds, TLcdLonLatBounds, ALcdWMSProxy, ILspAWTView, TLcdGXYViewJPanel

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | WMS / Lightspeed — WMS client (hit) | both | TLcdAWTUtil, ALcdWMSProxy, ILspAWTView, ILcdIcon |
| sample | WMS / GXY — WMS client (hit) | both | TLcdAWTUtil, ILcdBounds, TLcdLonLatBounds, ALcdWMSProxy |
| sample | WMS / GXY — WMS client with integrated ECDIS support (hit) | both | ALcdWMSProxy, TLcdLockUtil, TLcdGXYViewJPanel, TLcdMapJPanel |
| sample | WMS / Lightspeed — WMS client with integrated ECDIS support - Lightspeed view (hit) | both | ALcdWMSProxy, TLcdLockUtil, ILspAWTView, TLcdDataModel |
| sample | GXY — WFS client | both | TLcdAWTUtil, ILcdBounds, TLcdLonLatBounds, TLcdWFSProxyModel |
| sample | Lightspeed — WFS client | both | TLcdAWTUtil, ILcdBounds, TLcdLonLatBounds, ILspAWTView |
| sample | WCS client | both | TLcdAWTUtil, ILcdBounds, TLcdLonLatBounds, TLcdGXYViewJPanel |
| sample | WMS configuration editor | both | TLcdAWTUtil |
| article | articles/guide/ogcserver/performance_tips.html — Run the server in a headless environment | vector |  |

### A23: 15 members (15 article); 3 search hits
Most shared API types: ALcdWMSNamedLayer, TLcdSLDStyledLayerDescriptor, ALcdWMSProxy, TLcdWMSDataSource

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/guide/wmsserver/support_sld.html — Providing support for Styled Layer Descriptors | vector |  |
| article | articles/howto/wms/custom_styling.html — Using custom styles defined on the client | both | TLcdSLDStyledLayerDescriptor, ALcdWMSProxy, TLcdWMSDataSource |
| article | articles/tutorial/ogc/ogc_sldse_introduction.html — Using SLD/SE with a WMS | vector |  |
| article | articles/guide/wmsserver/support_sld.html — Customizing SLD support in the WMS | vector |  |
| article | articles/guide/wmsserver/configure_wms_server.html — Overview (hit) | vector |  |
| article | articles/guide/ogc/ogcsld.html — Styling data with OGC SLD | vector |  |
| article | articles/guide/wms/WMS_Ecdis.html — Embedding S-52 display settings in a WMS GetMap request using SLD | both | ALcdWMSNamedLayer, TLcdSLDStyledLayerDescriptor, ALcdWMSProxy |
| article | articles/guide/wmsserver/support_sld.html — Limitations | vector |  |
| article | articles/tutorial/ogc/ogc_sldse_introduction.html — How can you use OGC SLD and SE in the Luciad portfolio? | vector |  |
| article | articles/guide/wmsserver/support_sld.html — Decoding/Encoding | both | TLcdSLDStyledLayerDescriptor |
| article | articles/howto/wms/custom_styling.html — Using named styles | both | ALcdWMSNamedLayer, TLcdWMSDataSource |
| article | articles/tutorial/ogc/ogc_sldse_introduction.html — Relationship between SLD and SE | vector |  |
| article | articles/guide/wms/WMS_Ecdis.html — Detecting which layers support S-52/SLD styling | both | ALcdWMSNamedLayer |
| article | articles/guide/wms/WMS_Ecdis.html — Connecting to an ECDIS-enabled WMS server (hit) | vector |  |
| article | articles/howto/wms/custom_styling.html — How to customize the styling of WMS data (hit) | weak |  |

### B56: 137 members (134 article, 3 sample); 6 search hits
Most shared API types: ILcdOWSTransport, ILcdOWSRequest, TLcdOWSOperation, TLcdOWSInputStream, TLcdOGCWMSProxyModelDecoder, TLcdWCSClient

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| article | articles/guide/wmsserver/configure_wms_server.html — Configuring a WMS | both | ILcdRequest, ALcdOGCWMSCommandDispatcherFactory, ILcdModelDecoderFactory, ILcdWMSCapabilitiesDecoder |
| article | articles/tutorial/ogcserver/wms_server.html — What is the OGC Web Server Suite? | vector |  |
| article | articles/guide/wcsserver/wcs_server_api.html — Configuring a WCS | both | ILcdOGCModelDecoderFactory, ILcdRequest, TLcdOGCModelDecoderFactory, ALcdOGCWCSCommandDispatcherFactory |
| article | articles/guide/wmsserver/wms_sample.html — Configuring the server’s capabilities | both | ILcdWMSCapabilitiesDecoder, ILcdGXYViewEncoder |
| article | articles/tutorial/ogcserver/wcs_server.html — What is the OGC Web Server Suite? | vector |  |
| article | articles/tutorial/ogcserver/wfs_server.html — What is the OGC Web Server Suite? | vector |  |
| article | articles/howto/automatedataserving.html — How to do it? | both | ALcdOGCWCSCommandDispatcherFactory, ALcdOGCWFSCommandDispatcherFactory, ALcdOGCWMSCommandDispatcherFactory, ILcdWMSCapabilitiesDecoder |
| article | articles/guide/wmsserver/configure_wms_server.html — Overview (hit) | vector |  |
| article | articles/guide/ogcserver/ogcserverinstall.html — Configuring the servlets | both | ALcdWFSTransactionHandler, ILcdWFSServerModelEncoderFactory, ILcdXYWorldReference |
| article | articles/tutorial/ogcserver/wms_server.html — What is the Luciad WMS server? | vector |  |
| article | articles/guide/wfsserver/configure_wfs_server.html — Configuring a WFS | both | ILcdOGCModelDecoderFactory, ALcdOGCWFSCommandDispatcherFactory, ILcdModelEncoder, ILcdModelReferenceFormatter |
| article | articles/guide/wmsserver/support_sld.html — Providing support for Styled Layer Descriptors | weak |  |
| sample | WCS client | shared API | TLcdWCSClient, TLcdWCSCapabilities, TLcdAWTUtil, ALcdModel |
| article | articles/guide/wmsserver/support_sld.html — Customizing SLD support in the WMS | shared API | ALcdOGCWMSCommandDispatcherFactory, ILcdModelDecoderFactory, ILcdWMSGXYLayerFactory, TLcdOGCWMSCommandDispatcherFactory |
| article | articles/tutorial/ogcserver/getting_started.html — Getting started with the sample OGC Web Server | weak |  |
| article | articles/guide/ows/low_level_wms_requests.html — Setting up a WMS client | shared API | TLcdWMSClient |
| sample | WMS / Lightspeed — WMS client (hit) | shared API | ALcdWMSProxy, TLcdAWTUtil, TLspWMSGetFeatureInfoContextQuery, TLcdWMSGetFeatureInfoContext |
| article | articles/guide/ows/OWS_transport.html — The OWS transport layer | shared API | ILcdOWSTransport |
| article | articles/tutorial/ogcserver/wfs_server.html — What is the Luciad WFS server? | weak |  |
| article | articles/guide/ows/low_level_wms_requests.html — Requesting WMS data | shared API | ILcdOWSRequest, TLcdOWSOperation, TLcdOWSInputStream, TLcdWMSClient |
| article | articles/guide/ows/OWS_transport.html — Performing requests | shared API | ILcdOWSTransport, ILcdOWSRequest, TLcdOWSOperation, TLcdWCSCapabilities |
| article | articles/guide/ows/low_level_wfs_requests.html — Setting up a WFS client | shared API | TLcdWFSClient |
| article | articles/guide/wcsserver/wcs_sample.html — The WCS server samples | shared API | TLcdOGCModelDecoderFactory, ALcdOGCWCSCommandDispatcherFactory |
| article | articles/howto/wms/custom_styling.html — Using custom styles defined on the client | shared API | TLcdWMSDataSource, ALcdWMSProxy, TLcdSLDStyledLayerDescriptor |
| article | articles/guide/ows/low_level_wcs_requests.html — Setting up a WCS client | shared API | TLcdWCSClient |
| | … 112 more | | |

### B62: 124 members (90 article, 14 sample, 20 training); 3 search hits
Most shared API types: ILcyLucyEnv, ILcyGenericMapComponent, TLcyDataFormatManager, ILcdView, TLcyMain, ILcdLayer

| Kind | Member | Reason | Shared API types |
|---|---|---|---|
| sample | Lucy map-centric frontend | both | ILcyLucyEnv, ILcyGenericMapComponent, ILcdView, ILcdLayer |
| sample | Lucy layer-style loading | both | ILcyLucyEnv, ILcyGenericMapComponent, ILcdView, TLcyMain |
| sample | Lucy layer-property editor | both | ILcyLucyEnv, ILcyGenericMapComponent, ILcdView, TLcyMain |
| sample | Lucy Lightspeed style loading | both | ILcyLucyEnv, ILcyGenericMapComponent, TLcyMain, ALcyTool |
| sample | Lucy Mission Map | both | ILcyLucyEnv, ILcyGenericMapComponent, TLcyMain, ILcdLayer |
| sample | Lucy internal-frame frontend | both | ILcyLucyEnv, ILcyGenericMapComponent, ALcyProperties, ILcyApplicationPane |
| sample | Lucy data repository | shared API | ILcyLucyEnv, TLcyDataFormatManager, TLcyMain, ALcyTool |
| sample | Lucy tabbed-pane frontend | shared API | ILcyLucyEnv, TLcdAWTUtil, TLcyTabbedPaneLucyEnvFactory |
| article | articles/guide/lucy/panels/app_pane.html — Adding extra panels to Lucy | shared API | ILcyLucyEnv, TLcyMain, ILcyApplicationPane, ILcyApplicationPaneFactory |
| article | articles/guide/lucy/frontend/custom_frontend.html — Samples | shared API | ILcyLucyEnv, TLcyMain, ILcyApplicationPane, ILcyApplicationPaneFactory |
| sample | Lucy application panes | shared API | ILcyLucyEnv, TLcyMain, ALcyApplicationPaneTool, ALcyTool |
| sample | Lucy style synchronization | shared API | ILcyLucyEnv, ILcyGenericMapComponent, ILcdView, TLcyMain |
| article | articles/guide/lucy/map/map_components.html — What are map components? | shared API | ILcyGenericMapComponent, ILcdView, ILcdLayer |
| sample | Lucy tracking camera | shared API | ILcyLucyEnv, ILcyGenericMapComponent, ILcdView, TLcyMain |
| article | articles/tutorial/lucy/panels/application_pane.html — Goal | shared API | ALcyApplicationPaneTool |
| training | Lucy Training (with notes).md — Summary | shared API | ILcyLucyEnv, TLcyLspMapManager, TLcdStatusEvent |
| sample | Lucy line-style customizer | shared API | ILcyLucyEnv, ILcyGenericMapComponent, TLcyMain, ALcyAddOn |
| sample | Lucy dockable-frame frontend | shared API | ILcyLucyEnv, TLcyLucyEnvFactory |
| training | Lucy Training (with notes).md — · Code snippet: | shared API | ILcyLucyEnv, ILcyGenericMapComponent, TLcyLspMapManager |
| article | articles/guide/lucy/customdata/support_custom_data.html — Working with the Lucy add-ons for model decoding | shared API | ILcyLucyEnv, ALcyDataSourceHandler, ALcyFileTypeDescriptor, TLcyDefaultDecodersAddOn |
| training | Lucy Training (with notes).md — Listen to new map components | shared API | ILcyGenericMapComponent, ILcyGenericMapManagerListener, TLcyGenericMapManagerEvent |
| article | articles/howto/lucy/wmsclientaddon/adding_wms_data_to_map.html — How to add WMS data to a map using the API (hit) | shared API | ILcyLucyEnv, ILcyGenericMapComponent, TLcyDataFormatManager, ILcdDataSource |
| article | articles/guide/lucy/architecture/addons.html — What is an add-on? | shared API | ILcyLucyEnv, ALcyAddOn |
| article | articles/howto/lucy/services/using_service_composite_implementations.html — Working with service-based composite implementations | shared API | ILcyLucyEnv, ILcdGXYLayerFactory, ILcdGXYLayerDecoder, ILcdGXYLayerEncoder |
| sample | Lucy workspace persistence | shared API | ILcyLucyEnv, TLcyMain, TLcdIconFactory, TLcdSWIcon |
| | … 99 more | | |
