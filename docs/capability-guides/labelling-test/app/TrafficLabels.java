import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Point;
import java.awt.geom.Dimension2D;
import java.util.Collection;
import java.util.List;

import javax.swing.Timer;

import com.luciad.datamodel.ILcdDataObject;
import com.luciad.gui.TLcdSymbol;
import com.luciad.model.ILcdModel;
import com.luciad.realtime.lightspeed.labeling.TLspContinuousLabelingAlgorithm;
import com.luciad.shape.shape2D.TLcdXYBounds;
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
import com.luciad.view.lightspeed.editor.label.TLspLabelEditor;
import com.luciad.view.lightspeed.label.ILspLabelObstacleProvider;
import com.luciad.view.lightspeed.label.ILspLabelPlacer;
import com.luciad.view.lightspeed.label.TLspLabelObstacle;
import com.luciad.view.lightspeed.label.TLspLabelPlacer;
import com.luciad.view.lightspeed.label.algorithm.ILspLabelDependencyProvider;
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
import com.luciad.view.lightspeed.painter.label.style.ALspLabelTextProviderStyle;
import com.luciad.view.lightspeed.painter.label.style.TLspDataObjectLabelTextProviderStyle;
import com.luciad.view.lightspeed.query.TLspPaintedObjectsQuery;
import com.luciad.view.lightspeed.style.ALspStyle;
import com.luciad.view.lightspeed.style.TLspFillStyle;
import com.luciad.view.lightspeed.style.TLspIconStyle;
import com.luciad.view.lightspeed.style.TLspLineStyle;
import com.luciad.view.lightspeed.style.TLspPinLineStyle;
import com.luciad.view.lightspeed.style.TLspTextStyle;
import com.luciad.view.lightspeed.style.styler.ALspLabelStyleCollector;
import com.luciad.view.lightspeed.style.styler.ALspLabelStyler;

/**
 * Installs airport, track and airspace layers with the requested labeling behavior.
 */
public class TrafficLabels {

  private static final String AIRPORT_NAME = "NAME";
  private static final String AIRPORT_TRAFFIC = "TRAFFIC";
  private static final String TRACK_CALLSIGN = "CALLSIGN";
  private static final String TRACK_ALTITUDE = "ALTITUDE";
  private static final String TRACK_COMMENT = "COMMENT";

  private static final Object BLOCK = "block";
  private static final Object COMMENT = "comment";

  private static final int ICON_SIZE = 8;
  private static final int BLOCK_OFFSET_X = 45;
  private static final int BLOCK_OFFSET_Y = -30;

  private TrafficLabels() {
  }

  public static void install(ILspAWTView aView, ILcdModel aAirports, ILcdModel aTracks, ILcdModel aAirspaces) {
    ILspLayer airspaceLayer = createAirspaceLayer(aAirspaces);
    ILspLayer airportLayer = createAirportLayer(aAirports);
    ILspInteractivePaintableLayer trackLayer = createTrackLayer(aTracks);

    aView.addLayer(airspaceLayer);
    aView.addLayer(airportLayer);
    aView.addLayer(trackLayer);

    installTrackObstacles(aView, trackLayer);
    startContinuousPlacement(aView, trackLayer);
  }

  // ---------------------------------------------------------------------------------------------
  // Airspaces
  // ---------------------------------------------------------------------------------------------

  private static ILspLayer createAirspaceLayer(ILcdModel aModel) {
    TLspFillStyle fill = TLspFillStyle.newBuilder().color(new Color(60, 120, 220, 70)).build();
    TLspLineStyle line = TLspLineStyle.newBuilder().color(new Color(60, 120, 220)).build();
    return TLspShapeLayerBuilder.newBuilder()
                                .model(aModel)
                                .bodyStyles(TLspPaintState.REGULAR, fill, line)
                                .build();
  }

  // ---------------------------------------------------------------------------------------------
  // Airports: discrete declutter, busiest airports have the highest priority
  // ---------------------------------------------------------------------------------------------

