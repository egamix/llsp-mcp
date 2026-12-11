# Reranker trial (2026-12-11)

Question: does a cross-encoder that re-scores the top hybrid hits find the expected sources more often?
Background and model choice: [MinerU research](../../planning-artifacts/research-mineru-projects-2026-12-11.md#reranker-candidates-and-published-scores-2026-12-11).

## Method

- Offline against the live server (8766, build `b-9ad17ae0…`), read-only. Nothing in the server changed.
- Script: `tools/compare-search/rerank_trial.py` (collect → score → report). Raw files are in
  `D:/tmp/rerank-trial` and are not committed, because the candidate file holds SDK documentation text.
- For each query: the first 50 HYBRID hits (their top 10 equals the normal page of 10; checked on all 20
  tasks). For each hit, the text of its matched section is fetched with `get_record` and cut into passages as
  `EmbeddingText` does (2,000 characters, `title: … | text: …`). The passage that contains the hit's snippet
  is scored; otherwise the best of the section's first three.
- Models (PyTorch on CPU, 8 threads, 512 tokens per pair):
  `cross-encoder/ms-marco-MiniLM-L6-v2` (23M) and `Alibaba-NLP/gte-reranker-modernbert-base` (149M).
- Orders compared on the first 10 hits:
  - **current**: the server's order.
  - **rerank**: the top 30 sorted by the model score.
  - **fused**: the top 30 sorted by `1/(60 + current rank) + 1/(60 + model rank)`, the same RRF rule the server
    already uses for keyword and vector lists.
  Exact-symbol hits (`matchedBy` COORDINATE) stay first in every order, so the 130 exact-name checks are
  unaffected by design.
- Queries: the 20 committed tasks (4.3, judged by their expected paths, same verdict rule as
  `compare_search.py`) and the 16 idea questions in `tools/idea-groups/hierarchy-tasks.json` (the live build
  has 25 ideas and no topics; an idea counts when it is a hit in the first 10).

## Results

20 tasks, verdict against the current order:

| | Better | Same | Mixed | Worse | Tasks with a relevant hit | Relevant hits in top 10 | Relevant hit first | Time per query (median / max) |
|---|---|---|---|---|---|---|---|---|
| current | | | | | 17 | 31 | 8 | |
| MiniLM rerank | 10 | 6 | 1 | 3 | 17 | 38 | 11 | 1.5 s / 2.0 s |
| **MiniLM fused** | **10** | **10** | **0** | **0** | **18** | **37** | **12** | 1.5 s / 2.0 s |
| gte rerank | 11 | 6 | 0 | 3 | 17 | 38 | 11 | 13.4 s / 55.7 s |
| gte fused | 10 | 7 | 1 | 2 | 19 | 37 | 11 | 13.4 s / 55.7 s |

Idea questions (33 wanted ideas): current 10 found, 7 first. MiniLM fused 11 found, 7 first. gte fused 10, 7.

MiniLM fused with a smaller window: top 20 gives 8 better, 12 same, 0 worse; top 10 gives 6 better, 14 same.

Examples (MiniLM fused, first relevant rank, current → fused): "labelling data" 2 → 1; "stop the user from
moving the camera below the terrain" 6 → 1; "compute how big a polygon is in square metres" 2 → 1;
"vertical exaggeration of elevation" 3 → 1; "draw a distance measuring tool" none → 10. Pure rerank loses
"load a GeoJSON file" (2 → none) and "show live moving tracks" (1 → 4); fusion keeps both.

## Conclusion

- **MiniLM, fused with the current order over the top 30, improved 10 of 20 tasks and made none worse.**
  It slightly helps idea questions (10 → 11 found). This is search quality, not coding benefit.
- Pure rerank gains as much but loses tasks; fusion is the safe form.
- gte is no better and about 9 times slower on CPU. Dropped.
- Limits: 20 tasks plus 16 idea questions, one build, one run. Time was measured in Python with PyTorch, not in
  the Java server.
- Next step if adopted: run MiniLM in the server (ONNX Runtime + the DJL tokenizer, as for query embeddings),
  fused over the top 30, exact-symbol hits pinned. Then repeat this check through the server and measure time
  per query there. 1.5 s per query is the number to beat.
