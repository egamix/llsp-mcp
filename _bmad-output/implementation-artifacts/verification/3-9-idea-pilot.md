# 3.9 idea pilot, 2026-12-09

Four ideas from the 3.12 third-run groups were written as cited claims, checked, and approved as
`grounding-check`. The batch also carries the 224 claims of the approved package from 2026-12-04. Both are
live in build `b-981fd07b7e95…` (activated 2026-12-09); the script is `local/analysis/build-live.sh`.

| Claim | Group | Cites | API names |
|---|---|---|---|
| `idea-los-coverage-lightspeed`: Calculate and show a line-of-sight coverage in a Lightspeed view | B0 | `articles/guide/tea/los.html`; Lightspeed line-of-sight sample (`MainPanel`, `LOSLayerFactory`) | 5 exact |
| `idea-gxy-labelling`: Label objects in a GXY layer and declutter the labels | B118 | `articles/guide/gxylabeling/gxylabeling.html`; street labeling sample (`CitiesLayerFactory`) | 5 exact |
| `idea-wms-client-layer`: Show a WMS layer in a Lightspeed view | B89 | WMS visualization tutorial, WMS proxy model guide; WMS client sample | 3 exact |
| `idea-simulator-tracks-gxy`: Replay time-based tracks with TLcdSimulator in a GXY view | B140 | `articles/guide/realtime/dynamic_data.html`; Displaying dynamic data sample | 3 exact |

Check result (`check-analysis --approve-if-grounded` against build `b-65e0e2254119…`):
`claims=228 grounded=228 withheld=0 incomplete=0`, mentions 73 exact, 1 unresolved, 4 incomplete (all in
carried claims). Writer: Claude (claude-opus-5-5) in this session, from the frozen bundle only.

## How

1. `cli prepare-context` froze the installed samples and `local/guides` into
   `local/analysis/context/b4b63ab0…` (2,038 Java, 931 guide, 221 metadata units).
   `articles/userguide/lucy/Lucy_UserGuide.html` (1.3 MB) is over the 1 MB read limit; it is now listed as
   an issue and left out instead of stopping the bundle.
2. The 224 approved claims were carried over. 218 cite unchanged sources; 6 cite the Lightspeed training
   deck, which was converted again on 2026-12-08, and were re-cited by exact text match (one match each).
3. `tools/idea-groups/evidence.py` listed each group member's frozen source and the lines using the group's
   shared API types. The writer read those lines and cited only lines that state the claim.
4. `cli accept-analysis`, then `cli check-analysis --approve-if-grounded`.

Draft, selection, recipe, candidate, grounding report and approval are in `local/analysis/ideas/`
(git-ignored: the claims paraphrase proprietary documentation and a confidential deck).

## Limits

- 25 ideas in three batches, picked from the review topics and from groups that pair a guide with a sample. 134 groups have no claim; many of those mix several topics or have no sample.
- A claim cites the central guide and sample lines, not every group member. Pictures and the other members
  are not linked to the idea yet (3.10).
- Grounded means the cited lines and API names exist. The author checked that each claim matches its lines;
  no one else has.
- The 3.12 groups were not formally accepted by the owner before this pilot; the owner said to continue.

## Found on the way

The live build `b-65e0e2254119…` (activated 2026-12-09) was ingested without `--analysis-package`, so the
224 approved explanations from the previous live build were not served. Build `b-981fd07b7e95…` restores them.

## Live check

The embed added 228 passages; all other text and picture vectors came from the cache (Ollama 0.40.21, same
model digests). The catalog holds 228 `EXPLANATION` records owned by `grounding-check`. On the live server,
each idea is the first search hit for its topic (for example "calculate line of sight coverage Lightspeed"),
and "create and edit shapes in Lightspeed" again returns the earlier explanations first.

## Second batch, 2026-12-09

Seven more ideas, same method, from groups that pair a guide with a sample. Not ingested yet: the live build
still serves the first batch.

