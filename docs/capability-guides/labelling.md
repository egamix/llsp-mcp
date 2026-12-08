# Labelling in a Lightspeed view (LuciadLightspeed 2024.0.07)

Status: draft, not approved, not published to the index.

Built from 8 articles, about 30 sample files and the API reference. Statements with
no source after them are marked **Inference**.

How to read the sources:

- `LL#x` is the main labelling article, `docs/articles/guide/vectorpainting/labeling/lightspeedlabeling.html#x`.
- `S/` is `samples/src/samples/`. The number after the colon is the line.
- `API Type#member` is the API reference in `docs/reference/LuciadLightspeed`.
- Other articles are given by path under `docs/articles/`.

## 1. The model

Four parts, each with one job:

| Part | Job | Class |
|---|---|---|
| Styler | Which labels an object has, what they look like, which algorithm, group and priority they use | `ALspLabelStyler`, `TLspLabelStyler` |
| Painter | Draws the label | `TLspLabelPainter` |
| Placer | One per view. Decides where labels go and which are dropped, across all layers | `TLspLabelPlacer` |
| Locations | Stores where each label is and whether it is visible | `ALspLabelLocations` |

Sources: LL#labeling_introducion, LL#lspplacinglabels, LL#lsplabellocations.

Three consequences that explain most surprises:

