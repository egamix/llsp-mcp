package apps.routes;

import com.luciad.demo.ILspDemoView;
import com.luciad.demo.TLspDemoViewBuilder;
import helpers.ViewSupport;

/** Synthetic sample: shows an editable route layer on a demo view. */
public class Main {
  public static void main(String[] args) {
    ILspDemoView view = TLspDemoViewBuilder.newBuilder().buildView();
    ViewSupport.configure(view);
    view.addLayer(new RouteLayerFactory().createLayer());
  }
}