| Claim | Group | Cites | API names |
|---|---|---|---|
| `idea-navigation-controls`: Add on-map navigation controls (compass, pan, zoom) to a view | B4 | Lightspeed and GXY navigation controls FAQs, magnetic north how-to; Lightspeed navigation controls sample | 5 exact |
| `idea-vertical-view-gxy`: Show a vertical profile of a selected flight next to a GXY map | B3 | vertical view tutorial; GXY vertical view sample (`MainPanel`, `FlightVVModel`) | 6 exact |
| `idea-undo-gxy`: Add undo and redo for edits in a GXY view | B124 | GXY undo guide; undo sample (`MainPanel`, `UndoableEditor`) | 5 exact |
| `idea-create-controller-lightspeed`: Let users draw new shapes in a Lightspeed layer | B152 | customizing object editing and creation guide; Lightspeed editing sample (`LspCreateAction`) | 4 exact |
| `idea-controller-chaining-lightspeed`: Combine Lightspeed controllers in a chain with event filters | B155 | controller chaining guide; custom controllers sample | 4 exact |
| `idea-balloons-lightspeed`: Show a balloon popup about an object in a Lightspeed view | B6 | balloons how-to; Lightspeed balloon sample and its selection listener | 4 exact |
| `idea-selection-listen-and-set`: React to selection changes and change the selection from code | B153 | selection tutorial; GXY swing table sample (`SelectionMediator`) | 5 exact |

Check result (`check-analysis --approve-if-grounded` against build `b-981fd07b7e95…`):
`claims=235 grounded=235 withheld=0 incomplete=0`, mentions 106 exact, 1 unresolved, 4 incomplete (the same
carried claims as before). Package `00ac7e51…`, approval `local/analysis/ideas/analysis-approval-2.json`.

## Third batch, 2026-12-09

Fourteen more, same method. Not ingested yet.

| Claim | Group | Cites |
|---|---|---|
| `idea-hypsometry-lightspeed` | B1 | hypsometry guide; Lightspeed hypsometry sample |
| `idea-map-scales-lightspeed` | B9 | map scales tutorial, scale range how-to, scale indicator FAQ; Lightspeed sample base class |
| `idea-async-painting-gxy` | B52 | asynchronous painting tutorial and guide; GXY asynchronous painting sample |
| `idea-ogc-filter-query` | B58 | OGC filter tutorial; earthquake filtering sample |
| `idea-military-grid-lightspeed` | B61 | Lightspeed military grid how-to; Lightspeed grid sample (MGRS factory) |
| `idea-radar-video-lightspeed` | B82 | radar video guide; Lightspeed radar video sample |
| `idea-sld-styling-lightspeed` | B91 | Lightspeed SLD tutorial; Lightspeed SLD sample |
| `idea-custom-styler-lightspeed` | B144 | ILspStyler guide; thematic mapping sample (`CountryStyler`) |
| `idea-service-registry-formats` | B146 | services mechanism guide; `OpenSupport`, custom format sample |
| `idea-print-view` | B101 | printing tutorial; GXY printing sample |
| `idea-screen-to-lonlat-lightspeed` | B151 | world position how-to; `MouseReadoutProvider` |
| `idea-position-view-lightspeed` | B151 | view positioning how-to; limit navigation sample |
| `idea-shape-visibility` | B75 | visibility guide; visibility sample (`AbstractVisibilityAction`) |
| `idea-asterix-decode` | B57 | ASTERIX decoding guide; ASTERIX radar video sample |

Check result against build `b-981fd07b7e95…`: `claims=249 grounded=249 withheld=0 incomplete=0`, mentions
172 exact, 1 unresolved, 4 incomplete (the same carried claims). Package `3f360586…`, approval
`local/analysis/ideas/analysis-approval-3.json`. This package contains all 25 ideas and replaces `00ac7e51…`.

## Idea links (3.10), 2026-12-10

Each idea now links to its whole 3.12 group, not only the lines it cites. `tools/idea-groups/idea_links.py` wrote
`local/analysis/ideas/idea-groups.json` from the run 3 groups, `local/analysis/ideas/claim-groups.json` (claim to
group, from the tables above) and the catalog of b-a04c5061. Sample files are linked by their outermost record, not
per method. Ingest with `--analysis-groups` (script `local/analysis/build-live-3-10.sh`, `--reuse` of b-a04c5061,
0 vectors to embed) made build `b-9ad17ae0…`, live since 2026-12-10 00:30.

