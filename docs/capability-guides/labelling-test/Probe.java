import com.luciad.view.lightspeed.style.styler.*; import com.luciad.view.lightspeed.style.*; import com.luciad.view.lightspeed.label.algorithm.*; import com.luciad.view.lightspeed.label.algorithm.discrete.*; import com.luciad.view.lightspeed.label.*;
import java.util.*;
public class Probe extends ALspLabelStyleCollector {
  Probe(Collection<?> c){super((Collection)c);}
  protected void submitImpl(){ System.out.println("labels="+getLabels()+" group="+getGroup()+" algorithm="+(getAlgorithmProvider()!=null)+" anchor="+getAnchorLabel()+" all="+isAllLabels()); }
  public static void main(String[] a){
    Object o="track"; List<Object> l=Arrays.asList(o); Probe p=new Probe(l);
    p.object(o).algorithm(new TLspLabelingAlgorithm()).group("REALTIME_X").priority(0);
    p.label("icon").styles(TLspTextStyle.newBuilder().build()).submit();
    p.object(o).label("block").anchorLabel("icon").styles(TLspTextStyle.newBuilder().build()).submit();
    p.object(o).label("comment").anchorLabel("block").styles(TLspTextStyle.newBuilder().build()).submit();
  }
}
