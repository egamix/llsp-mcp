---
title: 'Hybrid keyword and vector search (Work Items 4.3, 4.4, 4.5)'
type: 'feature'
created: '2026-12-03'
status: 'in-review'
baseline_commit: 'b96be6f'
route: 'dispatch'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Keyword search misses guidance worded differently from the query. On the live index, `labelling data` returns only `DataModel` API members and `add text next to features on the map` returns nothing about labels.

**Approach:** Deliver 4.3–4.5 as one task: embed the corpus locally with EmbeddingGemma 2, store vectors in Lucene, fuse them with keyword results in normal `search_knowledge`, and reject mismatched embedding settings. Then compare normal MCP search with keyword-only search on several real Luciad tasks, including labelling data. The owner's 2026-12-03 request reactivates these deferred items.

## Boundaries & Constraints

**Always:** Exact symbol matches rank first. Citations, governance and filters apply to every hit. Retrieval is general: no query-specific or topic-specific rules. Query embedding runs inside the app's own process, with no Ollama or other external model service (owner, 2026-12-03). Vectors are made in a separate `embed` command that runs between the catalog and vector stages; it may use Ollama on the GPU through loopback only, or the in-app ONNX model where there is no GPU. `ingest` and `serve` make no network calls, loopback included; ingest only reads saved vectors. A build indexed by Ollama is accepted only if fixed probe texts embedded both ways reach cosine 0.999, and the fingerprint records both model digests and the Ollama version. Serving makes no network calls. Builds without vectors keep working as keyword-only. Keyword-only stays selectable per request (`mode: LEXICAL`). Write the comparison tasks and their expected sources to a file and commit it before running hybrid search. At least half the tasks are ones never run before the file is committed, and some are ones keyword search should win. Report tasks where hybrid is worse or unchanged.

**Decisions (owner, 2026-12-03):** Download EmbeddingGemma 2 q8 files from `onnx-community/embeddinggemma-2-ONNX` at `daa72c51243991dfcaf9f9137d2c573d8f7790c0`. Branch from `master` after the sample-descriptions merge (landed as `b96be6f`), so content matches the live server. Use review subagents, each with a capped number of findings to save tokens. A new build reuses the stored records of an earlier build made from the same inputs instead of re-reading the sources (owner, 2026-12-03, added during the build).

**Never:** Change the running server on port 8766, its `active.json` or its builds. Put `fp16` weights in use (the model card says they give silently wrong vectors). Use the clustering and expression-styling evaluation cases to tune ranking. Claim that better search means better coding results; that is Feature 10.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Hybrid query | Build with vectors, no mode given | One deduplicated list fused by reciprocal rank; each hit's `matchedBy` shows keyword, vector or both truthfully | N/A |
| Exact symbol | `TLspLayer` or full signature | Exact record first, then fused hits | N/A |
| Keyword only | `mode: LEXICAL` | Same hits and order as before this change | N/A |
| No vectors in build | Default mode | Keyword results; `index_status` shows no vector capability | Explicit `mode: HYBRID` → `INVALID_REQUEST` |
| Model missing or corrupt | Build has vectors, `serve` | Startup fails naming the cause | `lexicalFallback: true` serves keyword-only and `index_status` reports it |
| Fingerprint differs | Model, tokenizer, prefix or dimension changed | Vector search refused, never run | Same as above |
| Filtered query | `sourceKind`, `kinds` | Filter applied inside the vector search, so k results survive it | N/A |
| Next page | Continuation token | Stable order; token bound to the embedding fingerprint | Stale token → `INVALID_CONTINUATION` |
| Long section | Text over 2,000 characters | Split into several passages; a record's best passage gives its rank; no text is dropped | N/A |
| Vectors missing | `ingest --model`, saved vectors incomplete | Vector stage fails and says to run `embed`; the run resumes after | Build is not published |
| Reuse records | `ingest --reuse <published bundle>` with the same inputs, embedding model aside | Catalog, links and report coverage copied without reading the sources' contents again; only the missing stages run; a resumed run does not redo the copied stages | Different inputs, versions, or a bundle failing its integrity check → refused, naming the cause; source bundle never written |
| Nothing to embed | Signature-only, empty or navigation content | Not embedded; counted in the ingestion report | N/A |

</frozen-after-approval>

## Code Map

