# 3.12 grouping test, 2026-12-04 (third run 2026-12-09)

Grouped every article section, training section and whole sample of the 2024.0 build `b-f18b8d9f…`
two ways, then picked the groups for five topics. Nothing was re-ingested or re-embedded; pictures are
not stored yet (3.13), so they are not in the test. Held-out clustering and expression-styling material
was left out. No topic-specific rule: the topics only choose which groups to show.

[Groups to review](groups-to-review.md) (second run) · [First run](groups-run-1.md) · Code: `tools/idea-groups/`

| | A: vectors only (RAPTOR-style) | B: vectors + shared API types (GraphRAG-style) |
|---|---|---|
| Units grouped | 2,712 (2,080 article, 422 training, 210 sample) | same |
| Groups | 136 | 100 |
| Median size (largest) | 18 (54) | 15 (150) |
| Groups over 60 members | 0 | 15 |
| Groups of one | 0 | 18 |
| Groups mixing samples with articles or training | 26 | 67 |
| Units in more than one group | 14 | 94 |

## What the groups show

- **A keeps samples apart from the writing.** Sample code vectors are closer to other samples than to the
  articles about them, so most samples land in sample-only groups. Tutorials are grouped by page shape
  ("The full code", "Rivers layer") across topics, for example the labelling tutorial with the styling tutorial.
- **B joins writing and samples.** Shared API types pull a sample in with the articles that link the same
  classes. GXY labelling (B38) holds the GXY labelling guide, the advanced topics, label decluttering and
  the seven GXY labelling samples. Editing (B6) holds the create-and-edit tutorial, the editing guide,
  the training's controller steps and the editing samples.
- **B has some groups that are too big.** Fifteen groups have over 60 members and mix several ideas, for
  example 121 members on all Lightspeed styling, including labelling.
- **Common types are noisy evidence.** `ILcdBounds` and `TLcdLonLatBounds` show up as shared types; they
  are used by under 5% of units, so the filter keeps them.
- **Search finds few units.** 4 to 12 of the first 20 hits per topic were article sections, training
  sections or samples; the rest were API records.

## Second run: B with big groups split (owner chose B, 2026-12-04)

Any community over 40 members is grouped again inside itself, and the bigger one stays as the idea above
it (a start for 3.14). A member alone joins the community it is most tied to. Shared API types are listed
rarest first. Topics now pick groups from the first 50 search hits instead of 20.

| B | First run | Second run |
|---|---|---|
| Groups | 100 | 171 |
| Median size (largest) | 15 (150) | 15 (41) |
| Groups over 40 members | 26 | 1 |
| Groups of one | 18 | 6 |
| Groups mixing samples with articles or training | 67 | 79 |
| Groups split from a bigger one | 0 | 108, under 28 parents |

Good groups in the second run: Lightspeed editing (B173: the editing guide, the editing sample and the
training steps), WMS client (B95), GXY labelling (B122), terrain (B105: visualizing terrain, elevation
colors, terrain queries) and Lightspeed labelling (B54: the labelling guide, its FAQs and the training's
label styler sections).

Still wrong:
- **Tutorials still group by page shape.** B34 holds the "full code" sections of GXY tutorials on painting,
  labelling, WMS and WCS.
- **Samples do not always join their topic.** The Lightspeed label placement sample sits in a styling
  group (B56), not with the labelling guide (B54), which has no sample.
- **The topic picker misses groups.** Most search hits are API records, so B54 and B105 were found by
  looking, not by the picker. This affects only what the review page shows.
- **Some reasons are weak:** a training section about elevation mode is in B56 only because it uses
  `TLspLineStyle`.

## Limits (review, 2026-12-09)

Treat the A-versus-B result as a first look, not a decision. [Review](D:/tmp/branch-review/REVIEW.md)

- A and B differ in group count, group size, membership rule and edge weights at once, and no run
  uses B's graph without the API edges. The mixing difference cannot be put on the shared API types alone.
- B's weighting `vector*4 + min(api,8)/2` is a fixed constant and its effect on mixing was not tested.
- The settings were tuned on the same five topics the groups are shown for, and groups were judged
  by the author from picked examples, not rated blind.
- The table's mixing and multi-group counts come from no committed script.
- The held-out filter is a substring match on `cluster` and `expression`; how many units it dropped is
  not reported.
- `report.py` takes hits from the server's current build without checking it matches the bundle.
- One random seed; group stability was not measured.

## Third run: pictures and stored links (2026-12-09)

Build `b-65e0e2254119…`, the live build with pictures and their descriptions. B only. Nothing was
re-ingested or re-embedded: text vectors come from the bundle, picture vectors from the build's vector cache.

New rules, all from stored structure, none per topic:

