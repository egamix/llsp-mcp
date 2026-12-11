---
title: 'Rerank the top hybrid hits with a cross-encoder (Work Item 4.8)'
type: 'feature'
created: '2026-12-11'
status: done
baseline_commit: '38e0c4bed7ddee2364f5c08868bbc77b92b143ea'
route: 'dispatch'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/verification/reranker-trial.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Hybrid search often has the right source in its top 30 but not first. On the 20 committed tasks the
right source is first on only 8; on 3 it is not in the top 10, and on 4 more it first appears at rank 6 to 9.

**Approach:** After keyword and vector results are fused, score the top 30 candidates with the
`ms-marco-MiniLM-L6-v2` cross-encoder, then fuse that ranking with the current one by the same reciprocal-rank rule.
The offline trial improved 10 of 20 tasks and made none worse ([trial](verification/reranker-trial.md)). This Work
Item moves it into the Java server and repeats the check there.

## Boundaries & Constraints

**Always:** Off unless `rerankModel` is set in `application.yaml`. In-process ONNX Runtime with the DJL tokenizer, as
for query embedding: no Ollama, no network. Exact-symbol hits stay first, unscored. Only `HYBRID` mode with query text
is reranked; `LEXICAL`, `BROWSE` and exact lookups are unchanged. New order over the top 30 non-exact candidates:
`1/(60 + fused rank) + 1/(60 + model rank)`, ties by fused rank; later hits keep their order. The scored text is the
hit's matched passage from the same `EmbeddingText` preparation the vectors use. Retrieval stays general: no query-
or topic-specific rules. Model: `cross-encoder/ms-marco-MiniLM-L6-v2` at commit
`233902d25c440f23af6f7d6e94d2946bac0bee0a`, `onnx/model.onnx` (fp32, 91,011,230 bytes) and `tokenizer.json`.
A missing or broken model fails `serve` at startup unless `lexicalFallback: true`, which serves hybrid search without
reranking (same rule as the embedding model). A scoring error returns the un-reranked order and is logged; a search
never fails because of the reranker. Time (owner, 2026-12-11, option A): keep the trial setup, top 30 candidates and
up to 512 tokens per pair, limited only by the request's existing time limit; the check reports the added time.
Speed (owner, 2026-12-11, after the first check added 1.4 s, about 12 times the search time): also allow the
same commit's `onnx/model_quint8_avx2.onnx` (int8, 23,200,716 bytes) and a `rerankMaxTokens` setting (128 to 512,
default 512). Check fp32/256, int8/512 and int8/256 the same way as the first check; the owner picks the setup.

**Never:** Change the live server on 8766, its `active.json`, config or builds. Re-ingest or re-embed. Change the MCP
response contract (`docs/contracts` schemas pin `trace` and `vectorSearch` with no extra fields). Tune on the
clustering or expression-styling evaluation cases. Claim better search means better coding results.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Hybrid query, reranker on | `rerankModel` set, default mode | Top 30 reordered by the rule; `matchedBy` unchanged | N/A |
| Exact symbol | `TLspLayer` | Exact record first and unscored, then reranked hits | N/A |
| Reranker off | no `rerankModel` | Hits and order identical to before | N/A |
| Keyword only / browse | `mode: LEXICAL` or `BROWSE` | Unchanged, nothing scored | N/A |
| Hit with no passage | signature-only record | Kept at its fused rank, unscored | N/A |
| Next page | continuation token | Same order as page 1; token bound to the reranker model hash | other reranker → `INVALID_CONTINUATION` |
| Model missing or corrupt | `serve` | Startup fails naming the file | `lexicalFallback: true` → no reranking, logged |
| Scoring fails | ONNX error | Un-reranked order | logged, search succeeds |
| Concurrent queries | 4 clients | Same results as serial | shared thread-safe session |

</frozen-after-approval>

## Code Map

- `app/retrieval/.../CitedRetrieval.java` -- `search` (:91-186): rerank right after `fuse(...)` (:145), before the
  window cut; exact hits are in `priority`. `Vectors` record (:71-73) and constructor (:77); `digest` (:288-294) must
  add the reranker hash when active. `verify` (:227-245) shows how a hit's `sectionId`/`label`/`excerpt` locate text.
