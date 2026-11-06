package apps.routes;

import com.luciad.demo.ILspDemoLayer;
import com.luciad.demo.TLspDemoLayerBuilder;
import com.luciad.demo.TLspDemoLineStyle;

/** Creates the editable route layer. */
public class RouteLayerFactory {
  public ILspDemoLayer createLayer() {
    TLspDemoLineStyle style = TLspDemoLineStyle.newBuilder().width(2).build();
    return TLspDemoLayerBuilder.newBuilder()
        .bodyStyles(style)
        .bodyEditable(true)
        .build();
  }
}
