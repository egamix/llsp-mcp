# Reranker check through the server (Work Item 4.8, 2026-12-11)

Question: with the cross-encoder in the Java server, do the trial's gains hold, and what does it cost per query?
Spec: [4.8](../spec-4-8-rerank-hybrid-hits.md). Offline trial: [reranker-trial.md](reranker-trial.md).

## Setup

- Build `b-9ad17ae0…` (the configured build), read from the configured index root. Nothing of the live server
  (8766) changed: not its process, config, `active.json` or runtime.
- Runtime: the live runtime's commit `402729c` plus the four 4.8 code commits (cherry-picked in a temporary worktree,
  since removed). The current branch head cannot serve this build: `d626184` changed the keyword index format, and
  later commits also change ranking, which would mix with the reranker's effect.
- Two servers from that one runtime: **off** on 8778 (no `rerankModel`) and **on** on 8777 (`rerankModel` =
  `D:/tmp/rerankers/minilm-l6-onnx`, the pinned `onnx/model.onnx` and `tokenizer.json`, SHA-256 checked). The on
  server logged model hash `7fb67248…`. Before the check, off returned the same top 10 as 8766 on all 36 queries.
- Script: `python tools/compare-search/rerank_trial.py servers --off …8778 --on …8777 --rounds 3 --concurrent 4`
  with the 20 committed tasks, the 16 idea questions (package `3f360586…`) and the 130 exact names. Default mode,
  page size 10, the default 5 s time limit. Raw output in `D:/tmp/rerank-check/servers.json` (not committed).
- Machine: 20 logical cores; the reranker uses 8 threads per call, the query embedder 4.
- `OnnxRerankerTest` with the real model passes: related text above unrelated, a 3,000-word passage is cut to fit,
  scores in a batch equal scores alone (padding has no effect), 8 concurrent callers get the same scores.

## Results

| Acceptance | Result | Met |
|---|---|---|
| 20 tasks: none worse, at least 8 better | 9 better, 11 same, 0 worse | yes |
| 130 exact names rank first | 130 of 130 | yes |
| 16 idea questions: no idea found with it off is lost | 1 lost (see below) | **no** |
| Added time per query reported | median 1.36 s, max 1.60 s | reported |

Tasks (relevant hit in top 10 / relevant hits in top 10 / relevant hit first): off 17 / 31 / 8, on 18 / 36 / 12.
The trial's fused order gave 18 / 37 / 12 with 10 better.

| Task | First relevant rank, off → on |
|---|---|
| T01 labelling data | 2 → 1 |
| T03 edit a shape by dragging its points | 7 → 2 |
| T05 draw a distance measuring tool | none → 10 |
| T08 hide a layer until the user zooms in | 1 → 1, relevant hits 1 → 2 |
| T10 UI freezes while a large dataset loads | 6 → 4 |
| T12 stop the camera below the ground | 6 → 1 |
| T13 quickest path through a road network | 9 → 4 |
| T14 how big a polygon is in square metres | 2 → 1 |
| T20 vertical exaggeration of elevation | 3 → 1 |

"Load a GeoJSON file" and "show live moving tracks", which pure reranking lost in the trial, are unchanged.

Ideas (33 wanted): off 10 found, 7 first; on 9 found, 6 first. The lost one is "terrain" (*What can I compute or
show from terrain elevation data in a view?*): the hypsometry explanation moves from rank 10 to 12. On the same query
the hypsometry guide section it explains moves from rank 8 to 1. In "los" the wanted idea stays in the top 10 but is
no longer first.

Time per query (serial, median of 3 rounds): off median 123 ms, max 165 ms; on median 1,478 ms, max 1,691 ms. The
trial measured 1.5 s in PyTorch.

Concurrency (4 clients, 144 requests to the on server): p50 2.4 s, max 3.9 s, no errors. 98 of the 144 returned the
fused order instead of the reranked one: under that load the first batch of 16 pairs took about 2 s, so the second
would have ended in the last second of the 5 s limit, which is kept for page assembly, and was not started (logged
98 times as "Reranking stopped before batch 2 of 2"). Each search succeeded, but which order a client gets depends on
the load.

