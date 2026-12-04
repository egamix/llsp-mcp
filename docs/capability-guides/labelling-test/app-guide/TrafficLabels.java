import java.awt.Color;
import java.awt.Font;
import java.awt.Point;
import java.util.Collection;
import java.util.List;

import com.luciad.datamodel.ILcdDataObject;
import com.luciad.gui.ILcdIcon;
import com.luciad.gui.TLcdSymbol;
import com.luciad.model.ILcdModel;
import com.luciad.realtime.lightspeed.labeling.TLspContinuousLabelingAlgorithm;
import com.luciad.util.TLcdInterval;
import com.luciad.view.TLcdMapScale;
import com.luciad.view.lightspeed.ILspAWTView;
import com.luciad.view.lightspeed.TLspContext;
import com.luciad.view.lightspeed.editor.label.TLspLabelEditor;
import com.luciad.view.lightspeed.label.TLspLabelPlacer;
import com.luciad.view.lightspeed.label.algorithm.ILspLabelDependencyProvider;
import com.luciad.view.lightspeed.label.algorithm.ILspLabelingAlgorithm;
import com.luciad.view.lightspeed.label.algorithm.TLspLabelLocationProvider;
import com.luciad.view.lightspeed.label.algorithm.TLspLabelLocationProvider.Location;
import com.luciad.view.lightspeed.label.algorithm.discrete.TLspLabelingAlgorithm;
import com.luciad.view.lightspeed.layer.ILspLayer;
import com.luciad.view.lightspeed.layer.TLspPaintState;
import com.luciad.view.lightspeed.layer.shape.TLspShapeLayerBuilder;
import com.luciad.view.lightspeed.painter.label.TLspLabelID;
import com.luciad.view.lightspeed.painter.label.TLspLabelPainter;
import com.luciad.view.lightspeed.painter.label.style.TLspDataObjectLabelTextProviderStyle;
import com.luciad.view.lightspeed.style.ALspStyle;
import com.luciad.view.lightspeed.style.TLspFillStyle;
import com.luciad.view.lightspeed.style.TLspIconStyle;
import com.luciad.view.lightspeed.style.TLspLineStyle;
import com.luciad.view.lightspeed.style.TLspPinLineStyle;
import com.luciad.view.lightspeed.style.TLspTextStyle;
import com.luciad.view.lightspeed.style.styler.ALspLabelStyleCollector;
import com.luciad.view.lightspeed.style.styler.ALspLabelStyler;

public class TrafficLabels {

  private static final String ICON = "icon";
  private static final String BLOCK = "block";
  private static final String COMMENT = "comment";

  public static void install(ILspAWTView aView, ILcdModel aAirports, ILcdModel aTracks, ILcdModel aAirspaces) {
    aView.addLayer(createAirspaceLayer(aAirspaces));
    aView.addLayer(createAirportLayer(aAirports));
    aView.addLayer(createTrackLayer(aTracks));
  }

  // ---------------------------------------------------------------- airspaces

  private static ILspLayer createAirspaceLayer(ILcdModel aModel) {
    TLspFillStyle fill = TLspFillStyle.newBuilder().color(new Color(200, 60, 60, 70)).build();
    TLspLineStyle line = TLspLineStyle.newBuilder().color(new Color(200, 60, 60, 200)).build();
    return TLspShapeLayerBuilder.newBuilder()
                                .model(aModel)
                                .bodyStyler(TLspPaintState.REGULAR, new com.luciad.view.lightspeed.style.styler.TLspStyler(fill, line))
                                .build();
  }

  // ----------------------------------------------------------------- airports

  private static ILspLayer createAirportLayer(ILcdModel aModel) {
    TLspTextStyle text = TLspTextStyle.newBuilder().textColor(Color.WHITE).haloColor(Color.BLACK).build();
    TLspIconStyle icon = TLspIconStyle.newBuilder()
                                      .icon(new TLcdSymbol(TLcdSymbol.FILLED_CIRCLE, 8, Color.BLACK, Color.WHITE))
                                      .build();
    return TLspShapeLayerBuilder.newBuilder()
                                .model(aModel)
                                .bodyStyler(TLspPaintState.REGULAR, icon)
                                .labelStyler(TLspPaintState.REGULAR, new AirportStyler(text))
                                .build();
  }

