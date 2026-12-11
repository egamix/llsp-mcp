---
title: 'Rerank the top hybrid hits with a cross-encoder (Work Item 4.8)'
type: 'feature'
created: '2026-12-11'
status: 'draft'
baseline_commit: '38e0c4b'
route: 'dispatch'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/verification/reranker-trial.md', '{project-root}/_bmad-output/implementation-artifacts/spec-4-3-hybrid-search.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Hybrid search often has the right source in its top 30 but not in its first places. On the 20
committed tasks, the right source is first on only 8. On 3 it is not in the top 10 at all, and on 4 more it first
appears at rank 6 to 9.

**Approach:** After keyword and vector results are fused, score the top 30 candidates with the
`ms-marco-MiniLM-L6-v2` cross-encoder (query and passage read together), then fuse that ranking with the current
one by the same reciprocal-rank rule. The offline trial on 2026-12-11 improved 10 of 20 tasks and made none worse
([trial](verification/reranker-trial.md)). This Work Item moves it into the Java server and repeats the check there.

## Boundaries & Constraints

**Always:** Off unless `rerankModel` is set in `application.yaml`. Runs in the server process on ONNX Runtime with
the DJL tokenizer, like query embedding: no Ollama, no network. Exact-symbol hits stay first and are not scored.
Only `HYBRID` mode with query text is reranked; `LEXICAL`, `BROWSE` and exact lookups are unchanged. The final order
is `1/(60 + fused rank) + 1/(60 + model rank)` over the top 30, ties broken by fused rank; hits after 30 keep their
order. The scored text is the hit's matched passage, built by the same `EmbeddingText` preparation the vectors use.
Retrieval stays general: no query- or topic-specific rules.

**Proposed decisions (owner to confirm):**
- Model files: `cross-encoder/ms-marco-MiniLM-L6-v2`, `onnx/model.onnx` (fp32) and `tokenizer.json`, pinned to one
  HuggingFace commit. The int8 file is tried only if fp32 is too slow, and kept only if the check results match.
- A missing or broken reranker model fails `serve` at startup, as the embedding model does. With
  `lexicalFallback: true`, the server starts without reranking and `index_status` says so.
- A reranker error or timeout during a query returns the un-reranked order, and the trace says so. The search
  never fails because of the reranker.
- Time budget: the reranker gets at most 1,000 ms per query, then gives up as above.

**Never:** Change the live server on 8766, its `active.json`, its config or its builds. Re-embed or re-ingest
anything: the reranker needs no new build. Tune weights, window or model on the clustering and expression-styling
evaluation cases. Claim that better search means better coding results.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Hybrid query, reranker on | `rerankModel` set, default mode | Top 30 reordered by the fused rule; `matchedBy` unchanged; trace `reranked: true` | N/A |
| Exact symbol | `TLspLayer` | Exact record first and unscored, then reranked hits | N/A |
| Reranker off | No `rerankModel` | Same hits and order as before this change | N/A |
| Keyword only or browse | `mode: LEXICAL` or `BROWSE` | Same as before; no scoring | N/A |
| Fewer than 30 candidates | Small result set | All candidates scored | N/A |
| Hit with no passage | Record whose sections give no passage (signature-only) | Kept at its fused rank, unscored | N/A |
| Next page | Continuation token | Same order as page 1; token bound to the reranker's model hash | Token from a different reranker → `INVALID_CONTINUATION` |
| Model missing or corrupt | `serve` | Startup fails naming the file | `lexicalFallback: true` → serve without reranking, `index_status` reports it |
| Slow or failing scoring | Over 1,000 ms or ONNX error | Un-reranked order | Trace `reranked: false` with the reason |
| Concurrent queries | 4 parallel clients | Same results as serial | One ONNX session, thread-safe use |

</frozen-after-approval>

## Code Map

- `app/retrieval/src/main/java/com/luciadmcp/knowledge/retrieval/CitedRetrieval.java:91-186` -- `search`: rerank
  after `fuse(...)` (about line 139), before the page cut; exact hits are in `priority`. Budget and continuation digest
  live here.
- `app/embeddings-onnx/.../OnnxEmbedder.java`, `ModelFolder.java` -- existing ONNX session and model-folder checks to
  mirror for the reranker.
- `app/embeddings-onnx/.../EmbeddingText.java` -- passage preparation; the reranker must use the same passages.
- `app/domain/.../LexicalIndex.java:44`, `VectorIndex.java:35` -- hits carry `sectionId` and `excerpt`, which select
  the matched passage.
- `app/config/.../ApplicationConfig.java:11-36` -- add optional `rerankModel` (strict key list).
- `app/cli/.../BundleRepository.java:37-49` -- where the embedder is loaded for serving; load the reranker beside it.
- `app/mcp/.../ReadTools.java` -- `trace` map (about line 416) and `index_status` (about line 578).
- `tools/compare-search/rerank_trial.py`, `compare_search.py` -- reuse for the check through the server.

## Tasks & Acceptance

**Execution:**
- [ ] `app/domain/.../Reranker.java` -- interface: score a query against a list of passages; model hash for
  fingerprints -- keeps retrieval free of ONNX types
- [ ] `app/embeddings-onnx/.../OnnxReranker.java` + `RerankerFolder.java` -- load `model.onnx` and `tokenizer.json`,
  encode (query, passage) pairs truncated to 512 tokens with the passage cut first, batch of 16, read the single
  logit; check files and hash at load -- the model runtime
- [ ] `app/retrieval/.../CitedRetrieval.java` -- after fusion: take the top 30 non-exact candidates, prepare each
  record's passages, pick the passage that matches the hit's excerpt (else best of the section's first three), score,
  fuse ranks, keep exact hits first; time limit and fallback; reranker hash in the continuation digest -- the feature
- [ ] `app/config/.../ApplicationConfig.java`, `app/cli/.../BundleRepository.java` and the serve wiring --
  `rerankModel` option, load at startup, `lexicalFallback` behaviour -- configuration
- [ ] `app/mcp/.../ReadTools.java` -- `trace.reranked` (true / false + reason) and reranker state in `index_status`
  -- so agents and checks can see it
- [ ] Tests -- unit tests with a fake reranker for ordering, exact pinning, tail order, ties, fallback, paging and
  "off = identical to before"; one test that loads the real ONNX model only when it is present, like the embedding
  model test -- covers the matrix
- [ ] `tools/compare-search/rerank_trial.py` -- add a mode that compares two servers (off vs on) on the 20 tasks,
  the idea questions and the 130 exact names, with time per query and 4 concurrent clients -- the server check
- [ ] Check run: second server on port 8777, same live build `b-9ad17ae0…`, reranker on; compare with 8766 --
  verification
- [ ] `docs/server-guide.md` (setup and download), `docs/roadmap.md`, `epics.md` (Story 4.8),
  `sprint-status.yaml` -- record the result

**Acceptance Criteria:**
- Given the reranker on, when the 20 committed tasks run through the server, then no task is worse than with it off,
  and at least 8 are better (the trial had 10).
- Given the reranker on, when the 130 exact names are searched, then all 130 still rank first.
- Given the reranker on, when the idea questions run, then no idea found without it is lost.
- Given the reranker on, then the median added time per query on this machine is stated, and the owner decides
  whether it is acceptable before the live config changes.
- Given no `rerankModel`, when any query runs, then hits and order are identical to `master` before this change.

## Implementation Notes

(empty until implementation)