| Link | Count | Target |
|---|---|---|
| `IDEA_MEMBER` | 707 | 450 guide sections, 257 sample files |
| `IDEA_PICTURE` | 224 | 138 guide sections, the rest API records (Javadoc pictures) |

Checked on the live build with `cli query`: from `idea-gxy-labelling`, `OUT` lists its group sections, samples and
pictures; from a `gxylabeling.html` section, `IN` returns the idea; a search for "label objects in a GXY layer and
declutter the labels" returns the idea first with `IDEA_MEMBER` links among its linked records. Traversal skipped
links that end at a guide section until commit `803f971`.

Limits: the links show grouping, not a checked claim, and the groups were not formally reviewed by the owner.
New ideas need an entry in `claim-groups.json` and a rerun of the tool.


## Idea hierarchy (3.14), 2026-12-10

**What was built.** The 25 ideas were grouped by the similarity of their Ollama EmbeddingGemma 2 vectors
(average link). Claude chose eight topics from that grouping and put them under two broad topics: *work with a map
view* and *work with data*. Claude also wrote seven relations between ideas (six `USED_WITH`, one
`ALTERNATIVE_TO`). Topics and relations are claims in the approved batch (package `58701487`, 266 of 266
claims grounded, approval `analysis-approval-4.json`). Each topic names one or two classes for each idea below it
and cites that idea's lines for them. Ingest stores `IDEA_NARROWER` (topic to child) and `IDEA_RELATED` (idea to
idea, and the relation claim to both ends). Relations between ideas and classes are the existing `EXPLAINS_API`
links. Script: `local/analysis/ideas/topics.py`; build `b-c0eb6cae` (`local/analysis/build-live-3-14.sh`, 5½ min
with 17 new vectors).

**Staleness.** `analysis-status --analysis <package> --groups <idea-groups.json>` lists each idea, topic and
relation as `COVERED` or `STALE`. A topic is stale when anything under it is stale, and a relation when either end
is. This is tested with a changed shared sample file.

**Comparison** (`tools/idea-groups/compare_hierarchy.py`, tasks `tools/idea-groups/hierarchy-tasks.json`, result
`local/analysis/ideas/compare-3-14.json`). Hybrid search, first 10 hits. A = live build b-9ad17ae0 (ideas only),
B = b-c0eb6cae (with topics). On B an idea counts when it is a hit or when a topic hit leads down to it.

| Questions | Ideas wanted | A: found as hits | B: found as hits | B: found through a topic hit |
|---|---|---|---|---|
| 8 broad (for example "real-time data such as radar feeds and moving tracks") | 25 | 2 | 1 | 25 |
| 8 specific (for example "decode an ASTERIX file") | 8 | 8 | 8 | 8 |

For every broad question, the matching topic was in the first 10 hits: at rank 1 for four questions, rank 2 for
one, rank 4 for two and rank 10 for one (painting and printing). On specific questions the idea kept its rank, except for
the SLD question, where the new SLD-or-styler relation claim took rank 1 and the idea moved to rank 2.

**Limits.** Claude wrote both the topics and the broad questions, so their words overlap; questions from other
people are the real test. Only 25 ideas exist; the grouping has to be redone as 3.11 adds ideas. The tools do not
return edge evidence, so an agent finds how two ideas relate by following `IDEA_RELATED` IN to the relation claim.

## Idea batch 4 (3.11), 2026-12-10

Ten more ideas from 3.12 run-3 groups B77 (complex strokes), B78 (icon styles), B142 (Lightspeed labels), B76
(distance over terrain), B22 (AIS styling), B125 (custom touch input), B55 (model change notification), B59
(military symbol properties), B108 (layer trees and order) and B74 (graphical effects). Script
`local/analysis/ideas/ideas4.py`. B55's only sample does not show change notification, so that idea cites the
day-night sample. The ideas were placed under the existing topics, and two relations were added (an icon as a
label; a balloon on a moving object). Package `1c18c134`, 278 of 278 claims grounded, approval
`analysis-approval-5.json`; build `b-d8b04cf4` (`local/analysis/build-live-3-11b4.sh`, 28 new vectors). Not live.