- `app/domain/.../DocumentationSource.java` -- `sections(id, offset, limit)` loads a record's sections.
- `app/embeddings-onnx/.../EmbeddingText.java` -- `new EmbeddingText().prepare(record, sections)` gives passages with
  `sectionId`, `excerpt`, `input`; choose the passage in the hit's section whose `excerpt`/`input` contains the hit
  excerpt, else best score of that section's first three.
- `app/embeddings-onnx/.../OnnxEmbedder.java`, `ModelFolder.java` -- mirror: DJL offline guard (:22-41), shared
  `OrtEnvironment`, `setIntraOpNumThreads`, input check and warm-up, SHA-256 file identity. Tokenizer there has
  truncation off; the reranker needs pair encoding (`encode(query, passage)`) with truncation of the passage to 512.
- `app/config/.../ApplicationConfig.java:11-36` -- add optional `rerankModel` to the record and the strict key set.
- `app/cli/.../BundleRepository.java` -- injectable constructor (:28) gains a reranker factory; cached loader next to
  `embedder()` (:37-49); load in `admit` (:167-169) with the `lexicalFallback` rule; pass to `ReadTools` → retrieval.
- `app/mcp/.../ReadTools.java:34-38` -- constructor passes the reranker to `CitedRetrieval`; no response change.
- `app/embeddings-onnx/src/test/.../OnnxEmbedderTest.java` -- real-model test pattern
  (`@EnabledIfEnvironmentVariable`).
- `tools/compare-search/compare_search.py`, `rerank_trial.py` -- reuse for the server check.

## Tasks & Acceptance

**Execution:**
- [x] `app/domain/.../Reranker.java` -- interface `float[] score(String query, List<String> passages)` plus model hash -- keeps retrieval free of ONNX types
- [x] `app/embeddings-onnx/.../RerankerFolder.java`, `OnnxReranker.java` -- open and hash the two files; pair encoding, passage truncated to 512 tokens, batches of 16, single logit; thread-safe -- the model runtime
- [x] `app/retrieval/.../CitedRetrieval.java` -- optional reranker; passage choice; rank fusion; exact pinning; error fallback with log; cursor digest -- the feature
- [x] `app/config/.../ApplicationConfig.java`, `app/cli/.../BundleRepository.java`, `app/mcp/.../ReadTools.java` -- `rerankModel` option, startup load, fallback rule, startup log line naming the model hash -- wiring
- [x] Tests in `app/retrieval`, `app/config`, `app/cli` -- fake reranker covering every matrix row, plus "off = identical"; `OnnxRerankerTest` with the real model behind `LUCIAD_RERANK_MODEL` -- coverage
- [x] `tools/rerank-model/README.md` -- download command for the pinned files and checksums -- operator setup
- [x] `tools/compare-search/rerank_trial.py` -- `servers` mode: same queries against two URLs (off, on), the 20 tasks, idea questions, 130 exact names, time per query, 4 concurrent clients -- the server check
- [x] Check run on port 8777 with build `b-9ad17ae0…` and the reranker, against 8766; write `verification/4-8-reranker.md` -- evidence
- [ ] `docs/server-guide.md`, `docs/roadmap.md`, `epics.md` (Story 4.8), `sprint-status.yaml` -- record

**Acceptance Criteria:**
- Given the reranker on, when the 20 committed tasks run through the server, then none is worse than with it off and at least 8 are better.
- Given the reranker on, when the 130 exact names are searched, then all rank first.
- Given the reranker on, when the 16 idea questions run, then no idea found with it off is lost.
- Given the check run, then the median and maximum added time per query are reported, and the live config changes only after the owner accepts them.

## Implementation Notes

- 2026-12-11: the owner approved the download; the pinned files are in `D:/tmp/rerankers/minilm-l6-onnx` and
  `OnnxRerankerTest` passes with them. Check run: [4-8-reranker.md](verification/4-8-reranker.md) — 9 better,
  0 worse, 130/130 exact, 1 idea lost (10 → 12), +1.36 s median / +1.60 s max per query; with 4 concurrent clients
  98 of 144 requests stopped reranking early and returned the fused order. Two criteria are not met; owner decision.
- The check ran on the live runtime's commit `402729c` plus the 4.8 code commits: the branch head cannot read build
  `b-9ad17ae0…` (keyword index format changed in `d626184`) and also ranks differently.
