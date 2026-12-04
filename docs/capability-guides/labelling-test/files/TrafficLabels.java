import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Point;
import java.awt.geom.Dimension2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import com.luciad.datamodel.ILcdDataObject;
import com.luciad.gui.TLcdSymbol;
import com.luciad.model.ILcdModel;
import com.luciad.realtime.lightspeed.labeling.TLspContinuousLabelingAlgorithm;
import com.luciad.shape.ILcdPoint;
import com.luciad.shape.shape2D.TLcdXYBounds;
import com.luciad.shape.shape2D.TLcdXYPoint;
import com.luciad.shape.shape3D.TLcdXYZPoint;
import com.luciad.transformation.ILcdModelXYZWorldTransformation;
import com.luciad.util.TLcdInterval;
import com.luciad.util.TLcdNoBoundsException;
import com.luciad.util.TLcdOutOfBoundsException;
import com.luciad.util.concurrent.TLcdLockUtil;
import com.luciad.view.TLcdMapScale;
import com.luciad.view.lightspeed.ILspAWTView;
import com.luciad.view.lightspeed.ILspView;
import com.luciad.view.lightspeed.TLspContext;
import com.luciad.view.lightspeed.camera.ALspViewXYZWorldTransformation;
import com.luciad.view.lightspeed.editor.TLspEditContext;
import com.luciad.view.lightspeed.editor.label.ALspLabelEditFilter;
import com.luciad.view.lightspeed.editor.label.TLspLabelEditor;
import com.luciad.view.lightspeed.label.ILspLabelObstacleProvider;
import com.luciad.view.lightspeed.label.ILspLabelPlacer;
import com.luciad.view.lightspeed.label.ILspLabelPriorityProvider;
import com.luciad.view.lightspeed.label.TLspLabelObstacle;
import com.luciad.view.lightspeed.label.TLspLabelPlacer;
import com.luciad.view.lightspeed.label.algorithm.ILspLabelDependencyProvider;
import com.luciad.view.lightspeed.label.algorithm.ILspLabelingAlgorithm;
import com.luciad.view.lightspeed.label.algorithm.TLspLabelLocationProvider;
import com.luciad.view.lightspeed.label.algorithm.discrete.TLspLabelingAlgorithm;
import com.luciad.view.lightspeed.label.location.ALspLabelLocation;
import com.luciad.view.lightspeed.layer.ILspInteractivePaintableLayer;
import com.luciad.view.lightspeed.layer.ILspLayer;
import com.luciad.view.lightspeed.layer.TLspPaintRepresentation;
import com.luciad.view.lightspeed.layer.TLspPaintRepresentationState;
import com.luciad.view.lightspeed.layer.TLspPaintState;
import com.luciad.view.lightspeed.layer.shape.TLspShapeLayerBuilder;
import com.luciad.view.lightspeed.painter.ILspPainter;
import com.luciad.view.lightspeed.painter.label.TLspLabelID;
import com.luciad.view.lightspeed.painter.label.TLspLabelPainter;
import com.luciad.view.lightspeed.painter.label.location.ILspStampLocationLabelPainter;
import com.luciad.view.lightspeed.painter.label.location.TLspStampLabelLocation;
import com.luciad.view.lightspeed.painter.label.style.ALspLabelTextProviderStyle;
import com.luciad.view.lightspeed.painter.label.style.TLspDataObjectLabelTextProviderStyle;
import com.luciad.view.lightspeed.query.TLspPaintedObjectsQuery;
import com.luciad.view.lightspeed.style.ALspStyle;
import com.luciad.view.lightspeed.style.ILspWorldElevationStyle.ElevationMode;
import com.luciad.view.lightspeed.style.TLspFillStyle;
import com.luciad.view.lightspeed.style.TLspIconStyle;
import com.luciad.view.lightspeed.style.TLspLabelBoxStyle;
import com.luciad.view.lightspeed.style.TLspLineStyle;
import com.luciad.view.lightspeed.style.TLspPinLineStyle;
import com.luciad.view.lightspeed.style.TLspTextStyle;
import com.luciad.view.lightspeed.style.styler.ALspLabelStyleCollector;
import com.luciad.view.lightspeed.style.styler.ALspLabelStyler;
import com.luciad.view.lightspeed.style.styler.TLspLabelStyler;