- Sections of one article page are tied to each other. Training decks are not: one deck file holds many ideas.
- A section that is mostly code has no vector ties. If its page has other sections, it is tied only to them.
- A section that names a sample's package or file in its text is tied to that sample. A name that fits more
  than 3 samples (a shared helper class) is ignored. 102 sections name a sample.
- API ties between a sample and a section count double.
- A picture does not shape the groups. It joins the groups of the sections and samples that show it, and any
  group that holds at least 35% of its API ties. Its API types are the class names in its description that
  are Javadoc types, plus the type of a Javadoc page that shows it. Names that are not Javadoc types are
  dropped (31 names, for example `TLcyCircleShapeSupplier`).
- The review page uses the default search plus a guides-only search, both pinned to the grouped build.

| B | Second run | Third run |
|---|---|---|
| Units grouped | 2,712 | 2,732 (2,080 article, 442 training, 210 sample) |
| Groups | 171 | 159 |
| Median size (largest) | 15 (41) | 17 (44) |
| Groups over 40 members | 1 | 5 |
| Groups of one | 6 | 4 |
| Groups mixing samples with articles or training | 79 | 82 |
| Units in more than one group | not counted | 86 |
| Groups split from a bigger one | 108, under 28 parents | 94, under 21 parents |
| Most code listings from different pages in one group | not counted | 4 (one tutorial series) |
| Grouped units in the topic hits | 4–12 of 20 | 36–52 of 100 |
| Pictures | none | 1,495 (165 from training decks) |
| Pictures in a group | none | 1,134; the other 361 are shown only in Javadoc pages |
| Groups with a picture | none | 105 |

Counts come from `tools/idea-groups/stats.py`, except the topic hits, which come from the review page.

What changed:

- **Code listings stay with their page.** "The full code" sections now group with their own tutorial
  instead of with other tutorials' code. The most from different pages in one group is 4, all from one
  tutorial series (first application, networking).
- **Samples join through written names.** The line-of-sight sample is in the line-of-sight group because the
  LOS guide names it.
- **Labelling is one idea in two parts.** The Lightspeed labelling guide (B143 in the stats run) and the
  training's label styling sections with the label placement sample (B142) are split from the same parent.
  The labelling guide does not name the sample, so the two are not in one group.
- **Pictures land with their pages.** For example, the line-of-sight group holds 39 pictures: the sample's
  screenshot, the Lucy dialogs and the coverage diagrams.

Still wrong:

- Javadoc-only pictures (361) are in no group. A Javadoc page is not a group member, and their descriptions
  name types that are too common or not used by any member.
- The topic picker still misses groups: "labelling data on the map" shows the GXY labelling group (B118) but
  not the Lightspeed labelling group (B143), because the tutorial set-up sections hold more hits.
- Five groups are over 40 members.
- One random seed; stability is not measured. The settings were checked on the same five topics as before
  plus two new ones (military symbols, line of sight), judged by the author.

The review page quotes picture descriptions, so it is kept in the git-ignored `local/idea-groups/`
(see `local/README.md`), not here.

Run:

```powershell
java -cp "<runtime>/lib/*" tools/idea-groups/DumpVectors.java <bundle>/vector-index local/idea-groups/work
copy <bundle>/catalog.sqlite local/idea-groups/work/
uv run --no-project --python 3.12 --with numpy --with networkx --with scipy python tools/idea-groups/group.py local/idea-groups/work <catalogue.json> <out>/.vectors/<pictures-digest> local/picture-descriptions
python tools/idea-groups/stats.py local/idea-groups/work
python tools/idea-groups/report.py local/idea-groups/work local/idea-groups/groups-to-review.md http://127.0.0.1:8766/mcp <build-id> "<topic>" ...
```

`<catalogue.json>` is `_bmad-output/implementation-artifacts/analysis/lightspeed-2024.0.07-catalogue/catalogue.json`.
The pictures digest is the `.vectors` folder whose `identity.json` says `"kind":"pictures"`.

## Not done

- Owner review of the third run.
- Naming the ideas and checking the links (3.9); closeness alone publishes nothing.

Settings: UMAP to 10 dimensions and a Gaussian mixture with soft membership at 0.2 (A); 10 nearest
neighbours closer than 95% of random pairs (cosine 0.78) plus shared API types weighted by rarity,
Louvain resolution 4 (B), split again at resolution 1 inside any community over 40. Run:

```powershell
java -cp "<runtime>/lib/*" tools/idea-groups/DumpVectors.java <bundle>/vector-index <work>
uv run --no-project --python 3.12 --with numpy --with scikit-learn --with networkx --with scipy --with umap-learn python tools/idea-groups/group.py <work> <catalogue.json>
python tools/idea-groups/report.py <work> <out.md> http://127.0.0.1:8766/mcp "<topic>" ...
```

`<work>` also needs a copy of the bundle's `catalog.sqlite`.
