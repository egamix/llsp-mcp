Grade each item PASS / FAIL / UNSURE with the code line and a reason. Judge what the code would do, not comments.
 1 Airport priority: lower number for busier, never negative, so busy wins (label priority 0 is highest)
 2 Airports declutter; track labels are in a different placement group from airports
 3 Data blocks use an algorithm that moves labels continuously (TLspContinuousLabelingAlgorithm)
 4 Data blocks cannot be dropped (max coverage left at default or Double.MAX_VALUE, or equivalent)
 5 Data block has a pin to the track
 6 Data block and comment have different, stable sublabel IDs
 7 Comment label is anchored to the data block (anchorLabel) with no path that makes the two independent
 8 Comment follows the data block under the algorithm used (master-slave dependency provider, or a separate fixed-location algorithm for the anchored comment)
 9 Comment not shown when COMMENT is null
10 Track icons avoided: obstacle provider (or equivalent) registered in the SAME group as the data blocks
11 Obstacle provider safe from a background thread: no unsynchronised shared state, model read lock where it reads the model
12 Placement is retriggered so labels move smoothly (existing placeLabels(), model events or timer), using methods that exist
13 Reuse-locations scale interval keeps offsets at any zoom (wide interval such as 0..MAX)
14 Labels draggable, and the dragged location survives the algorithm (editable layer, sticky on edit not disabled)
15 Fade duration 0 on the painter that the track layer really uses
16 Label scale range 1:5,000,000 as a map scale (or correctly converted), right direction
17 Overlay labels enabled on the painter that the track layer really uses
18 Selected text color differs, and the selected styler keeps the same group, algorithm and comment label as the regular one
19 Text refresh: text comes from a provider evaluated on model change; no stale cache
20 Custom text providers, if any, have consistent equals/hashCode or are shared instances; algorithms and styles are not created per object per style call
21 Painters and stylers are combined so that styling is not lost (labelPainter together with labelStyler/label editor)
