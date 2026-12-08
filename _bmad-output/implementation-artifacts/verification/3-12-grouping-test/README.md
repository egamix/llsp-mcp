# 3.12 grouping test, 2026-12-04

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

## Not done

- Pictures (3.13, 9.4, 4.7).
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