**Checks** (`tools/idea-groups/batch4-tasks.json`, results in `local/analysis/ideas/compare-3-11b4.json`):

- On 10 specific questions, one per new idea, 8 ideas rank first to fourth. The model-change question ("my map
  does not update after I change an object in the model") and the layer question ("group layers and keep raster
  layers below vector layers") do not find their idea in the first 10 hits, but they do find the guide sections the
  ideas are written from (rank 6 each). No search change was made for these two questions.
- On 2 broad questions, the matching topic is at rank 1 or 2 and leads down to all 12 wanted ideas.
- The 3.14 questions rerun on this build: broad questions still reach 25 of 25 ideas through a topic. The first
  placement of the model-change idea, under the data topic, pushed that topic out of the first 10 hits for the data
  question, so the idea was moved under real-time and changing data. On specific questions, the screen-to-world
  idea moved from rank 1 to 2; the others kept their ranks.

35 of 159 groups now have ideas.

## Topic match for explanations, 2026-12-10

Two batch 4 ideas were not in the first 10 hits for their own questions: model changes and layer order.
In keyword search an approved explanation gets a fixed boost when it covers the query's topic. The
old test required half of the query's distinct words to appear exactly. Word forms ("keeps"/"keep",
"changes"/"change") and filler words ("my", "does", "after") kept both ideas below that bar. Vector
search ranked them low as well: the questions describe a symptom, and the ideas describe what to do.

The new test, in `LuceneLexicalIndex.coveringExplanations`, uses a separate stemmed field holding only
explanation text, and the Snowball English stop words. An explanation covers the query when it contains
at least two query words that carry at least half of the query's weight. A word's weight is its rarity
among explanations (BM25 IDF), and words no explanation uses are left out. A Python simulation over the
278 claims and all 48 committed questions chose this over a plain count with stemming: that count gave
the boost to 2.7 times as many explanations, and common words like "layer" and "view" were enough. The
keyword index format changed, so `--reuse` now accepts a source bundle whose keyword index is in an
older format (`BundleRepository.inspectRecords`).

**Checks**, same build `b-d8b04cf4`, old rule against new (results in `local/analysis/ideas/compare-topic-*.json`
and `search-topic-877*.json`):

- Specific idea questions (18): 17 ideas in the first 10 hits, against 16. Model changes is now 2nd and
  layer order 1st. The AIS idea is no longer in the first 10: the question says "AIXM", and the idea says
  "AIS" and has no word for "customize".
- Broad questions (10): ideas found directly in the first 10 hits rose from 3 to 9; the topics still
  rank 1st to 3rd and lead to every wanted idea.
- The 20 committed search tasks (4.3), hybrid: T03 improved (first relevant hit from 7th to 1st), T13
  improved slightly (9th to 8th, 2 relevant hits instead of 1), and T19 has one relevant hit fewer in the
  first 10 (its first is still 1st). The other 17 are unchanged. All 130 exact symbol names still rank first.

## Idea batches 5-7 (3.11), 2026-12-10

Thirty more ideas, ten per batch, written from 3.12 third-run groups with `local/analysis/ideas/ideas5.py`,
`ideas6.py` and `ideas7.py` (groups and recipe in `local/analysis/ideas/recipe-3-14.txt`). Batch 5 covers
models, references and application setup; batch 6 styling, terrain and editing; batch 7 formats, routing,
OGC requests and Lucy. The 65 ideas were reorganised into 15 topics under three broad ones (map views,
styling, data) plus a top-level topic for application basics, and 5 relations were added (18 topics, 14
relations in all). Package `157b868f`: 321 of 321 claims grounded, approved by the grounding check
(`analysis-approval-6.json`). Built in `b-d0dba7b1` (89 new passages embedded, Ollama 0.40.21 as before),
not live.

