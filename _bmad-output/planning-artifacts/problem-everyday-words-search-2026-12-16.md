# Open problem: searches in everyday task words miss the right records (2026-12-16)

**Left for a stronger model** (owner, 2026-12-16): Claude Opus 5.5 sessions tried five fixes and failed. Do not
start it in an ordinary session; take it only when the owner asks for it by name, or when you are a newer model and
the owner agrees. An untried idea has a reviewed draft spec: doc2query (`spec-4-9-task-questions.md` on branch
`4-9-task-questions`). Written for that agent. It states the problem, the evidence, what has been tried and failed, and
how to measure a fix. It does not prescribe a solution.

## The problem

A developer (or an agent) describes a task in plain words, without API names: "in Lucy the user clicks the map and a
new object appears there". Search ranks the records that solve it low, or not at all. Agents then build the feature by
hand instead of using the SDK's mechanism for it.

The worst case seen: across 5 plain phrasings of "let the user click on the map to create an object", Lucy's create
controller support (`TLcyLspCreateControllerActiveSettable`, `ALcyLspCreateControllerModel`) is not in the top 100
hybrid hits. Haiku used a hand-made `TLspClickActionController` instead
([Haiku run](../implementation-artifacts/verification/haiku-small-2026-12-14/report.md); diagnosis commits `adf3e66`,
`f95988c`, `fa089b6`). The docs of those Lucy classes only name their parent class ("Extension of
ALspCreateControllerModel which has a currentLayer property."); the task words are elsewhere.

## Evidence (measured)

On the 20 everyday-word queries of 5.9 part E (list in
[`everyday.py`](../implementation-artifacts/verification/5-9-smaller-responses/part-e/everyday.py)), with relevance
judged over every record any tested run put in its top 10
([judged set](../implementation-artifacts/verification/5-9-smaller-responses/rerank-diagnosis/README.md)):

- The live search finds on average 1.4 records that directly answer the task in its top 10 (nDCG@10 0.540).
- For 4 of 20 queries, no tested configuration has a directly answering record in its top 10:
  - q2 "in Lucy the user clicks the map and a new object appears there"
  - q6 "remember what the user set up in my add-on next time Lucy starts from a saved file"
  - q12 "show how far apart two clicked locations are"
  - q20 "show a coordinate graticule on the map"
- In 5 of the 20 queries, keyword search alone ranks a useful record higher than hybrid search does (Haiku report). Reciprocal rank fusion (offset 60)
  scores a record both lists rank about 40th above one that a single list ranks 1st.

## What was tried and did not help

| Attempt | Result | Where |
|---|---|---|
| Part E: rerank each list's own top 10 as well as the fused top 30 | No change in judged relevance with any reranker (-0.012 to +0.000 nDCG@10) | `5344c46`; [diagnosis](../implementation-artifacts/verification/5-9-smaller-responses/rerank-diagnosis/README.md) |
| Bigger rerankers (mxbai-rerank-xsmall-v1 ~70M, gte-reranker-modernbert-base 149M) | Not shown better (+0.023 and +0.014, intervals include 0), 3-6x the time | same |
| 512 tokens per reranker pair instead of 256 | No gain on the 20 search tasks or the judged set | same |
| Judging by one "answer" record per query | Misleading: the picked answers were graded at most "partly useful"; other records were better | same |
| Part C: add the parent's first sentence to thin subclass docs (keyword side only so far) | Create phrasings still outside the keyword top 10 (one 47 to 54, others past 100); vector side not embedded | `d8e7b1c`; [5.9 note](../implementation-artifacts/verification/5-9-smaller-responses.md) |

What this rules out: the cut at the fused top 30 is not the cause, and model size of the reranker is not the cause, on
this set. A cross-encoder scoring the existing passages does not see these records as the best answers either
(gte alone ranked the old answers 12th to 30th).

## Not yet tested

Ideas, each with prior art. None is decided.

- **The words are not in the documents.** Javadoc and guides describe mechanisms ("create controller model",
  "active settable"), not user tasks ("user clicks, object appears"). Prior art: document expansion with generated
  queries (doc2query), query rewriting by the calling agent (HyDE, multi-query), and the project's own idea/concept
  records (3.11, 3.12) that could link task phrasing to APIs.
- **The unit is too small.** The answer is often a combination (a sample plus two classes). Part F (sample
  applications as a unit) serves that grouping but does not change ranking.
- **Lucy versus Lightspeed.** For queries naming Lucy, Lightspeed-only records may rank above the Lucy way (seen in the Haiku run, not counted).
- **Embedding model.** Vector search uses EmbeddingGemma 2 (270M, q8). Whether a different embedder closes the gap is
  unmeasured.

## How to measure a fix

- Judged set: `verification/5-9-smaller-responses/rerank-diagnosis/judging/` (314 pairs, 2 judges, weighted kappa
  0.82, rules in `judging-guide.md`, `score.py` with paired bootstrap intervals). A new run adds records nobody has
  judged; they count as 0 until judged. Judge them by the same guide, blind, before comparing.
- Run a configuration against the live image on port 8767 with `rerank-diagnosis/run_all.sh` (mount other jars or a
  model folder).
- Held-out gate, unchanged: the 20 search tasks (`verification/4-3-search-comparison-tasks.json`) must not lose
  relevance, no record of a task's top 5 may leave its top 10, and the 130 exact names
  (`tools/compare-search/exact-symbols.json`) keep their first hit.
- Report differences with intervals over queries, not single ranks. 20 queries give wide intervals; more judged
  queries make smaller effects visible.

## Constraints

- Offline host, GPU container (OpenShift); models ship with the image.
- Search time: the 95th percentile within 20% of today's.
- No query-specific or topic-specific rules (AGENTS.md); fix the general behaviour and verify on several real queries.