- Faster setups (owner, 2026-12-11), from `2ddca94`. A reranker folder holds exactly one of `onnx/model.onnx` and
  `onnx/model_quint8_avx2.onnx`; both or neither stops startup and names the files. `rerankMaxTokens` is 128 to 512,
  default 256. The model hash covers the file used, the tokenizer and the limit. The int8 file quantizes activations
  per batch, so a score moves up to 0.5 with the rest of its batch; the same search still gives the same order.
  Check ([table](verification/4-8-reranker.md#faster-setups-owner-2026-12-11)):
  - fp32/256: 10 better, 0 worse, 130/130 exact, no idea lost, +0.62 s median / +0.68 s max, no fallback under 4
    clients. This is the only setup that meets every criterion.
  - int8/512: +1.26 s, 1 idea lost, 37 of 144 fall back under 4 clients.
  - int8/256: +0.56 s, but 2 tasks get worse.
  - Owner picked fp32/256 (2026-12-11): `rerankMaxTokens` defaults to 256; the int8 file stays allowed but is not
    recommended. GPU scoring is a separate Work Item.
- Ranks in the rule are 1-based, as in `fuse`. The trial used 0-based ranks; the order can differ only on rare ties.
- The passage is found by the first 80 characters of the hit's stripped excerpt, as in the trial, so an excerpt that
  crosses a passage boundary still matches. Explanation hits on a citation section get no passage from
  `EmbeddingText` and keep their place (the trial scored the citation section instead).
- The reranker charges no work units and has no time limit of its own. It keeps the last fifth of the request's time
  limit for page assembly: before each passage read and before each batch of 16 it checks that the next batch ends
  before that point. The estimate is the longest batch so far in this request, seeded with the latest batch of an
  earlier one (kept per retrieval service), so a first batch that would overrun is not started; a request that starts
  no batch halves the kept value, so one slow spell cannot switch reranking off for good. If the last batch still ends inside the
  reserve, the scores are dropped. On a stop or a scoring error it logs, serves the fused order and treats the page
  like a timed-out keyword scan: no continuation token (and `TIME_LIMIT` as the reason where that scan would get it),
  because another page could be ordered differently. The reranker never fails a search (coordinator corrections and
  review, 2026-12-11).
- The model is loaded once, at startup, whenever `rerankModel` is set, also for builds without vectors, so a bad file
  fails `serve` at once. `RERANK_THREADS` is min(8, cores), the trial's 8 threads.
- Smoke run of `servers` with 8766 on both sides (read-only): 20 SAME, 17/31/8 as the trial's current order, ideas
  10 found, 130 of 130 exact names first, 0 of 144 concurrent requests differ from serial.

## Spec Change Log

- 2026-12-11, after the first server check: added time +1.4 s per search (0.12 → 1.5 s) and 98 of 144 concurrent
  requests fell back to the fused order. Owner allowed the int8 model file and a token limit setting to try a faster
  setup. KEEP: rank fusion, exact pinning, deadline fallback, no contract change.

## Review Triage Log

| # | Finding | Verdict | Route | Evidence |
|---|---|---|---|---|
| 1 | Stopped or failed rerank still issues a continuation; pages can repeat or skip hits | medium | patch | `search` sets `repeatable` only from the lexical reason (CitedRetrieval:163); `rerank` returns the fused order silently on stop or error, and every page re-runs it, so page 1 and page 2 can use different orders. |
| 2 | First batch has no time estimate; a slow first batch fails the search | medium | patch | `longest` starts at 0 (CitedRetrieval:241); the model call cannot be interrupted; after `rerank` the page loop charges and `check()` throws TIME_LIMIT, rethrown when no item exists (:177). Breaks the frozen "never fails" rule under load. |

## Design Notes

Why fuse ranks instead of sorting by model score: pure reranking lost two tasks in the trial ("load a GeoJSON file",
"show live moving tracks"); rank fusion kept them and still gained 10. Why no contract change: the schemas forbid extra
`trace` fields, and agents need no reranker detail; the startup log and the check run show whether it is active.

## Verification

**Commands:**
- `app/gradlew -p app test` (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`) -- expected: all tests pass
- `python tools/contracts/verify_contracts.py` -- expected: unchanged contracts still verify
- `python tools/compare-search/rerank_trial.py servers ...` -- expected: acceptance numbers above