**Checks**, batch 4 build `b-d8b04cf4` against `b-d0dba7b1` (results in `local/analysis/ideas/compare-3-11b57*.json`
and `search-b57-877*.json`; questions in `tools/idea-groups/batch57-tasks.json`):

- Specific questions for the 30 new ideas: all 30 in the first 10 hits, 25 of them first, the rest 2nd to 5th.
- Broad questions (4, covering 20 new ideas): the matching topic ranks 1st for each and leads to all 20
  ideas; 5 of them are also direct hits.
- Earlier questions (batch 4 and 3.14, 30): unchanged except model changes (2nd to 1st), MGRS (4th to 3rd)
  and one fewer direct styling hit. The data-access topic now leads to 2 of its 3 wanted ideas: the OGC
  filter idea moved to the new OGC standards topic.
- The 20 committed search tasks (4.3), hybrid: T03 and T12 gained a relevant hit (T12 had none), T15 fell
  from 1st to 3rd because the raster styling and plot painting ideas now rank above the density guide. All
  130 exact symbol names still rank first.

65 of 159 groups now have ideas.

## Audit of batches 5-7, 2026-12-10

The grounding check proves that cited lines exist and that named classes appear in them, not that the
text says what the lines say. A separate agent (Claude Sonnet, given only each claim and its cited lines)
checked the 30 new ideas and 5 new relations sentence by sentence: 16 OK, 18 with small issues, 1 error.

- Error: the Lucy customizer idea said all four context objects give access to the model, layer and view.
  The guide says only the first three do; the encoder and style contexts give the encoder and the style.
  It also left out TLcyModelContext. Corrected.
- Small issues corrected (14): details not in the cited lines (a reason for NO_EVENT, "countries" and
  "USA", "azimuths", getCursor, "data viewer", how a decoder service is picked up), "must" or "all" where
  the source says "should" or "some", the animation's alpha curve, the threading conditions, the SLD route
  for color replacement, and "WFS and WCS work the same way".
- Left as they are (4): inferences across cited lines, such as UTM as a grid destination, and two relations
  whose link is shown by code but not stated in prose.
- The agent also noted that the data model tutorial gives Chicago a positive longitude (87.9073); the
  claims do not repeat it.

Package `09c67607`: 321 of 321 claims grounded (`analysis-approval-7.json`), built in `b-ed39913e`, not
live. Against the pre-audit build: the 20 search tasks and 130 exact names are unchanged, three idea ranks
rose (threading now a direct hit for the broad application question, custom styler 8th to 7th, screen
to lon/lat 2nd to 1st), none fell. The earlier 35 ideas have not had this audit.


## Idea batches 8-10 (3.11), 2026-12-10

Thirty more ideas, written from 3.12 third-run groups with `local/analysis/ideas/ideas8.py`, `ideas9.py`
and `ideas10.py` (groups and recipe in `local/analysis/ideas/recipe-3-14.txt`). Batch 8 covers the Lucy
framework (add-ons, action bars, panels and preferences, map managers, formats, editable formats, layer
styles, drawing, workspaces, GXY layer types); batch 9 OGC servers, S-57, S-63, BIM and mesh conversion
to 3D Tiles, KML, ISO metadata, the Tiling Engine and panoramas; batch 10 label placement, GXY snapping,
database performance, DAFIF, the AIS domain model, obfuscation, licensing, graphics driver problems,
OpenStreetMap from PostGIS and text NOTAMs.

This time the separate audit (Claude Sonnet, given each claim and its cited lines) ran before acceptance:
24 OK, 5 small issues, 1 error, all corrected.

- Error: the Lucy style loading sample was said to decode a `.sty` file. It decodes the file set in each
  action's `styleFile` preference (the sample's own configuration names `.sld` files).
- Small issues: the `late` add-on priority was outside the cited lines; Lucy saves with an encoder that
  says it can, not "the first"; a catalogue decoder from `TLcdS57ProductConfiguration` starts with the
  WEAK_REFERENCED policy, not STRONG_REFERENCED; the DAFIF ILS decoder's sub-models differ from the navaid
  decoders'; the reason for overlay labels in the NOTAM sample comes from the labeling guide.
