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
