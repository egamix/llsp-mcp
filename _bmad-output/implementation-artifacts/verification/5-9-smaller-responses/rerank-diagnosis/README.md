# Reranker diagnosis after part E missed its target (Work Item 5.9, 2026-12-16)

**Question (owner).** Part E moved 1 of the 5 buried everyday-word answers up (needs 3). Would a better reranker, more
text per passage, or part E combined with either, move them?

**Setup.** A second container from the live image (`luciad-mcp-gpu:live`, build b-032ba5ca, GPU) on port 8767, one
configuration at a time (`run_all.sh`). Rerankers: today's MiniLM-L6 (22M), `mixedbread-ai/mxbai-rerank-xsmall-v1`
(~70M) and `Alibaba-NLP/gte-reranker-modernbert-base` (149M), all Apache 2.0, each from its own ready ONNX file in
`build/`. Tokens per pair 256 or 512. Code "today" is the image; "E" mounts the jars of commit `5344c46` (part E only)
over the image's `lib/`. `diag_run.py`: the 20 everyday queries of part E (answers from `../part-e/everyday-base.json`),
the 20 search tasks (`4-3-search-comparison-tasks.json`), and time per query (40 queries x 3, one client).
`MiniLM-256 today` reproduces the live ranks exactly (30, 8, 33, 10, 18).

| Configuration | Buried answer ranks (q1, q2, q4, q8, q19) | Task hits in top 10 | Mean first relevant | Median ms | p95 ms |
|---|---|---:|---:|---:|---:|
| Reranker off (fused only) | 29, 10, 33, 10, 15 | 33 | 4.15 | 86 | 105 |
| **MiniLM-256 (live)** | 30, 8, 33, 10, 18 | 41 | 3.05 | 150 | 179 |
| MiniLM-512 | 29, 7, 33, 10, 18 | 39 | 3.05 | 303 | 394 |
| mxbai-256 | 30, 17, 33, 5, 18 | 41 | 3.05 | 256 | 280 |
| mxbai-512 | 30, 16, 33, 6, 18 | 39 | 3.05 | 501 | 552 |
| gte-256 | 29, 20, 33, 14, 17 | 42 | 3.55 | 474 | 514 |
| gte-512 | 30, 9, 33, 10, 17 | 43 | 3.40 | 897 | 942 |
| MiniLM-256 + E | 30, 8, 20, 10, 18 | 41 | 3.05 | 178 | 209 |
| MiniLM-512 + E | 29, 7, 19, 10, 18 | 39 | 3.05 | 239 | 282 |
| mxbai-512 + E | 30, 16, 11, 6, 18 | 38 | 3.05 | 506 | 596 |
| gte-256 + E | 29, 20, 25, 14, 17 | 42 | 3.55 | 478 | 558 |
| gte-512 + E | 30, 9, 26, 10, 17 | 43 | 3.40 | 907 | 1,108 |

No reranking stopped on the time limit in any run.

**What the model alone thinks** (`pure_rank.py`, gte, 512 tokens, the fused top 30 plus the answer, scored in torch):
the answers rank 25, 12, 30, 19 and 20 by model score alone. The order rule does not hold them back; the model does not
rate them highest either. Its own top picks are often plausible answers: for "draw lines of latitude and longitude over
the map" `TLcyDynamicLonLatGridLayer` (the target answer is `samples/gxy/grid/MainPanel.java`); for "Lucy add-on add a
layer to the Lightspeed map component" `TLcyLspGridAddOn`.

**Findings.**
1. No configuration meets part E's target (3 of 5 up, none down more than 2). The best, mxbai-512 + E, lifts q4
   (33 to 11) and q8 (10 to 6) but drops q2 (8 to 16).
2. A bigger reranker does not pay: gte-512 finds 2 more relevant task hits (43 against 41) but its first relevant hit
   comes later (3.40 against 3.05), at 6 times the time.
3. 512 tokens instead of 256 does not help any model on the task set (39 against 41 for MiniLM and mxbai).
4. Part E does one thing: it lifts the one answer fused below 30 (q4: 33 to 19-26, 11 with mxbai). On the task set it
   changes nothing; on GPU it adds 28 ms to the median and 30 ms to p95 with MiniLM.