- The placer works in the background, so visibility is not updated on every
  paint (LL#lspplacinglabels, API TLspLabelPlacer).
- Decluttering is per group, not per layer. Labels from different layers compete
  with each other if they share a group (LL#lightspeed_label_decluttering).
- A label is identified by layer, paint representation, domain object and
  sublabel ID. Two labels with the same four values are one label
  (faq/labels/onlyonelabel.html#_why_does_this_happen).

## 2. Choose an approach

| You need | Use | Source |
|---|---|---|
| One property as text, same for every object | `labelStyles(...)` with `TLspDataObjectLabelTextProviderStyle` and `TLspTextStyle` | LL#painting_labels, LL#lightspeed_label_content |
| The same, plus a group, priority or algorithm | `TLspLabelStyler.newBuilder()` | S/lightspeed/plots/MainPanel.java:149 |
| Different labels per object | Subclass `ALspLabelStyler` | LL#customizing_labels |
| Text computed in code | Subclass `ALspLabelTextProviderStyle` | S/realtime/lightspeed/tracksimulator/TrackLayerFactory.java:105 |
| Icon as label | `TLspIconStyle` in the label styler | LL#lightspeed_label_imagelabels |
| Swing component as label | `ALspSwingLabelStyler` | LL#lightspeed_label_swing_component_labels |
| User edits values inside the label | `ALspInteractiveLabelProvider` with `TLspInteractiveLabelsController` | LL#section_lightspeed_interactive_editable_labels |
| User drags the label | `labelEditable(true)` | LL#section_lightspeed_moving_labels |
| Several labels on one object | `label(id)` per label | LL#lightspeed_label_multiplelabels |
| One label attached to another | `anchorLabel(id)` | LL#lightspeed_label_styleddependency |

Choose the placement algorithm by geometry and motion:

| Data | Algorithm | Source |
|---|---|---|
| Any, default | Leave it out. The geometry decides | API ALspLabelStyleCollector#algorithm |
| Points | `TLspLabelingAlgorithm` with `TLspLabelLocationProvider` | LL#lightspeed_label_styledpositioning |
| Lines, straight label | `TLspOnPathLabelingAlgorithm` | LL#lsplabelalgorithms |
| Lines, text follows the bends | `TLspCurvedPathLabelingAlgorithm` | LL#section_lightspeed_label_curved |
| Areas, label kept in the visible part | `TLspInPathLabelingAlgorithm` | API TLspInPathLabelingAlgorithm |
| Areas, cheaper, label may leave the view | `TLspFixedInPathLabelLocationProvider` | API TLspInPathLabelingAlgorithm |
| Moving objects | `TLspContinuousLabelingAlgorithm` (needs the Real-time Engine) | guide/realtime/label_decluttering.html |
| A mix in one layer | Pass an `ILspLabelingAlgorithmProvider` to `algorithm(...)` | S/realtime/lightspeed/clusterLabeling/TrackLayerFactory.java:144 |

`TLspInPathLabelingAlgorithm` does not support holes (API TLspInPathLabelingAlgorithm).

Choose the group:

| Group | Use for |
|---|---|
| `DEFAULT_DECLUTTER_GROUP` | Everything, unless you choose otherwise |
| `DEFAULT_REALTIME_GROUP` | Moving data, so it does not push static labels around |
| `DEFAULT_NO_DECLUTTER_GROUP` | Labels that must always show, even when they overlap |
| `DEFAULT_GRID_GROUP` | Grid labels |

Source: LL#lightspeed_label_decluttering.

## 3. Static labels

Text from a property, different in the selected state, capitals placed first:

```java
import java.awt.Color;
import java.util.Collection;

import com.luciad.datamodel.ILcdDataObject;
import com.luciad.model.ILcdModel;
import com.luciad.view.lightspeed.TLspContext;
import com.luciad.view.lightspeed.label.algorithm.ILspLabelingAlgorithm;
import com.luciad.view.lightspeed.label.algorithm.TLspLabelLocationProvider;
import com.luciad.view.lightspeed.label.algorithm.TLspLabelLocationProvider.Location;
import com.luciad.view.lightspeed.label.algorithm.discrete.TLspLabelingAlgorithm;
import com.luciad.view.lightspeed.layer.ILspLayer;
import com.luciad.view.lightspeed.layer.TLspPaintState;
import com.luciad.view.lightspeed.layer.shape.TLspShapeLayerBuilder;
import com.luciad.view.lightspeed.painter.label.style.TLspDataObjectLabelTextProviderStyle;
import com.luciad.view.lightspeed.style.ALspStyle;
import com.luciad.view.lightspeed.style.TLspPinLineStyle;
import com.luciad.view.lightspeed.style.TLspTextStyle;
import com.luciad.view.lightspeed.style.styler.ALspLabelStyleCollector;
import com.luciad.view.lightspeed.style.styler.ALspLabelStyler;

class StaticLabels {
  static ILspLayer createLayer(ILcdModel aModel) {
    TLspTextStyle text = TLspTextStyle.newBuilder().textColor(Color.WHITE).haloColor(Color.BLACK).build();
    TLspTextStyle selected = text.asBuilder().textColor(Color.RED).build();
    // One algorithm for both paint states, so a label keeps its place when selected.
    ILspLabelingAlgorithm algorithm =
        new TLspLabelingAlgorithm(new TLspLabelLocationProvider(10, Location.EAST, Location.NORTH, Location.SOUTH));
    return TLspShapeLayerBuilder.newBuilder()
        .model(aModel)
        .selectable(true)
        .labelStyler(TLspPaintState.REGULAR, new CityStyler(algorithm, text))
        .labelStyler(TLspPaintState.SELECTED, new CityStyler(algorithm, selected))
        .build();
  }

  private static class CityStyler extends ALspLabelStyler {
    // Create these once. style(...) is called often.
    private final ILspLabelingAlgorithm fAlgorithm;
    private final ALspStyle fName = TLspDataObjectLabelTextProviderStyle.newBuilder().expressions("CITY").build();
    private final ALspStyle fPin = TLspPinLineStyle.newBuilder().build();
    private final TLspTextStyle fText;

    CityStyler(ILspLabelingAlgorithm aAlgorithm, TLspTextStyle aText) {
      fAlgorithm = aAlgorithm;
      fText = aText;
    }

    @Override
    public void style(Collection<?> aObjects, ALspLabelStyleCollector aCollector, TLspContext aContext) {
      for (Object city : aObjects) {
        boolean capital = Boolean.TRUE.equals(((ILcdDataObject) city).getValue("CAPITAL"));
        aCollector.object(city)
            .label("name")
            .algorithm(fAlgorithm)
            .priority(capital ? 10 : 20)
            .styles(fName, fText, fPin)
            .submit();
      }
    }
  }
}
```

`CITY` and `CAPITAL` stand for your own properties. The shape follows
S/lightspeed/labels/placement/CitiesLayerFactory.java:148, with the priority idea
from LL#lsplabelpriorities.

## 4. Labels on moving objects

```java
import java.awt.Point;

import com.luciad.model.ILcdModel;
import com.luciad.realtime.lightspeed.labeling.TLspContinuousLabelingAlgorithm;
import com.luciad.util.TLcdInterval;
import com.luciad.view.lightspeed.label.TLspLabelPlacer;
import com.luciad.view.lightspeed.layer.ILspLayer;
import com.luciad.view.lightspeed.layer.TLspPaintState;
import com.luciad.view.lightspeed.layer.shape.TLspShapeLayerBuilder;
import com.luciad.view.lightspeed.painter.label.TLspLabelPainter;
import com.luciad.view.lightspeed.style.TLspPinLineStyle;
import com.luciad.view.lightspeed.style.TLspTextStyle;
import com.luciad.view.lightspeed.style.styler.TLspLabelStyler;

class TrackLabels {
  static ILspLayer createLayer(ILcdModel aTracks) {
    TLspContinuousLabelingAlgorithm algorithm = new TLspContinuousLabelingAlgorithm();
    algorithm.setReuseLocationsScaleRatioInterval(new TLcdInterval(0, Double.MAX_VALUE));
    algorithm.setClampOnScreenEdges(false);
    algorithm.setMinDistance(10);
    algorithm.setMaxDistance(50);
    algorithm.setPadding(2);
    algorithm.setDesiredRelativeLocation(new Point(0, -15));
    // No setMaxCoverage: the default never drops a label.

    TLspLabelStyler styler = TLspLabelStyler.newBuilder()
        .algorithm(algorithm)
        .group(TLspLabelPlacer.DEFAULT_REALTIME_GROUP)
        .styles(TLspTextStyle.newBuilder().build(), TLspPinLineStyle.newBuilder().build())
        .build();

    TLspLabelPainter painter = new TLspLabelPainter();
    painter.setDefaultOpacityFadeDuration(0);

    return TLspShapeLayerBuilder.newBuilder()
        .model(aTracks)
        .selectable(true)
        .layerType(ILspLayer.LayerType.REALTIME)
        .culling(false)
        .labelPainter(painter)
        .labelStyler(TLspPaintState.REGULAR, styler)
        .labelEditable(true)
        .build();
  }
}
```

What each choice is for:

- `DEFAULT_REALTIME_GROUP`: the article, the track simulator, the ASTERIX display
  and the plots sample all use it
  (guide/realtime/label_decluttering.html,
  S/realtime/lightspeed/tracksimulator/TrackLayerFactory.java:124,
  S/decoder/asterix/lightspeed/trackdisplay/ASTERIXTrackLabelStyler.java:132,
  S/lightspeed/plots/MainPanel.java:152).
- `setReuseLocationsScaleRatioInterval(0, MAX)`: keeps the label offset after any
  zoom. Every continuous-labelling sample sets it. One says why: without it,
  attached labels can get a random offset after zooming
  (S/realtime/lightspeed/offsetIcon/OffsetIconLayerFactory.java:153).
- `LayerType.REALTIME` and `culling(false)`: the article and the track simulator set both
  (guide/realtime/label_decluttering.html, S/realtime/lightspeed/tracksimulator/TrackLayerFactory.java:158).
- Fading off: the ASTERIX display does this
  (S/decoder/asterix/lightspeed/trackdisplay/ASTERIXTrackLayerFactory.java:105).
  The default fade is 500 ms (API TLspLabelPainter#setDefaultOpacityFadeDuration).

The algorithm only runs when labels are placed, so it must be triggered regularly
for smooth movement, for example by the simulator or a timer (API
TLspContinuousLabelingAlgorithm). In code that is
`view.getLabelPlacer().placeLabels()`. See conflict 2 in section 7.

**No Real-time Engine licence:** use `TLspLabelingAlgorithm` in the realtime
group, as the ASTERIX display and plots samples do. The track simulator looks the
continuous algorithm up as a service and falls back to the default if it is absent
(S/realtime/lightspeed/tracksimulator/TrackLayerFactory.java:127).

## 5. Patterns that repeat across samples

**Parent and child labels.** Three samples do the same thing: an icon label is the
parent, a text label is the child through `anchorLabel`, both have a pin, and the
user can drag either one.
S/lightspeed/labels/placement/CitiesLayerFactory.java:152,
S/realtime/lightspeed/offsetIcon/OffsetIconLayerFactory.java:198,
S/realtime/lightspeed/clusterLabeling/TrackLayerFactory.java:146.
Two variations matter:

- The offset-icon sample uses `anchorLabel` together with a master-slave dependency
  provider on the continuous algorithm
  (S/realtime/lightspeed/offsetIcon/OffsetIconLayerFactory.java:159). The cluster sample
  does not (S/realtime/lightspeed/clusterLabeling/AnimatedDeclutterLabelingAlgorithmProvider.java:190).
  No source says when it is required.
- If icon and text live in different paint representations, use the two-argument
  `anchorLabel(representation, id)`. This lets the user hide the text and keep the
  icon (S/realtime/lightspeed/clusterLabeling/TrackLayerFactory.java:95 and :148).

**Repeat every setting for every label.** `submit()` clears the collector's state:
algorithm, group and priority set before one `submit()` do not carry over to the next
label (checked with `labelling-test/Probe.java` against the 2024.0.07 jars: the first
submit has the group, the next two have none). Write the full chain each time:

```java
collector.object(o).label("icon").algorithm(algorithm).group(GROUP).priority(0).styles(icon).submit();
collector.object(o).label("block").anchorLabel("icon").algorithm(algorithm).group(GROUP).priority(1).styles(block).submit();
collector.object(o).label("comment").anchorLabel("block").algorithm(algorithm).group(GROUP).priority(2).styles(comment).submit();
```

**Icons that must not overlap are labels, not bodies.** The offset-icon and cluster
samples paint the object's icon with a label painter, only because labels are
decluttered and bodies are not. The reason is stated in
S/realtime/lightspeed/clusterLabeling/TrackLayerFactory.java:95.
This changes the icon's behaviour: it is hidden with the labels outside
`labelMapScaleRange`, the algorithm may move it, and the user can drag it unless an edit
filter stops that. If the icon must stay on the object's position and only needs to be
kept clear of labels, paint it as a body and add an `ILspLabelObstacleProvider` to the
labels' group instead (see Obstacles in section 6). Inference from the two samples; no
source states the rule.

**A styler for each paint state.** Samples with editable labels set REGULAR,
SELECTED and EDITED (for example
S/lightspeed/labels/placement/StatesLayerFactory.java:83). If you leave them out,
SELECTED uses a modified REGULAR, and EDITED uses SELECTED (LL#customizing_labels).

**Draggable labels have a pin.** The samples above with draggable labels all use
`TLspPinLineStyle`. The rivers sample adds it only after the
user has dragged the label off its path, by checking the stored location type
(S/lightspeed/labels/placement/RiversLayerFactory.java:229).

**Show labels only when zoomed in.** Dense layers set `labelMapScaleRange`, from
1:15,000,000 for tracks to 1:10,000 for plots
(S/decoder/asterix/lightspeed/radarvideo/tracks/TrackLayerFactory.java:106,
S/lightspeed/clustering/ClusterLayerFactory.java:76,
S/lightspeed/plots/MainPanel.java:141).

**Priority from the data.** The time axis gives the coarser time unit the better
priority (S/lightspeed/timeview/styling/TimeAxisLabelStyler.java:82). The HANA
sample subtracts the affected count from a base value
(S/hana/lightspeed/styling/StatisticsLabelStyler.java:80).

**Wrap a styler to filter objects.** The clustering samples wrap the label styler so
that clusters get no object label
(S/lightspeed/clustering/ClusterIgnoringLabelStylerWrapper.java:55). A wrapper must
forward style change events from the wrapped styler
(S/lightspeed/common/LabelStylerWrapper.java:44).

## 6. How the parts interact

**Priority and forced placement.** 0 is the highest priority, negative values are
not allowed (API ILspLabelPriorityProvider#getPriority), and the default is
`Integer.MAX_VALUE`, the lowest (API ALspLabelStyleCollector#priority).
`setForcedPlacementThresholdPriority(p)` always places labels whose priority value
is `p` or less (API TLspLabelingAlgorithm#setForcedPlacementThresholdPriority).
**Inference** from these two: a threshold of `Integer.MAX_VALUE` forces every label,
including those with no priority set. That is how the ASTERIX display keeps all its
labels (S/decoder/asterix/lightspeed/trackdisplay/ASTERIXTrackLabelStyler.java:73).

**Three ways to keep labels, with different results:**

| Way | Avoids overlap when it can? | Can it still drop labels? | Source |
|---|---|---|---|
| `DEFAULT_NO_DECLUTTER_GROUP` | No | Not for overlap | LL#lightspeed_label_decluttering |
| Forced placement threshold | Yes, then overlaps | Not those at or under the threshold | API TLspLabelingAlgorithm#setForcedPlacementThresholdPriority |
| Continuous algorithm | Yes, by moving labels | Only if max coverage is set | API TLspContinuousLabelingAlgorithm#setMaxCoverage |

No sample uses `DEFAULT_NO_DECLUTTER_GROUP`. Samples that must show every label use
forced placement or the continuous algorithm.

**Labels leaving the view.** A pin disappears with its label. To keep it, stop the
view edge from counting as a conflict:
S/lightspeed/labels/util/KeepLabelsAlgorithmWrapper.java:53 shows how, although no
sample uses that class. The ASTERIX display uses forced placement instead, and also
raises `objectViewMargin` so objects just outside the view are still painted
(S/decoder/asterix/lightspeed/trackdisplay/ASTERIXTrackLayerFactory.java:119).

**Dragging and the algorithm.** The label editor marks an edited label as sticky by
default, and placers must leave sticky labels alone (API TLspLabelEditor#setStickyOnEdit,
API ALspLabelLocation#isSticky). To limit how far a user can drag, correct the
stored location before each render
(S/lightspeed/labels/util/ClampEditedLabelsUtil.java:108). To stop a label moving
while the user tries to grab it, StickyLabelsController freezes the label under the
mouse and releases it when the view moves
(S/lightspeed/common/controller/StickyLabelsController.java:178).

**Dropping a child with its parent.** `anchorLabel` only sets the position. If the
parent should also take the child with it, wrap the algorithm in
`TLspDependentLabelsRemovalWrapper` (API TLspDependentLabelsRemovalWrapper). No
article or sample shows this.

**Obstacles.** Attach an `ILspLabelObstacleProvider` to a group. You must also remove
it yourself (LL#lightspeed_label_obstacleproviders). Both samples create a
`TLspLabelPlacer`, add the provider, then set it on the view
(S/realtime/lightspeed/clusterLabeling/MainPanel.java:69,
S/decoder/asterix/lightspeed/trackdisplay/MainPanel.java:163). The provider is called
from a background thread: use thread-safe collections and take a read lock on the
model
(S/decoder/asterix/lightspeed/trackdisplay/ASTERIXTrackLabelObstacleProvider.java:57 and :74).
The article does not mention this.

**Interactive labels.** Parts that must all be present:

1. One `ALspInteractiveLabelProvider`, shared by the styler and the controller
   (API TLspInteractiveLabelsController).
2. `ALspSwingLabelStyler` with the three-argument constructor. Otherwise the label is
   painted twice (API ALspSwingLabelStyler).
3. Controller order: edit, interactive labels, select, navigate
   (S/lightspeed/labels/interactive/MainPanel.java:81; the reason is in API
   TLspInteractiveLabelsController).
4. Priority 0 for the label being edited, so that it is not dropped
   (S/lightspeed/labels/interactive/InteractiveLabelLayerFactory.java:173).
5. `getComponentStyle` can return null on the first call. Skip the label then. A style
   change event follows
   (S/lightspeed/labels/interactive/InteractiveLabelLayerFactory.java:169).
6. Override `shouldInvalidateLabel`, so a track that moves does not redraw a label
   whose text is unchanged (API ALspSwingLabelStyler#shouldInvalidateLabel,
   S/decoder/asterix/lightspeed/trackdisplay/ASTERIXTrackLabelStyler.java:163).
7. If content can change while the label is open, override `updateInteractiveLabel`
   (S/decoder/asterix/lightspeed/trackdisplay/ASTERIXTrackInteractiveLabelProvider.java:116).

Interactive labels work only in AWT views (API TLspInteractiveLabelsController).

## 7. Where the sources conflict or are wrong

1. **`setProvideInteractiveLabelOnMouseOver`.** LL#_activating_interactive_labels says
   `TLspInteractiveLabelsController` has it. It does not in 2024.0.07. Only the GXY
   controller has it. The Lightspeed class has `setActivateOnObjectHover` and
   `setSelectObjectDuringInteraction`. Checked in the SDK jars.
2. **Triggering placement.** The example in API TLspContinuousLabelingAlgorithm calls
   `getLabelPlacer().invalidate("refresh")` and `placeLabels(view)`. `ILspLabelPlacer`
   has neither. Use `placeLabels()`. Checked in the SDK jars.
3. **Does the continuous algorithm drop labels?** The article says each label is visible
   at all times, and the API notes say it never drops labels. But `setMaxCoverage` starts
   dropping them, and the article's own example sets it to 0.30. Leave it unset if every
   label must show (API TLspContinuousLabelingAlgorithm#setMaxCoverage).
4. **Labels on polyline points.** The first listing in
   howto/labels/addlabelstopolylinepoints.html#_how_to_do_it is introduced as the label
   styler, but it is the body styler that draws circles. The label styler is
   `PolylineLabelStyler`, in #code.
5. **Priority provider example.** LL#lsplabelpriorities uses `aDomainObject`, which is not a
   parameter of `getPriority`. Use `aLabelID.getDomainObject()`.
6. **Two scale units.** The realtime article uses `labelScaleRange` (pixels per metre), and
   most samples use `labelMapScaleRange` (map scale such as 1:15,000,000). Both are valid;
   the numbers are not interchangeable (API TLspShapeLayerBuilder#labelScaleRange,
   API TLspShapeLayerBuilder#labelMapScaleRange).

## 8. Symptom, cause, fix

| Symptom | Cause | Fix | Source |
|---|---|---|---|
| No labels | The styler returns no style for the object | Submit at least one, such as `TLspTextStyle` | LL#customizing_labels |
| No label for one object | The text provider returned null or an empty array | Return text | API ALspLabelTextProviderStyle#getText |
| Nothing from `style(...)` takes effect | `submit()` missing | Call it for each chain | API ALspLabelStyleCollector#submit |
| Second and later labels of an object ignore the algorithm, group or priority | `submit()` cleared them | Repeat them in every chain | labelling-test/Probe.java |
| Track icon disappears when zoomed out, or moves off the track | Icon painted as a label | Paint it as a body with an obstacle provider | Section 5 |
| Only one of several labels shows | Same sublabel ID | `label("start")`, `label("end")` | faq/labels/onlyonelabel.html#_how_can_you_fix_it |
| Flicker, memory growth | Sublabel ID changes between calls, or has no `equals`/`hashCode`, or holds a domain object | Use a String, Integer or enum | faq/labels/onlyonelabel.html#_what_makes_up_a_good_sub_label_id |
| Text does not update | Painter was not told | `elementChanged` if the data changed, `fireStyleChangeEvent` if the style changed | LL#_changing_text_label_content |
| Icon does not update | Old and new icon are equal | Make them unequal | LL#_changing_icon_based_label_content |
| Labels slow | Image redrawn on each style change | Change only `TLspLabelOpacityStyle` for effects; fire events only for affected objects | API TLspLabelPainter |
| Low-priority labels missing | Dropped by the group | Priority, another group, or forced placement | LL#lsplabelpriorities |
| Static labels jump when tracks move | Tracks are in the default group | `DEFAULT_REALTIME_GROUP` | LL#lightspeed_label_decluttering |
| Labels covered by transparent shapes in 3D | Labels are painted in the opaque phase | `setOverlayLabels(true)` | LL#section_lightspeed_label_3d, S/decoder/aixm51/lightspeed/AIXM51LayerFactory.java:96 |
| Labels missing behind hills in 3D | Anchor hidden by terrain | `setUseTerrainForCulling(false)` | API TLspLabelPainter#setUseTerrainForCulling |
| Clicking a label selects the object | Default behaviour | Override `selectWhat` | faq/controllers/label_selection.html, API TLspSelectController#selectWhat |
| Labels fade | 500 ms default | `setDefaultOpacityFadeDuration(0)` on a painter passed to `labelPainter` | howto/labels/disablelabelfading.html |
| Anchor point in the wrong place | Geometry given in the wrong reference | Give it in the model reference | LL#lightspeed_label_styledanchor |

## 9. Performance

- Create algorithms and styles once and reuse them. `locations(...)` is the same as
  creating a new `TLspLabelingAlgorithm` and `TLspLabelLocationProvider`
  (API ALspLabelStyleCollector#locations), so it creates both for each object inside a loop.
- If objects need different algorithms, pass one `ILspLabelingAlgorithmProvider` instead of
  looping over objects (API ALspLabelStyleCollector#algorithm).
- Give a custom text provider `equals` and `hashCode`, as
  S/lightspeed/labels/util/FixedTextProviderStyle.java:54 and
  S/hana/lightspeed/styling/StatisticsLabelStyler.java:105 do. Label images are redrawn when
  style or text differ (API TLspLabelPainter).
- `TLspLabelingAlgorithm#setQuality` and `#setMaxPlacementsPerLabel` trade label count for
  speed (API TLspLabelingAlgorithm). No sample uses them.
- The placement samples set `synchronizePainters(false)`
  (S/lightspeed/labels/placement/CitiesLayerFactory.java:100). Labels may then lag bodies,
  for less memory and latency (API TLspShapeLayerBuilder#synchronizePainters).

## 10. What the sources do not say

- How many labels each algorithm can handle. There are no numbers anywhere.
- Good values for min distance, max distance and max coverage. Samples reuse one set.
- How to test placement, apart from `TLspLabelPlacer#isFinished`.
- How to save positions the user dragged labels to. No sample does it.
- Any sample for `addPlacementGroup`, `TLspInPathLabelingAlgorithm`,
  `DEFAULT_NO_DECLUTTER_GROUP` or `TLspDependentLabelsRemovalWrapper`.

## 11. Not covered

GXY labels (guide/gxylabeling/gxylabeling.html), Lucy label placement
(guide/lucy/gxymap/label_placement.html) and SLD label boxes
(faq/ogc/label_with_box.html). GXY uses different classes; the recipes above do not apply.
