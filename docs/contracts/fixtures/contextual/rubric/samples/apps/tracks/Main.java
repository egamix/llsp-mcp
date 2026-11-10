package apps.tracks;

import com.luciad.demo.ILspDemoView;
import com.luciad.demo.TLspDemoViewBuilder;
import helpers.ViewSupport;

/** Synthetic sample: shows moving tracks styled by speed. */
public class Main {
  public static void main(String[] args) {
    ILspDemoView view = TLspDemoViewBuilder.newBuilder().buildView();
    ViewSupport.configure(view);
    view.addLayer(TrackStyler.createTrackLayer());
  }
}