## Conclusion

- Through the server, reranking improves 9 of the 20 tasks and makes none worse, and exact names are unaffected.
- One acceptance criterion fails: one idea of 10 drops out of the top 10 (10 → 12), while the guide it explains
  rises to first.
- It adds about 1.4 s per query when queries come one at a time. With 4 queries at once most requests run out of time
  for the second batch and fall back to the un-reranked order, so the matrix row "4 clients: same results as serial"
  is not met at this setup.
- The live config is unchanged. Whether to go live, and with what time and concurrency trade-off, is for the owner.
  This is search quality, not coding benefit.

## Faster setups (owner, 2026-12-11)

The owner found +1.4 s per search too slow and allowed the int8 file `onnx/model_quint8_avx2.onnx` and a
`rerankMaxTokens` setting. Same method as above. The runtime is `402729c` plus the five 4.8 code commits, including
`2ddca94` (int8 and token limit). Off is again 8778 on that runtime. Each setup ran on 8777, one after another, on
the i9-12900H (AVX2, no AVX-512). Raw output is in `D:/tmp/rerank-check/servers-<setup>.json`.

| Setup | Better / same / mixed / worse | Tasks: with hit / hits / first (off 17 / 31 / 8) | Ideas found / first (off 10 / 7) | Ideas lost | Exact first | Serial on: median / max | Added: median / max | 4 clients: p50 / max | Fell back (of 144) |
|---|---|---|---|---|---|---|---|---|---|
| fp32/512 (first run) | 9 / 11 / 0 / 0 | 18 / 36 / 12 | 9 / 6 | terrain (hypsometry, 10 → 12) | 130 / 130 | 1,478 / 1,691 ms | 1,362 / 1,595 ms | 2,440 / 3,930 ms | 98 |
| fp32/256 | 10 / 10 / 0 / 0 | 18 / 37 / 12 | 10 / 7 | none | 130 / 130 | 748 / 789 ms | 617 / 679 ms | 1,847 / 2,188 ms | 0 |
| int8/512 | 8 / 11 / 1 / 0 | 17 / 36 / 11 | 9 / 4 | terrain (hypsometry) | 130 / 130 | 1,380 / 1,493 ms | 1,263 / 1,381 ms | 3,336 / 4,019 ms | 37 |
| int8/256 | 10 / 8 / 0 / 2 | 18 / 36 / 12 | 11 / 7 | none | 130 / 130 | 673 / 744 ms | 562 / 621 ms | 1,613 / 1,805 ms | 0 |

Off took a median of 116 to 123 ms per query, with a maximum of 146 to 165 ms, across the runs.

Per task, against off:

- **fp32/256:** the nine gains of the first run hold, with small rank shifts (T03 7 → 3, T05 none → 8, T10 6 → 5,
  T13 9 → 3). It adds T04 (relevant hits 3 → 4).
- **int8/512:** T05 is no longer found, and T04 is mixed (first relevant 1 → 2).
- **int8/256:** two tasks get worse. T06 "load a GeoJSON file" goes 2 → 3, and T19 "cpg file character encoding SHP"
  drops a relevant hit, 3 → 2.

Notes:

- **Tokens matter more than the int8 file.** At 512 tokens the int8 file saves only about 0.1 s per query, and
  under 4 clients it is slower than fp32 at 512 tokens per request (p50 3.3 s). Cutting pairs to 256 tokens halves
  the time for both files.
- **int8 scores depend on the batch.** The int8 file quantizes activations per batch, so a passage's score moves
  with the other passages in its batch. The real-model test measured up to 0.23 at 512 tokens and 0.51 at 128
  tokens. The same search still gives the same order: all rounds matched, and pages are scored in the same batches.
- **Only fp32/256 meets every acceptance criterion:** 10 better, 0 worse, 130 / 130 exact names first, no idea
  lost. It adds 0.62 s median and 0.68 s max per query. With 4 clients, no request fell back and all matched the
  serial results.
- The default stays `rerankMaxTokens: 512` and the live config is unchanged; the owner picks the setup.