/**
 * Air traffic labeling for a Lightspeed AWT view: airspaces, airports and tracks.
 */
public class TrafficLabels {

  private static final String BLOCK = "block";
  private static final String COMMENT = "comment";

  /** Track icon diameter in pixels, also used for the obstacle size. */
  private static final int TRACK_ICON_SIZE = 8;

  private TrafficLabels() {
  }

  public static void install(ILspAWTView aView, ILcdModel aAirports, ILcdModel aTracks, ILcdModel aAirspaces) {
    aView.addLayer(createAirspaceLayer(aAirspaces));
    aView.addLayer(createAirportLayer(aAirports));

    ILspInteractivePaintableLayer trackLayer = createTrackLayer(aTracks);
    aView.addLayer(trackLayer);

    // Keep data blocks away from the track icons: obstacles for the realtime group only.
    // The airport labels are in another group, so tracks never move or drop them.
    TLspLabelPlacer placer;
    ILspLabelPlacer current = aView.getLabelPlacer();
    if (current instanceof TLspLabelPlacer) {
      placer = (TLspLabelPlacer) current;
    } else {
      placer = new TLspLabelPlacer(aView);
      aView.setLabelPlacer(placer);
    }
    placer.addLabelObstacleProvider(TLspLabelPlacer.DEFAULT_REALTIME_GROUP, new TrackIconObstacleProvider(trackLayer));
  }

  // ---------------------------------------------------------------------------------------------
  // Airspaces
  // ---------------------------------------------------------------------------------------------

  private static ILspLayer createAirspaceLayer(ILcdModel aModel) {
    TLspFillStyle fill = TLspFillStyle.newBuilder()
                                      .color(new Color(70, 130, 220, 70))
                                      .elevationMode(ElevationMode.ABOVE_ELLIPSOID)
                                      .build();
    TLspLineStyle line = TLspLineStyle.newBuilder()
                                      .color(new Color(70, 130, 220, 200))
                                      .width(1)
                                      .elevationMode(ElevationMode.ABOVE_ELLIPSOID)
                                      .build();
    return TLspShapeLayerBuilder.newBuilder()
                                .model(aModel)
                                .label("Airspaces")
                                .selectable(false)
                                .bodyStyles(TLspPaintState.REGULAR, fill, line)
                                .build();
  }

  // ---------------------------------------------------------------------------------------------
  // Airports
  // ---------------------------------------------------------------------------------------------

  private static ILspLayer createAirportLayer(ILcdModel aModel) {
    TLspTextStyle text = TLspTextStyle.newBuilder()
                                      .font(Font.decode("SansSerif-BOLD-11"))
                                      .textColor(Color.white)
                                      .haloColor(Color.black)
                                      .haloThickness(1)
                                      .build();
    TLspTextStyle selectedText = text.asBuilder().textColor(Color.orange).build();
    TLspDataObjectLabelTextProviderStyle textProvider =
        TLspDataObjectLabelTextProviderStyle.newBuilder().expressions("NAME").build();

    // Discrete algorithm: labels never overlap, labels without room are dropped
    // in priority order, so the busiest airports keep their label.
    ILspLabelingAlgorithm algorithm = new TLspLabelingAlgorithm(
        new TLspLabelLocationProvider(5, TLspLabelLocationProvider.Location.EAST,
                                      TLspLabelLocationProvider.Location.WEST,
                                      TLspLabelLocationProvider.Location.NORTH,
                                      TLspLabelLocationProvider.Location.SOUTH));

    TLspLabelStyler labelStyler = TLspLabelStyler.newBuilder()
                                                 .group(TLspLabelPlacer.DEFAULT_DECLUTTER_GROUP)
                                                 .algorithm(algorithm)
                                                 .priority(new AirportPriorityProvider())
                                                 .styles(text, textProvider)
                                                 .build();
    TLspLabelStyler selectedLabelStyler = labelStyler.asBuilder().styles(selectedText, textProvider).build();

    TLspIconStyle icon = TLspIconStyle.newBuilder()
                                      .icon(new TLcdSymbol(TLcdSymbol.FILLED_CIRCLE, 6, Color.black, Color.white))
                                      .elevationMode(ElevationMode.ON_TERRAIN)
                                      .build();

    return TLspShapeLayerBuilder.newBuilder()
                                .model(aModel)
                                .label("Airports")
                                .selectable(true)
                                .bodyStyles(TLspPaintState.REGULAR, icon)
                                .labelStyler(TLspPaintState.REGULAR, labelStyler)
                                .labelStyler(TLspPaintState.SELECTED, selectedLabelStyler)
                                .build();
  }