5. The reranker itself is worth keeping: 33 relevant task hits without it, 41 with MiniLM.
6. The target set measures one record per query, chosen from the Haiku report's keyword list. Several queries have
   other plausible answers that every model ranks above it. The set needs relevance judged over each query's top 10,
   with every acceptable record, before it can decide reranking changes.

Raw results: `results/*.json` (and server logs), `results/pure-gte-512.json`.

## Re-judged everyday queries (2026-12-16, owner: "re-judge, then decide")

The 5-answer target measured one record per query. Instead, every record in any run's top 10 was judged: 314 query and
record pairs over the 20 queries (`judging/pool.py`; shuffled, no rank or run label). Rules written before judging
(`judging/judging-guide.md`): 2 directly answers, 1 useful but partial (also: the right mechanism without Lucy for a
query naming Lucy), 0 not useful. Two independent Sonnet judges graded every pair from the record's text only. Two of
the four halves were sent back once (stock reasons, one judge read only 400 characters) and redone pair by pair.
Agreement: 80.6% exact, quadratic-weighted kappa 0.82. Final grade: the shared grade, or the lower one when they differ
by 1; no pair differed by 2. Grades: 40 at 2, 82 at 1, 192 at 0. Queries 2, 6, 12 and 20 have no record at 2 in any
run's top 10. Of the old answers, q2's and q8's are graded 1; q1's, q4's and q19's are in no run's top 10.

`judging/score.py`, means over the 20 queries; differences by paired bootstrap over queries (10,000 resamples, 95%):

| Run | nDCG@10 | Grade >= 1 in top 10 | Grade 2 in top 10 | 1 / rank of first grade 2 |
|---|---:|---:|---:|---:|
| mxbai-512 + E | 0.564 | 4.40 | 1.55 | 0.404 |
| mxbai-512 | 0.563 | 4.35 | 1.55 | 0.405 |
| gte-512 | 0.554 | 4.55 | 1.70 | 0.358 |
| MiniLM-512 | 0.549 | 4.00 | 1.45 | 0.379 |
| MiniLM-512 + E | 0.545 | 4.00 | 1.40 | 0.379 |
| gte-512 + E | 0.543 | 4.50 | 1.60 | 0.352 |
| **MiniLM-256 (live)** | 0.540 | 4.00 | 1.40 | 0.353 |
| MiniLM-256 + E | 0.539 | 4.05 | 1.40 | 0.353 |
| mxbai-256 | 0.528 | 4.20 | 1.55 | 0.310 |
| gte-256 | 0.512 | 4.45 | 1.45 | 0.323 |
| gte-256 + E | 0.508 | 4.40 | 1.45 | 0.323 |
| Reranker off | 0.470 | 4.00 | 1.20 | 0.309 |

- **Part E against no E**, nDCG@10: MiniLM-256 -0.000 [-0.007, +0.006]; MiniLM-512 -0.004 [-0.012, 0]; mxbai-512
  +0.000 [-0.005, +0.006]; gte-256 -0.004 [-0.011, 0]; gte-512 -0.012 [-0.024, 0] (0 queries better, 3 worse). With
  every reranker, E changes judged relevance by at most about 0.01, and never for the better.
- **Rerankers against the live one**, nDCG@10: mxbai-512 +0.023 [-0.055, +0.102], gte-512 +0.014 [-0.096, +0.126],
  MiniLM-512 +0.009 [-0.044, +0.057]. No interval excludes 0; on 20 queries none is shown to be better, at 3 to 6
  times the time.
- **Reranker off against the live one**: -0.070 [-0.141, +0.003], 5 queries better and 14 worse. The reranker earns
  its place.

**Conclusion.** Part E shows no benefit on judged relevance with any reranker and costs time at the 95th percentile.
A bigger reranker or 512 tokens is not shown to help on this set. The 314 judged pairs are kept (`judging/`); they are
a start on the judged set the parked "fusion weighted by measured reliability" idea needs.