  private static ILspLayer createAirportLayer(ILcdModel aModel) {
    TLspIconStyle icon = TLspIconStyle.newBuilder()
                                      .icon(new TLcdSymbol(TLcdSymbol.FILLED_CIRCLE, 6, Color.black, Color.white))
                                      .build();
    ALspLabelStyler styler = new ALspLabelStyler() {
      private final TLspTextStyle fText = TLspTextStyle.newBuilder()
                                                        .font(Font.decode("Default-PLAIN-11"))
                                                        .textColor(Color.white)
                                                        .haloColor(Color.black)
                                                        .build();
      private final TLspDataObjectLabelTextProviderStyle fName = TLspDataObjectLabelTextProviderStyle.newBuilder()
                                                                                                    .expressions(AIRPORT_NAME)
                                                                                                    .build();

      @Override
      public void style(Collection<?> aObjects, ALspLabelStyleCollector aStyleCollector, TLspContext aContext) {
        for (Object object : aObjects) {
          // Priority 0 is the highest. Busier airports get a lower number.
          aStyleCollector.object(object)
                         .priority(priorityFor(object))
                         .styles(fText, fName)
                         .submit();
        }
      }
    };
    return TLspShapeLayerBuilder.newBuilder()
                                .model(aModel)
                                .bodyStyles(TLspPaintState.REGULAR, icon)
                                .labelStyler(TLspPaintState.REGULAR, styler)
                                .build();
  }

  private static int priorityFor(Object aObject) {
    if (aObject instanceof ILcdDataObject) {
      Object traffic = ((ILcdDataObject) aObject).getValue(AIRPORT_TRAFFIC);
      if (traffic instanceof Number) {
        long value = Math.max(0L, ((Number) traffic).longValue());
        return (int) Math.max(0L, Integer.MAX_VALUE - value);
      }
    }
    return Integer.MAX_VALUE;
  }

  // ---------------------------------------------------------------------------------------------
  // Tracks
  // ---------------------------------------------------------------------------------------------

  private static ILspInteractivePaintableLayer createTrackLayer(ILcdModel aModel) {
    TLspIconStyle regularIcon = TLspIconStyle.newBuilder()
                                             .icon(new TLcdSymbol(TLcdSymbol.CIRCLE, ICON_SIZE, Color.white, new Color(0, 160, 0)))
                                             .build();
    TLspIconStyle selectedIcon = TLspIconStyle.newBuilder()
                                              .icon(new TLcdSymbol(TLcdSymbol.CIRCLE, ICON_SIZE, Color.white, Color.red))
                                              .build();

    TLspContinuousLabelingAlgorithm algorithm = createAlgorithm();

    TLspLabelEditor labelEditor = new TLspLabelEditor();
    labelEditor.setStickyOnEdit(true);

    ILspInteractivePaintableLayer layer = TLspShapeLayerBuilder.newBuilder()
                                                               .model(aModel)
                                                               .layerType(ILspLayer.LayerType.REALTIME)
                                                               .bodyStyles(TLspPaintState.REGULAR, regularIcon)
                                                               .bodyStyles(TLspPaintState.SELECTED, selectedIcon)
                                                               .labelStyler(TLspPaintState.REGULAR, new TrackLabelStyler(algorithm, new Color(255, 255, 255)))
                                                               .labelStyler(TLspPaintState.SELECTED, new TrackLabelStyler(algorithm, Color.red))
                                                               .selectable(true)
                                                               .labelEditable(true)
                                                               .labelEditor(labelEditor)
                                                               .labelMapScaleRange(TLcdMapScale.createScaleRange(new TLcdMapScale(1d / 5_000_000), TLcdMapScale.MAX_ZOOMED_IN))
                                                               .build();

    for (TLspPaintRepresentation rep : layer.getPaintRepresentations()) {
      layer.setVisible(rep, true);
    }

    ILspPainter labelPainter = layer.getPainter(TLspPaintRepresentation.LABEL);
    if (labelPainter instanceof TLspLabelPainter) {
      TLspLabelPainter painter = (TLspLabelPainter) labelPainter;
      // Labels appear and disappear immediately.
      painter.setDefaultOpacityFadeDuration(0);
      // Labels are painted in front of the transparent airspaces in 3D.
      painter.setOverlayLabels(true);
    }
    return layer;
  }