  /** Default decluttering group, no forced placement: labels never overlap, busiest airports win. */
  private static class AirportStyler extends ALspLabelStyler {
    private final ILspLabelingAlgorithm fAlgorithm =
        new TLspLabelingAlgorithm(new TLspLabelLocationProvider(8, Location.EAST, Location.WEST, Location.NORTH, Location.SOUTH));
    private final ALspStyle fName = TLspDataObjectLabelTextProviderStyle.newBuilder().expressions("NAME").build();
    private final TLspTextStyle fText;

    AirportStyler(TLspTextStyle aText) {
      fText = aText;
    }

    @Override
    public void style(Collection<?> aObjects, ALspLabelStyleCollector aCollector, TLspContext aContext) {
      for (Object airport : aObjects) {
        Object traffic = ((ILcdDataObject) airport).getValue("TRAFFIC");
        int movements = traffic instanceof Number ? ((Number) traffic).intValue() : 0;
        // 0 is the highest priority, so more traffic gives a smaller number.
        int priority = Math.max(0, Integer.MAX_VALUE - Math.max(0, movements));
        aCollector.object(airport)
                  .label("name")
                  .algorithm(fAlgorithm)
                  .group(TLspLabelPlacer.DEFAULT_DECLUTTER_GROUP)
                  .priority(priority)
                  .styles(fName, fText)
                  .submit();
      }
    }
  }

  // ------------------------------------------------------------------- tracks

  private static ILspLayer createTrackLayer(ILcdModel aModel) {
    TLspContinuousLabelingAlgorithm algorithm = createAlgorithm();

    Font blockFont = Font.decode("Dialog-PLAIN-12");
    Font commentFont = Font.decode("Dialog-PLAIN-9");
    TLspTextStyle regularBlock = TLspTextStyle.newBuilder().font(blockFont).textColor(Color.WHITE).haloColor(Color.BLACK).build();
    TLspTextStyle selectedBlock = regularBlock.asBuilder().textColor(Color.RED).build();
    TLspTextStyle regularComment = TLspTextStyle.newBuilder().font(commentFont).textColor(Color.LIGHT_GRAY).haloColor(Color.BLACK).build();
    TLspTextStyle selectedComment = regularComment.asBuilder().textColor(Color.RED).build();

    TrackStyler regular = new TrackStyler(algorithm, Color.WHITE, regularBlock, regularComment);
    TrackStyler selected = new TrackStyler(algorithm, Color.RED, selectedBlock, selectedComment);

    TLspLabelPainter painter = new TLspLabelPainter();
    painter.setDefaultOpacityFadeDuration(0);   // no fading
    painter.setOverlayLabels(true);             // readable in front of transparent shapes in 3D

    TLspLabelEditor editor = new TLspLabelEditor();
    editor.setStickyOnEdit(true);

    return TLspShapeLayerBuilder.newBuilder()
                                .model(aModel)
                                .layerType(ILspLayer.LayerType.REALTIME)
                                .culling(false)
                                .selectable(true)
                                .labelPainter(painter)
                                .labelStyler(TLspPaintState.REGULAR, regular)
                                .labelStyler(TLspPaintState.SELECTED, selected)
                                .labelStyler(TLspPaintState.EDITED, selected)
                                .labelEditable(true)
                                .labelEditor(editor)
                                .labelMapScaleRange(TLcdMapScale.createScaleRange(new TLcdMapScale(1d / 5_000_000), TLcdMapScale.MAX_ZOOMED_IN))
                                .build();
  }