- Citations were widened where a correct name sat just outside the cited lines.

The grounding check then flagged the licensing, obfuscation and graphics driver ideas: a concept claim
must name a class. Each now also cites real API use from its sources (`TLcdCopyright` and
`TLcdLicenseError` from the license error FAQ, the `ILcdGXYPainter` and `ILcdGXYEditor` classes ProGuard
must keep, and `TLspPlatformInfo` from the hardware report sample).

Six topics were added (Lucy framework, servers and pre-processing, charts/KML/metadata, aviation data,
deployment, and a top-level build-and-deploy topic over application basics), three were extended (label
placement, snapping, databases), and three relations were added: 24 topics and 17 relations in all.
Package `81fc8ec6`: 360 of 360 claims grounded (`analysis-approval-8.json`). Built in `b-403aa5e9`
(90 new passages embedded, Ollama 0.40.21 as before), not live.

**Checks**, batches 5-7 build `b-ed39913e` against `b-403aa5e9` (results in
`local/analysis/ideas/compare-3-11b810-*.json` and `search-b810-8774.json`; questions in
`tools/idea-groups/batch810-tasks.json`):

- Specific questions for the 30 new ideas: all 30 in the first 10 hits, 24 of them first. Lowest: GXY
  snapping and database performance at 10th, licensing at 3rd.
- Broad questions: the Lucy topic ranks 1st and leads to all 10 Lucy ideas (3 also direct hits); the
  servers topic ranks 1st and leads to all 6; the deployment question finds the build-and-deploy topic
  5th, which leads to all 3. The special formats question finds the charts topic 1st but not the aviation
  topic, so it reaches 4 of 7 ideas.
- Earlier questions (batches 4-7 and 3.14, 60): every broad question still reaches the same ideas. Some
  ranks fell by one or more places: data models 3rd to 6th, OGC GetMap 1st to 2nd, MGRS 3rd to 4th, screen
  to lon/lat 1st to 2nd, custom styler 7th to 8th. Threading and Lucy data loading are no longer direct
  hits for their broad questions, though their topics still lead to them.
- The 20 committed search tasks (4.3): T08 keyword search puts the OpenStreetMap idea above the scale range
  how-to (1st to 2nd; hybrid unchanged). T12 hybrid lost its only relevant hit
  (`TLspAboveTerrainCameraConstraint3D`, 6th) to `TLcyUserInteractionBlocker`, with no idea in the list,
  so the shift comes from changed keyword statistics. T18 hybrid gained a relevant hit (6 to 7). All 130
  exact symbol names still rank first.

95 of 159 groups now have ideas. The earlier 35 ideas have still not had the audit.

## Idea batches 11-13 (3.11), 2026-12-11

Thirty more ideas, written on 2026-12-10 from 3.12 third-run groups with `local/analysis/ideas/ideas11.py`,
`ideas12.py` and `ideas13.py` (groups and recipe in `local/analysis/ideas/recipe-3-14.txt`). Batch 11 covers
AIS in GXY, MBTiles, S-57 updates, a custom real-time format and ASDI, writing database tables, WMS/WCS
performance, the CSW server, custom topology relations and connection pooling; batch 12 GXY styles and icons,
the first GXY application, Bing Maps, MGCP, IDE setup, logging, .NET, the license server and GXY tooltips;
batch 13 Lucy map components, branding, translation, action bar order, terrain analysis, frontends,
services, progress and undo, printing and table properties.

The separate audit (Claude Sonnet, given each claim and its cited lines) ran before acceptance: no errors,
four small issues, all corrected (line-area relation wording, ASDI history length applies to trajectories
only, how the tooltip controller is installed, Lucy services and `@LcdService`). The connection pooling idea
also cites the PostGIS properties FAQ, and the IDE setup idea the first GXY application tutorial, so that
each concept claim names a class.