  private static TLspContinuousLabelingAlgorithm createAlgorithm() {
    TLspContinuousLabelingAlgorithm algorithm = new TLspContinuousLabelingAlgorithm() {
      @Override
      protected void retrieveDesiredLocation(TLspLabelID aLabel, TLspPaintState aPaintState, TLspContext aContext, Point aRelativeLocationSFCT) {
        if (COMMENT.equals(aLabel.getSubLabelID())) {
          // Place the comment directly under the data block.
          double dy = BLOCK_OFFSET_Y;
          try {
            Dimension2D block = dimension(aLabel, BLOCK, aPaintState, aContext);
            Dimension2D comment = dimension(aLabel, COMMENT, aPaintState, aContext);
            dy += block.getHeight() * 0.5 + comment.getHeight() * 0.5;
          } catch (TLcdNoBoundsException e) {
            dy += 30;
          }
          aRelativeLocationSFCT.setLocation(BLOCK_OFFSET_X, dy);
        } else {
          aRelativeLocationSFCT.setLocation(BLOCK_OFFSET_X, BLOCK_OFFSET_Y);
        }
      }
    };
    // Never drop a data block.
    algorithm.setMaxCoverage(Double.MAX_VALUE);
    // Always reuse previous locations, so that zooming does not make blocks jump.
    algorithm.setReuseLocationsScaleRatioInterval(new TLcdInterval(0.0, Double.MAX_VALUE));
    algorithm.setLabelMovementBehavior(TLspContinuousLabelingAlgorithm.LabelMovementBehavior.REDUCED_MOVEMENT);
    algorithm.setMinDistance(8f);
    algorithm.setPadding(2.0);
    // The comment label follows its data block.
    algorithm.setMasterSlaveDependencyProvider(new ILspLabelDependencyProvider() {
      @Override
      public void getDependingLabels(TLspLabelID aLabel, TLspPaintState aPaintState, TLspContext aContext, List<TLspLabelID> aDependingIdentifiersSFCT) {
        if (COMMENT.equals(aLabel.getSubLabelID())) {
          aDependingIdentifiersSFCT.add(new TLspLabelID(aLabel.getLayer(), aLabel.getPaintRepresentation(), aLabel.getDomainObject(), BLOCK));
        }
      }
    });
    return algorithm;
  }

  private static Dimension2D dimension(TLspLabelID aLabel, Object aSubLabel, TLspPaintState aPaintState, TLspContext aContext) throws TLcdNoBoundsException {
    ILspInteractivePaintableLayer layer = (ILspInteractivePaintableLayer) aLabel.getLayer();
    ILspStampLocationLabelPainter painter = (ILspStampLocationLabelPainter) layer.getPainter(aLabel.getPaintRepresentation());
    TLspLabelID id = new TLspLabelID(aLabel.getLayer(), aLabel.getPaintRepresentation(), aLabel.getDomainObject(), aSubLabel);
    Dimension2D result = new Dimension();
    painter.labelDimensionSFCT(id, aPaintState, aContext, result);
    return result;
  }

  private static class TrackLabelStyler extends ALspLabelStyler {
    private final TLspContinuousLabelingAlgorithm fAlgorithm;
    private final ALspStyle fBlockText;
    private final ALspStyle fCommentText;
    private final ALspStyle fPin = TLspPinLineStyle.newBuilder().build();

    TrackLabelStyler(TLspContinuousLabelingAlgorithm aAlgorithm, Color aTextColor) {
      fAlgorithm = aAlgorithm;
      fBlockText = TLspTextStyle.newBuilder().font(Font.decode("Default-BOLD-12")).textColor(aTextColor).haloColor(Color.black).build();
      fCommentText = TLspTextStyle.newBuilder().font(Font.decode("Default-PLAIN-10")).textColor(aTextColor).haloColor(Color.black).build();
    }

    @Override
    public void style(Collection<?> aObjects, ALspLabelStyleCollector aStyleCollector, TLspContext aContext) {
      aStyleCollector.objects(aObjects)
                     .group(TLspLabelPlacer.DEFAULT_REALTIME_GROUP)
                     .algorithm(fAlgorithm)
                     .label(BLOCK)
                     .styles(fBlockText, fPin, new BlockText())
                     .submit();
      for (Object object : aObjects) {
        if (hasComment(object)) {
          aStyleCollector.object(object)
                         .group(TLspLabelPlacer.DEFAULT_REALTIME_GROUP)
                         .algorithm(fAlgorithm)
                         .label(COMMENT)
                         .anchorLabel(BLOCK)
                         .styles(fCommentText, new CommentText())
                         .submit();
        }
      }
    }
  }

  private static boolean hasComment(Object aObject) {
    return aObject instanceof ILcdDataObject && ((ILcdDataObject) aObject).getValue(TRACK_COMMENT) != null;
  }

  /** Two lines, read from the track each time the label is styled: callsign and altitude. */
  private static class BlockText extends ALspLabelTextProviderStyle {
    @Override
    public String[] getText(Object aDomainObject, Object aSubLabelID, TLspContext aContext) {
      ILcdDataObject track = (ILcdDataObject) aDomainObject;
      Object callsign = track.getValue(TRACK_CALLSIGN);
      Object altitude = track.getValue(TRACK_ALTITUDE);
      String alt = altitude instanceof Number ? String.format("%.0f", ((Number) altitude).doubleValue()) : "-";
      return new String[]{String.valueOf(callsign), alt};
    }

