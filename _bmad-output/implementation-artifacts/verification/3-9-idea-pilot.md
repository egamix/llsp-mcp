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

- Four ideas, picked from the review topics. 155 groups have no claim.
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