- `app/domain/.../Embedder.java`, `VectorIndex.java` -- existing empty ports. Keep text preparation behind `Embedder` (AD-21).
- `app/domain/.../LexicalIndex.java` -- query, filter and hit types to reuse. Leave lexical recipe unchanged.
- `app/embeddings-onnx/` -- only `package-info.java` today. Text model: mean pooling, L2 normalize, 768 dimensions, 8,192-token limit. Query prefix `task: search result | query: `; document prefix `title: {title} | text: `.
- `app/search-lucene/.../LuceneLexicalIndex.java` -- pattern for build, metadata binding and integrity check. Lucene 10.5.1 has `KnnFloatVectorField`.
- `app/retrieval/.../CitedRetrieval.java:60` -- `search`: exact → keyword → citation checks. Fusion goes between keyword hits and `verify`, within the existing budget.
- `app/mcp/.../ReadTools.java` -- `search()` maps `matchedBy`; `status()` reports capabilities.
- `app/cli/.../pipeline/PipelineStage.java` -- `EMBEDDINGS` and `VECTOR_INDEX` exist; `IngestPipelineRunner.java:157` marks them unsupported. `IngestArgumentParser` already accepts `--model`.
- `app/cli/.../pipeline/BuildContext.java` -- build ID digest; add model fingerprint only when a model is given.
- `app/cli/.../BundleRepository.java:87` -- `admit` checks capabilities and bundle assets.
- `app/config/.../ApplicationConfig.java` -- closed key set; add `embeddingModel`, `lexicalFallback`.
- `app/domain/.../ContractVersions.java` -- now `read-tools/3`, schema 5; `read-tools/2` still accepted.
- `docs/contracts/search_knowledge.*.schema.json`, `common.schema.json`, `index_status.*` -- `mode` and `matchedBy` are closed enums; add values under a new interface version.
- Live content: 139,494 records, about one section each. Inputs: `D:/Luciad Training/1. Installation/LuciadLightspeed_2024.0.07`, `D:/workspace/luciad-mcp/build/mvp-explanations-inputs/guides`.

## Tasks & Acceptance

**Execution:**
- [x] `_bmad-output/implementation-artifacts/verification/4-3-search-comparison-tasks.json` -- write 12 or more real tasks with expected sources found by reading the docs, not by search; mark which of the 10 queries already run on the live index are included -- fixes the judgment before results exist
- [x] `tools/embedding-model/` -- reproducible script setting `accuracy_level=4` on the 146 `MatMulNBits` nodes -- unpatched, a query takes 200–340 ms; patched, 25–60 ms
- [x] `app/embeddings-onnx/` -- tokenizer, ONNX session, pooling, prefixes, fingerprint over file hashes and settings; ban `ai.djl` in `domain`, `retrieval`, `mcp` -- 4.3, 4.5
- [x] `app/cli/.../EmbedCommand.java` -- read staged records, split long sections, write vectors to a cache keyed by fingerprint and content hash so interrupted and later builds reuse them; Ollama (loopback only, with the probe check) or ONNX -- 4.3, 4.5
- [x] `app/search-lucene/.../LuceneVectorIndex.java` -- build and filtered nearest-neighbour search with bound metadata -- 4.3, 4.5
- [x] `app/cli/.../pipeline/` -- implement the two stages from saved vectors when `--model` is a model folder; `PipelineEgressTest` stays unchanged and covers them -- 4.3
- [x] `app/cli/.../BundleRepository.java`, `app/config/`, manifest -- vector capability, fingerprint check, explicit failure or configured fallback -- 4.3, 4.5
- [x] `app/retrieval/.../CitedRetrieval.java` -- reciprocal rank fusion under exact matches -- 4.4
- [x] `app/mcp/`, `docs/contracts/` -- modes, `matchedBy`, status, interface version, and the closed `ingestion-report` and `manifest` schemas -- 4.4
- [x] `ARCHITECTURE-SPINE.md` AD-8 (two pinned copies proven equivalent), AD-9 (`embed` is a preparation step, not ingest), AD-21 (shared text preparation) -- record the owner's decisions
- [x] `app/cli/.../pipeline/`, `IngestArgumentParser` -- `--reuse`: copy from a published bundle whose input identity without the embedding model matches; rebind build metadata; carry over recorded failures and coverage; prove on the real corpus that reusing a copy of `b-a8f8520e…` yields the same records, sections and edges as the ingested test build, and report the time -- after the comparison is recorded
- [x] module tests -- cover every matrix row with a small fake embedder, plus one real-model check skipped when the model is absent
- [x] `tools/compare-search/` and `verification/4-3-search-comparison.md` -- run both modes through MCP and record results -- comparison
- [x] `docs/server-guide.md`, `docs/roadmap.md`, sprint tracker -- setup, results, status
- [x] (added 2026-12-04, omitted 4.4 criterion) `RelationshipStore.neighbors`, `app/retrieval/.../LinkedRecords.java`, `ReadTools.search`, contracts, plugin -- each of the first five results carries up to six linked records with citations under `read-tools/4`