    @Override
    public boolean equals(Object o) {
      return o != null && o.getClass() == getClass() && super.equals(o);
    }

    @Override
    public int hashCode() {
      return super.hashCode() * 31 + 1;
    }
  }

  private static class CommentText extends ALspLabelTextProviderStyle {
    @Override
    public String[] getText(Object aDomainObject, Object aSubLabelID, TLspContext aContext) {
      Object comment = ((ILcdDataObject) aDomainObject).getValue(TRACK_COMMENT);
      return new String[]{comment == null ? "" : comment.toString()};
    }

    @Override
    public boolean equals(Object o) {
      return o != null && o.getClass() == getClass() && super.equals(o);
    }

    @Override
    public int hashCode() {
      return super.hashCode() * 31 + 2;
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Placement support
  // ---------------------------------------------------------------------------------------------

  /** Track icons are obstacles for the realtime declutter group. */
  private static void installTrackObstacles(ILspView aView, final ILspInteractivePaintableLayer aTrackLayer) {
    ILspLabelPlacer current = aView.getLabelPlacer();
    TLspLabelPlacer placer;
    if (current instanceof TLspLabelPlacer) {
      placer = (TLspLabelPlacer) current;
    } else {
      placer = new TLspLabelPlacer(aView);
      aView.setLabelPlacer(placer);
    }
    placer.addLabelObstacleProvider(TLspLabelPlacer.DEFAULT_REALTIME_GROUP, new ILspLabelObstacleProvider() {
      @Override
      public void getLabelObstacles(ILspView aObstacleView, List<TLspLabelObstacle> aObstaclesSFCT) {
        TLcdXYZPoint worldPoint = new TLcdXYZPoint();
        TLcdXYZPoint viewPoint = new TLcdXYZPoint();
        TLcdXYBounds viewBounds = new TLcdXYBounds(0, 0, aObstacleView.getWidth(), aObstacleView.getHeight());
        TLspContext context = new TLspContext(aTrackLayer, aObstacleView);
        Collection<Object> painted = aTrackLayer.query(new TLspPaintedObjectsQuery(TLspPaintRepresentationState.REGULAR_BODY, viewBounds), context);
        Collection<Object> selected = aTrackLayer.query(new TLspPaintedObjectsQuery(TLspPaintRepresentationState.SELECTED_BODY, viewBounds), context);
        ILcdModel model = aTrackLayer.getModel();
        TLcdLockUtil.readLock(model);
        try {
          ILcdModelXYZWorldTransformation m2w = context.getModelXYZWorldTransformation();
          ALspViewXYZWorldTransformation v2w = context.getViewXYZWorldTransformation();
          addObstacles(painted, m2w, v2w, worldPoint, viewPoint, aObstaclesSFCT);
          addObstacles(selected, m2w, v2w, worldPoint, viewPoint, aObstaclesSFCT);
        } finally {
          TLcdLockUtil.readUnlock(model);
        }
      }
    });
  }

  private static void addObstacles(Collection<Object> aObjects, ILcdModelXYZWorldTransformation aM2W, ALspViewXYZWorldTransformation aV2W,
                                   TLcdXYZPoint aWorld, TLcdXYZPoint aView, List<TLspLabelObstacle> aObstaclesSFCT) {
    for (Object object : aObjects) {
      if (object instanceof com.luciad.shape.ILcdPoint) {
        try {
          aM2W.modelPoint2worldSFCT((com.luciad.shape.ILcdPoint) object, aWorld);
          aV2W.worldPoint2ViewSFCT(aWorld, aView);
          aObstaclesSFCT.add(new TLspLabelObstacle(aView.getX() - ICON_SIZE * 0.5, aView.getY() - ICON_SIZE * 0.5, ICON_SIZE, ICON_SIZE, 0.0));
        } catch (TLcdOutOfBoundsException ignored) {
          // not visible
        }
      }
    }
  }

  /** The continuous algorithm needs to be triggered regularly for smooth results. */
  private static void startContinuousPlacement(final ILspView aView, final ILspLayer aTrackLayer) {
    final Timer[] holder = new Timer[1];
    holder[0] = new Timer(50, e -> {
      if (!aView.containsLayer(aTrackLayer)) {
        holder[0].stop();
        return;
      }
      ILspLabelPlacer placer = aView.getLabelPlacer();
      placer.placeLabels();
    });
    holder[0].setRepeats(true);
    holder[0].start();
  }
}