  /** Busier airports get a lower number, which means a higher priority (0 is highest). */
  private static final class AirportPriorityProvider implements ILspLabelPriorityProvider {
    @Override
    public int getPriority(TLspLabelID aLabel, TLspPaintState aPaintState, TLspContext aContext) {
      Object domainObject = aLabel.getDomainObject();
      Object traffic = value(domainObject, "TRAFFIC");
      if (traffic instanceof Number) {
        long movements = Math.max(0L, ((Number) traffic).longValue());
        return (int) Math.max(0L, Integer.MAX_VALUE - movements);
      }
      return Integer.MAX_VALUE;
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Tracks
  // ---------------------------------------------------------------------------------------------

  private static ILspInteractivePaintableLayer createTrackLayer(ILcdModel aModel) {
    // Continuous (realtime) labeling: never drops a label, moves labels gently, reuses
    // relative locations over any zoom change, and makes the comment follow the data block.
    DataBlockAlgorithm algorithm = new DataBlockAlgorithm();
    algorithm.setReuseLocationsScaleRatioInterval(new TLcdInterval(0.0, Double.MAX_VALUE));
    algorithm.setMaxCoverage(Double.MAX_VALUE);
    algorithm.setClampOnScreenEdges(false);
    algorithm.setPadding(2);
    algorithm.setLabelMovementBehavior(TLspContinuousLabelingAlgorithm.LabelMovementBehavior.REDUCED_MOVEMENT);
    algorithm.setMasterSlaveDependencyProvider(new ILspLabelDependencyProvider() {
      @Override
      public void getDependingLabels(TLspLabelID aLabel, TLspPaintState aPaintState, TLspContext aContext,
                                     List<TLspLabelID> aDependingIdentifiersSFCT) {
        if (COMMENT.equals(aLabel.getSubLabelID())) {
          // The comment is a slave of the data block of the same track.
          aDependingIdentifiersSFCT.add(new TLspLabelID(aLabel.getLayer(), aLabel.getPaintRepresentation(),
                                                        aLabel.getDomainObject(), BLOCK));
        }
      }
    });

    Color regularColor = new Color(10, 10, 55);
    Color selectedColor = new Color(200, 0, 0);
    TrackLabelStyler regularStyler = new TrackLabelStyler(algorithm, regularColor);
    TrackLabelStyler selectedStyler = new TrackLabelStyler(algorithm, selectedColor);

    TLspIconStyle regularIcon = TLspIconStyle.newBuilder()
                                             .icon(new TLcdSymbol(TLcdSymbol.CIRCLE, TRACK_ICON_SIZE, new Color(10, 10, 55)))
                                             .elevationMode(ElevationMode.ABOVE_ELLIPSOID)
                                             .build();
    TLspIconStyle selectedIcon = TLspIconStyle.newBuilder()
                                              .icon(new TLcdSymbol(TLcdSymbol.CIRCLE, TRACK_ICON_SIZE, selectedColor))
                                              .elevationMode(ElevationMode.ABOVE_ELLIPSOID)
                                              .build();

    // Sticky on edit: while and after the user drags a data block it is not moved by the algorithm.
    TLspLabelEditor labelEditor = new TLspLabelEditor();
    labelEditor.setStickyOnEdit(true);
    // Only the data block can be dragged; the comment follows it.
    labelEditor.setLabelEditFilter(new ALspLabelEditFilter() {
      @Override
      public boolean canEditLabel(TLspLabelID aLabel, TLspEditContext aContext) {
        return BLOCK.equals(aLabel.getSubLabelID());
      }
    });

    ILspInteractivePaintableLayer layer = TLspShapeLayerBuilder
        .newBuilder(ILspLayer.LayerType.REALTIME)
        .model(aModel)
        .label("Tracks")
        .selectable(true)
        .culling(false)
        .bodyStyles(TLspPaintState.REGULAR, regularIcon)
        .bodyStyles(TLspPaintState.SELECTED, selectedIcon)
        .bodyStyles(TLspPaintState.EDITED, selectedIcon)
        .labelStyler(TLspPaintState.REGULAR, regularStyler)
        .labelStyler(TLspPaintState.SELECTED, selectedStyler)
        .labelStyler(TLspPaintState.EDITED, selectedStyler)
        .labelEditable(true)
        .labelEditor(labelEditor)
        // Labels are not shown when zoomed out beyond 1:5,000,000
        .labelMapScaleRange(TLcdMapScale.createScaleRange(TLcdMapScale.fromDenominator(5_000_000), TLcdMapScale.MAX_ZOOMED_IN))
        .build();

    ILspPainter labelPainter = layer.getPainter(TLspPaintRepresentation.LABEL);
    if (labelPainter instanceof TLspLabelPainter) {
      TLspLabelPainter painter = (TLspLabelPainter) labelPainter;
      painter.setDefaultOpacityFadeDuration(0);   // appear and disappear immediately
      painter.setHorizonFading(false);            // no fading near the horizon in 3D either
      painter.setOverlayLabels(true);             // paint labels on top of transparent airspaces in 3D
    }
    return layer;
  }

  /**
   * Styler for the two track labels: the data block (callsign, altitude) and, only when COMMENT is set,
   * a smaller comment label anchored to the data block.
   */
  private static final class TrackLabelStyler extends ALspLabelStyler {
    private final ILspLabelingAlgorithm fAlgorithm;
    private final List<ALspStyle> fBlockStyles = new ArrayList<ALspStyle>();
    private final List<ALspStyle> fCommentStyles = new ArrayList<ALspStyle>();

    TrackLabelStyler(ILspLabelingAlgorithm aAlgorithm, Color aTextColor) {
      fAlgorithm = aAlgorithm;
      TLspLabelBoxStyle box = TLspLabelBoxStyle.newBuilder()
                                               .filled(true)
                                               .fillColor(new Color(255, 255, 255))
                                               .frameThickness(1)
                                               .frameColor(aTextColor)
                                               .padding(2)
                                               .build();
      TLspPinLineStyle pin = TLspPinLineStyle.newBuilder().color(aTextColor).width(1).build();

      fBlockStyles.add(TLspTextStyle.newBuilder()
                                    .font(Font.decode("SansSerif-BOLD-11"))
                                    .textColor(aTextColor)
                                    .alignment(TLspTextStyle.Alignment.LEFT)
                                    .build());
      fBlockStyles.add(new BlockTextProvider());
      fBlockStyles.add(box);
      fBlockStyles.add(pin);

      fCommentStyles.add(TLspTextStyle.newBuilder()
                                      .font(Font.decode("SansSerif-PLAIN-9"))
                                      .textColor(aTextColor)
                                      .alignment(TLspTextStyle.Alignment.LEFT)
                                      .build());
      fCommentStyles.add(new CommentTextProvider());
      fCommentStyles.add(box);
      fCommentStyles.add(pin);
    }

    @Override
    public void style(Collection<?> aObjects, ALspLabelStyleCollector aStyleCollector, TLspContext aContext) {
      aStyleCollector.objects(aObjects)
                     .label(BLOCK)
                     .group(TLspLabelPlacer.DEFAULT_REALTIME_GROUP)
                     .algorithm(fAlgorithm)
                     .styles(fBlockStyles)
                     .submit();

      List<Object> withComment = new ArrayList<Object>();
      for (Object object : aObjects) {
        if (hasComment(object)) {
          withComment.add(object);
        }
      }
      if (!withComment.isEmpty()) {
        aStyleCollector.objects(withComment)
                       .label(COMMENT)
                       .anchorLabel(BLOCK)
                       .group(TLspLabelPlacer.DEFAULT_REALTIME_GROUP)
                       .algorithm(fAlgorithm)
                       .styles(fCommentStyles)
                       .submit();
      }
    }
  }

  private static boolean hasComment(Object aObject) {
    Object comment = value(aObject, "COMMENT");
    return comment != null && !comment.toString().trim().isEmpty();
  }

  /** Two lines: callsign and altitude. Read from the data object each time the label is styled. */
  private static final class BlockTextProvider extends ALspLabelTextProviderStyle {
    @Override
    public String[] getText(Object aDomainObject, Object aSubLabelID, TLspContext aContext) {
      Object callsign = value(aDomainObject, "CALLSIGN");
      Object altitude = value(aDomainObject, "ALTITUDE");
      String line1 = callsign == null ? "" : callsign.toString();
      String line2 = altitude instanceof Number
                     ? String.format(Locale.ROOT, "%.0f m", ((Number) altitude).doubleValue())
                     : "";
      return new String[]{line1, line2};
    }
  }

  private static final class CommentTextProvider extends ALspLabelTextProviderStyle {
    @Override
    public String[] getText(Object aDomainObject, Object aSubLabelID, TLspContext aContext) {
      Object comment = value(aDomainObject, "COMMENT");
      if (comment == null || comment.toString().trim().isEmpty()) {
        return null;
      }
      return new String[]{comment.toString()};
    }
  }

  /**
   * Continuous labeling algorithm with a fixed pixel offset for the data block (so zooming never
   * changes the side or offset), the offset the user chose after dragging, and the comment below the data block.
   */
  private static final class DataBlockAlgorithm extends TLspContinuousLabelingAlgorithm {
    /** Offset (in pixels, relative to the track) the user dragged a data block to. */
    private final Map<Object, Point> fUserOffsets = new WeakHashMap<Object, Point>();

    @Override
    protected void retrieveDesiredLocation(TLspLabelID aLabel, TLspPaintState aPaintState, TLspContext aContext,
                                           Point aRelativeLocationSFCT) {
      ILspStampLocationLabelPainter painter = stampPainter(aLabel);
      Dimension2D size = new Dimension();
      try {
        if (painter != null) {
          painter.labelDimensionSFCT(aLabel, aPaintState, aContext, size);
        }
      } catch (TLcdNoBoundsException e) {
        // use zero size
      }

      if (COMMENT.equals(aLabel.getSubLabelID())) {
        // Relative to the data block (its anchor): directly below it, left aligned.
        Dimension2D blockSize = new Dimension();
        try {
          TLspLabelID block = new TLspLabelID(aLabel.getLayer(), aLabel.getPaintRepresentation(),
                                              aLabel.getDomainObject(), BLOCK);
          if (painter != null) {
            painter.labelDimensionSFCT(block, aPaintState, aContext, blockSize);
          }
        } catch (TLcdNoBoundsException e) {
          // use zero size
        }
        int x = (int) Math.round((size.getWidth() - blockSize.getWidth()) / 2.0);
        int y = (int) Math.round(blockSize.getHeight() / 2.0 + size.getHeight() / 2.0 + 1);
        aRelativeLocationSFCT.setLocation(x, y);
        return;
      }

      // Data block: remember where the user put it, relative to the track.
      Object domainObject = aLabel.getDomainObject();
      Point userOffset = readUserOffset(aLabel, aContext);
      synchronized (fUserOffsets) {
        if (userOffset != null) {
          fUserOffsets.put(domainObject, userOffset);
        } else {
          userOffset = fUserOffsets.get(domainObject);
        }
      }
      if (userOffset != null) {
        aRelativeLocationSFCT.setLocation(userOffset);
        return;
      }

      // Default: up and to the right of the icon, constant in pixels at every scale.
      int gap = TRACK_ICON_SIZE / 2 + 6;
      int x = (int) Math.round(gap + size.getWidth() / 2.0);
      int y = (int) -Math.round(gap + size.getHeight() / 2.0);
      aRelativeLocationSFCT.setLocation(x, y);
    }

    /** Returns the view offset of the current location if the user placed it with the label editor. */
    private Point readUserOffset(TLspLabelID aLabel, TLspContext aContext) {
      ILspView view = aContext.getView();
      ALspLabelLocation location = view.getLabelPlacer().getLabelLocations().getLabelLocation(view, aLabel).getLocation();
      if (location instanceof TLspStampLabelLocation && location.isEditedByEditor()) {
        TLspStampLabelLocation stamp = (TLspStampLabelLocation) location;
        if (!stamp.isAbsoluteViewLocation()) {
          TLcdXYPoint offset = new TLcdXYPoint();
          stamp.getViewOffset(offset);
          return new Point((int) Math.round(offset.getX()), (int) Math.round(offset.getY()));
        }
      }
      return null;
    }

    private static ILspStampLocationLabelPainter stampPainter(TLspLabelID aLabel) {
      ILspLayer layer = aLabel.getLayer();
      if (layer instanceof ILspInteractivePaintableLayer) {
        ILspPainter painter = ((ILspInteractivePaintableLayer) layer).getPainter(aLabel.getPaintRepresentation());
        if (painter instanceof ILspStampLocationLabelPainter) {
          return (ILspStampLocationLabelPainter) painter;
        }
      }
      return null;
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Obstacles
  // ---------------------------------------------------------------------------------------------

  /** Reports the on-screen track icons as obstacles, so data blocks avoid them. */
  private static final class TrackIconObstacleProvider implements ILspLabelObstacleProvider {
    private final ILspInteractivePaintableLayer fLayer;
    private final List<TLspPaintRepresentationState> fStates = new CopyOnWriteArrayList<TLspPaintRepresentationState>();

    TrackIconObstacleProvider(ILspInteractivePaintableLayer aLayer) {
      fLayer = aLayer;
      fStates.add(TLspPaintRepresentationState.REGULAR_BODY);
      fStates.add(TLspPaintRepresentationState.SELECTED_BODY);
      fStates.add(TLspPaintRepresentationState.EDITED_BODY);
    }

    @Override
    public void getLabelObstacles(ILspView aView, List<TLspLabelObstacle> aObstaclesSFCT) {
      TLspContext context = new TLspContext(fLayer, aView);
      TLcdXYBounds viewBounds = new TLcdXYBounds(0, 0, aView.getWidth(), aView.getHeight());
      ILcdModelXYZWorldTransformation m2w = context.getModelXYZWorldTransformation();
      ALspViewXYZWorldTransformation v2w = context.getViewXYZWorldTransformation();
      TLcdXYZPoint worldPoint = new TLcdXYZPoint();
      TLcdXYZPoint viewPoint = new TLcdXYZPoint();
      ILcdModel model = fLayer.getModel();
      double size = TRACK_ICON_SIZE + 2;

      for (TLspPaintRepresentationState state : fStates) {
        Collection<Object> objects = fLayer.query(new TLspPaintedObjectsQuery(state, viewBounds), context);
        if (objects == null) {
          continue;
        }
        TLcdLockUtil.readLock(model);
        try {
          for (Object object : objects) {
            if (!(object instanceof ILcdPoint)) {
              continue;
            }
            try {
              m2w.modelPoint2worldSFCT((ILcdPoint) object, worldPoint);
              v2w.worldPoint2ViewSFCT(worldPoint, viewPoint);
              aObstaclesSFCT.add(new TLspLabelObstacle(viewPoint.getX() - size / 2, viewPoint.getY() - size / 2,
                                                       size, size, 0.0));
            } catch (TLcdOutOfBoundsException ignored) {
              // point cannot be shown, no obstacle
            }
          }
        } finally {
          TLcdLockUtil.readUnlock(model);
        }
      }
    }
  }

  // ---------------------------------------------------------------------------------------------

  private static Object value(Object aObject, String aProperty) {
    if (aObject instanceof ILcdDataObject) {
      try {
        return ((ILcdDataObject) aObject).getValue(aProperty);
      } catch (IllegalArgumentException e) {
        return null;
      }
    }
    return null;
  }
}