One topic was added (customizing Lucy), nine were extended, and three relations were added (ASDI tracks and
the simulator model, Lucy line of sight and Lightspeed line-of-sight properties, the first application and
annotation processing): 25 topics and 20 relations in all. Package `5f81b6a0`: 394 of 394 claims grounded
(`analysis-approval-9.json`). `idea_links.py` rewrote `idea-groups.json` for 125 ideas (3,562 member and
1,139 picture links; the links of the 95 earlier ideas are unchanged). Built in `b-832fc279`
(script `local/analysis/build-live-3-11b1113.sh`, 78 new passages embedded, Ollama 0.40.21 as before), not live.

**Checks**, batches 8-10 build `b-403aa5e9` against `b-832fc279` (results in
`local/analysis/ideas/compare-3-11b1113-*.json` and `search-b1113-8775.json`; questions in
`tools/idea-groups/batch1113-tasks.json`):

- Specific questions for the 30 new ideas: all 30 in the first 10 hits, 24 of them first. Five are 2nd
  (license server, .NET, GXY icons, Lucy translation, Lucy printing) and Lucy line of sight is 4th.
- Broad questions: the Lucy customization topic ranks 1st and leads to all 8 ideas; the data access topic
  ranks 4th and leads to all 4 database ideas; the GXY painting topic ranks 10th and leads to 3 of 4 GXY
  ideas. The development setup question finds no topic in the first 10 (the deployment topic is 28th) and
  reaches only licensing (4th); the license server and IDE setup ideas are 11th and 12th.
- Earlier questions (batches 4-10 and 3.14, 96): every broad question still reaches the same ideas. GXY
  snapping rose from 10th to 3rd, data models from 6th to 5th and the application basics question's direct
  hit from 6th to 5th; GXY vector styling fell from 1st to 2nd and the styling direct hit from 8th to 9th.
  Database performance fell from 10th to 11th behind the extended data access topic (6th), which leads to it.
- Reference systems ("convert a lon lat point to UTM grid coordinates") fell from 5th to 36th, and no topic
  in the first 10 leads to it. The claim and its record are unchanged. It lost the keyword topic boost
  (`LuceneLexicalIndex.coveringExplanations`): it had 9.97 of the 9.96 weight needed; twelve new
  explanations use "point", so the word weighs less and it now has 10.05 of 10.09. "lon" and "lat" carry a
  quarter of the weight each because only two explanations use them; this idea says "longitude" and
  "latitude". A hard cutoff at half the weight can drop an idea when unrelated explanations are added.
- The 20 committed search tasks (4.3): hybrid is unchanged except T19 (2 to 3 relevant hits). Keyword only:
  T04 1st to 3rd, T06 6th to 7th, T05 gained a relevant hit (6th) and T19 two more. All 130 exact symbol
  names still rank first.

119 of 159 groups now have ideas. The earlier 35 ideas have still not had the audit.

## Graded topic boost, 2026-12-11

The keyword topic boost gave an explanation the full bonus at half of the question's word weight and none
just below it (above). `LuceneLexicalIndex.topicBonusShare` now grades it: no bonus up to 40% of the weight,
then rising to the full bonus at 50%. Explanations at or above half get the same bonus as before; the
two-word minimum is unchanged. The rule runs at query time, so the same build `b-832fc279` was served with
the old code and the new (results in `local/analysis/ideas/compare-graded-*.json` and `search-graded-8776.json`).

- Idea questions (130, all batches): 117 unchanged, none lost an idea. Direct hits 126 to 133, ideas reached
  with topics 198 to 203, first places 86 to 87. Reference systems is 5th again; the batch 4 AIS idea, out
  of the first 10 since the topic match change, is 3rd; the development setup question now reaches all 4
  ideas (1 before); serving and pre-processing, deployment and load-and-save questions gained
  direct hits, and a raster styling idea rose 6th to 3rd. Small drops: one GXY application idea 7th to 10th (another is now 3rd), one overlay idea 2nd
  to 3rd, the application basics idea 5th to 6th (another is now 5th).
- The 20 committed search tasks (4.3): hybrid unchanged on all 20. Keyword only: T04 gained a relevant hit;
  T06 ("load a GeoJSON file") lost its only one (7th). Three more explanations now get part of the bonus for
  "load" and "file" without "geojson", which carries most of the weight; five such explanations already ranked
  above it with the old rule. All 130 exact symbol names still rank first.