**Acceptance Criteria:**
- Given the real 2024.0 corpus on a separate index and port, when both modes run every committed task, then the report gives first-relevant rank, relevant hits in the top 10 and latency per task and mode, including losses.
- Given `labelling data`, when normal search runs, then labelling guidance is in the top 10 without any labelling-specific rule.
- Given the exact-symbol fixtures, when normal search runs, then all still rank first.
- Given the full build, when four requests run at once, then hybrid p95 and server memory are reported against the 2 s and 8 GiB targets.

## Design Notes

Fusion: `score = Σ 1/(60 + rank)` over the top 100 from each list, ties by record ID. 60 and 100 are standard defaults, fixed before the comparison and not tuned on its tasks.

Measured 2026-12-03 on the owner's i9-12900H with ONNX Runtime 1.29.0 and DJL tokenizers 0.40.0 (spike in `D:/tmp/hybrid-eval/spike`): the q8 model loads in Java and needs empty `(0,512)` image, video and audio tensors. Twenty single-threaded workers with batch size 1 embed about 7,000 characters per second, so the roughly 61M-character corpus, with long sections split at 2,000 characters, needs about 2.5 hours once. Multi-threaded batching is slower. Ollama 0.40.16 with `embeddinggemma-2:270m-q8_0-text` (digest `c21dd30c1e38`) embeds about 35,000 characters per second on the RTX 3080 Ti Laptop, about 30 minutes for the corpus. On 879 real passages under 1,400 characters and 16 queries its vectors match the patched ONNX file at cosine 0.9994 or better; with ONNX queries, the top 10 keeps 9.6 of 10 results on average and the same top hit for 15 of 16. Split text in the app before either embedder, and repeat the check at 2,000 characters. Splitting recovers about 40% of guide text and 44% of sample code that a cap would drop. Omit `specified by`, `overrides` and `see also` blocks from embedded text; skip sections with no prose or code body beyond a signature (about 13,700 API records).

## Verification

**Commands:**
- `./gradlew.bat check` (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`) -- expected: all modules pass, including dependency-direction checks
- `cli ingest … --model <dir>`, `publish-staged`, `serve` on port 8770 -- expected: vector capability in `index_status`

## Review Triage Log

One capped review, 2026-12-03 (at most five findings; four returned).

| Finding | Verdict | Route | Evidence |
|---|---|---|---|
| Publishing a build ID again kept the old vectors and reported success | medium | patched `c45b2d3` | `publish` returned the existing bundle without comparing embeddings; now refused when digests differ. |
| A wrong explicit `--model` silently made a keyword-only build | medium | patched `6dc6e67` | `ModelFolder.find` treated an empty folder as no model and an absent option as the current folder. |
| Hybrid results ignored `limits.candidates` | medium | patched `fc71446` | The fused list had no `windowLimit` bound and `candidatesExamined` was clamped. |
| A failed Ollama run can keep vectors made after a mid-run model change | low | rejected | Needs a model change mid-run, then a failure, then the old version restored. Rolling back on failure would lose resumable progress. |

After the fixes: `gradlew check --rerun-tasks` with the real model present, 494 tests, 0 failures, 1 skipped (symbolic-link privilege). The comparison was not rerun after them; the patches do not change ranking at the default limits it used.

`--reuse` was built on 2026-12-04 ([result](verification/4-3-reuse.md)). The live build `b-a8f8520e…` cannot be its source: it was not made by `ingest`, so its recorded inputs match nothing. The ingested test build was used instead. `gradlew check`: 510 tests, 0 failures, 2 skipped. No separate review. Unchanged source files are not read again after the first ingest into an `--out`.

## Linked results (2026-12-04)

The 4.4 criterion "each top result includes its bounded relationship neighborhood" was omitted above. It is now
built; `docs/contracts/CHANGELOG.md` has the rules. No topic-specific rule, schema change or new build is needed.

Measured on the 2024.0 test build through MCP:
[result](verification/4-4-linked-results.md). `gradlew check`: 500 tests, 0 failures, 2 skipped (symbolic-link
privilege and the real-model check, which needs the model folder). This change has had no separate review.