  private static TLspContinuousLabelingAlgorithm createAlgorithm() {
    TLspContinuousLabelingAlgorithm algorithm = new TLspContinuousLabelingAlgorithm() {
      @Override
      protected void retrieveDesiredLocation(TLspLabelID aLabel, TLspPaintState aPaintState, TLspContext aContext, Point aRelativeLocationSFCT) {
        Object id = aLabel.getSubLabelID();
        if (ICON.equals(id)) {
          aRelativeLocationSFCT.setLocation(0, 0);
        } else if (BLOCK.equals(id)) {
          aRelativeLocationSFCT.setLocation(40, -25);
        } else {
          // comment: just below the data block it is attached to
          aRelativeLocationSFCT.setLocation(0, 20);
        }
      }
    };
    // Keep the relative offset after zooming.
    algorithm.setReuseLocationsScaleRatioInterval(new TLcdInterval(0.0, Double.MAX_VALUE));
    algorithm.setClampOnScreenEdges(false);
    algorithm.setPadding(2);
    algorithm.setMinDistance(0);
    algorithm.setMaxDistance(80);
    // No setMaxCoverage: the default never drops a label.

    algorithm.setMasterSlaveDependencyProvider(new ILspLabelDependencyProvider() {
      @Override
      public void getDependingLabels(TLspLabelID aLabel, TLspPaintState aPaintState, TLspContext aContext, List<TLspLabelID> aDependingIdentifiersSFCT) {
        Object id = aLabel.getSubLabelID();
        if (BLOCK.equals(id)) {
          aDependingIdentifiersSFCT.add(sibling(aLabel, ICON));
        } else if (COMMENT.equals(id)) {
          aDependingIdentifiersSFCT.add(sibling(aLabel, BLOCK));
        }
      }
    });
    return algorithm;
  }

  private static TLspLabelID sibling(TLspLabelID aLabel, String aSubLabelID) {
    return new TLspLabelID(aLabel.getLayer(), aLabel.getPaintRepresentation(), aLabel.getDomainObject(), aSubLabelID);
  }

  private static class TrackStyler extends ALspLabelStyler {
    private final ILspLabelingAlgorithm fAlgorithm;
    private final ALspStyle[] fIconStyles;
    private final ALspStyle[] fBlockStyles;
    private final ALspStyle[] fCommentStyles;

    TrackStyler(ILspLabelingAlgorithm aAlgorithm, Color aIconColor, TLspTextStyle aBlockText, TLspTextStyle aCommentText) {
      fAlgorithm = aAlgorithm;
      ILcdIcon circle = new TLcdSymbol(TLcdSymbol.FILLED_CIRCLE, 8, Color.BLACK, aIconColor);
      fIconStyles = new ALspStyle[]{TLspIconStyle.newBuilder().icon(circle).build()};
      ALspStyle blockContent = TLspDataObjectLabelTextProviderStyle.newBuilder().expressions("CALLSIGN", "ALTITUDE").build();
      fBlockStyles = new ALspStyle[]{blockContent, aBlockText, TLspPinLineStyle.newBuilder().color(aIconColor).build()};
      ALspStyle commentContent = TLspDataObjectLabelTextProviderStyle.newBuilder().expressions("COMMENT").build();
      fCommentStyles = new ALspStyle[]{commentContent, aCommentText, TLspPinLineStyle.newBuilder().color(aIconColor).build()};
    }

    @Override
    public void style(Collection<?> aObjects, ALspLabelStyleCollector aCollector, TLspContext aContext) {
      for (Object track : aObjects) {
        aCollector.object(track).algorithm(fAlgorithm).group(TLspLabelPlacer.DEFAULT_REALTIME_GROUP).priority(0);
        aCollector.label(ICON).styles(fIconStyles).submit();
        aCollector.object(track).label(BLOCK).anchorLabel(ICON).styles(fBlockStyles).submit();
        Object comment = ((ILcdDataObject) track).getValue("COMMENT");
        if (comment != null && !comment.toString().isEmpty()) {
          aCollector.object(track).label(COMMENT).anchorLabel(BLOCK).styles(fCommentStyles).submit();
        }
      }
    }
  }
}
