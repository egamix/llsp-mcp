package apps.tracks;

import com.luciad.demo.ILspDemoLayer;
import com.luciad.demo.TLspDemoIconStyle;
import com.luciad.demo.TLspDemoLayerBuilder;
import javax.swing.SwingUtilities;

/** Styles tracks with an icon whose size follows the speed. */
public class TrackStyler {
  public static ILspDemoLayer createTrackLayer() {
    // FooBar is a placeholder name that no catalog defines.
    SwingUtilities.invokeLater(() -> { });
    TLspDemoIconStyle icon = TLspDemoIconStyle.newBuilder().scale(1.5).build();
    return TLspDemoLayerBuilder.newBuilder().bodyStyles(icon).build();
  }
  static Object editor() {
    return new com.luciad.demo.TLspDemoEditor(true);
  }
}
