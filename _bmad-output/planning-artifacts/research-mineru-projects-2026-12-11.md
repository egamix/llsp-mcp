# Research: MinerU projects compared with luciad-mcp (2026-12-11)

Reviewed the MinerU projects in the `opendatalab` GitHub organization to find ideas or designs worth
taking for luciad-mcp. Sources are the READMEs and docs listed at the end. Release notes and READMEs
were read, not the code. Nothing here is a decision; candidates are parked until the owner picks one.

Builds on earlier research: [LLMQuant MCP patterns](research-llmquant-mcp-patterns-2026-08-31.md),
the [docling spike](../implementation-artifacts/spike-9-1-docling-conversion.md) and the idea-links
section of the [roadmap](../../docs/roadmap.md#idea-links) (RAPTOR / GraphRAG prior art).

## Result

- **Use nothing as is.** No project is better at the job luciad-mcp does or more complete than it.
- **MinerU itself is a PDF/Office-to-Markdown converter** that does the same job as our docling step. It
  is not better for our decks (see "Not worth taking").
- **MinerU-Document-Explorer is the only project with the same goal as ours**: an MCP server that indexes
  documents for coding agents. luciad-mcp is ahead on what matters for SDK code. Document-Explorer is ahead
  in one search step: it re-scores the top results with a second model (a reranker).
- **One candidate is worth a trial:** add a reranker after the existing keyword+vector fusion. Three smaller
  candidates follow.

## The projects

| Project | What it is | License | Relevant? |
|---|---|---|---|
| MinerU 4.4 | PDF, Office, EPUB, HTML to Markdown/JSON. Quality tiers (flash/basic/standard/advanced), layout + OCR + formula + table models, optional 1.2B VLM. CPU, Apple and GPU runtimes, offline model manifests. Has a document library with `search` and `read` by locator. Agent skill, no MCP server. | "MinerU Open Source License" (Apache 2.0 base + conditions; LICENSE.md not read) | Alternative to docling only |
| MinerU-Document-Explorer | MCP knowledge server over PDF/DOCX/PPTX/Markdown, built on QMD. 15 tools. Details below. | MIT | Yes, same job |
| MinerU-Popo | 4B model that post-processes page-level OCR into a document tree: title hierarchy, tables and text split across pages, picture-to-text association. | MIT | Idea only |
| CiteVQA | Benchmark: model must answer and cite the supporting region. Core metric SAA counts an answer only if answer and evidence are both right. Best model: 86 % answers right but 76 % with valid evidence. | MIT (data research-only) | Idea only |
| MinerU-HTML, magic-html | Main-content extraction from web pages. MinerU-HTML has a 0.8B model label each element "main" or "other" by ID, with no text regeneration, and a fallback chain. | Apache 2.0 | No |
| MinerU-Ecosystem | CLI, SDKs, MCP server, LangChain/LlamaIndex loaders for the hosted MinerU cloud API | Apache 2.0 | No (needs network) |
| mineru-vl-utils, MinerU-Diffusion, PDF-Extract-Kit, DocLayout-YOLO, UniMERNet, TRivia | Model code and clients for the parser (layout, OCR, formulas, tables). PDF-Extract-Kit is superseded by MinerU. | Apache / MIT / AGPL | No |
| AgenticOCR | At question time, crop and OCR only the needed regions of retrieved page images (GPU) | not shown | No: our sources have text |
| OmniDocBench, OHR-Bench, WebMainBench | Benchmarks for parsers, OCR errors in RAG, and web extraction | Apache / other | No: we do not build a parser |

## luciad-mcp compared with MinerU-Document-Explorer

| | luciad-mcp | Document-Explorer |
|---|---|---|
| Purpose | Correct Luciad SDK code for coding agents | General documents for agents |
| Tools | 6 read-only tools | 15 tools (retrieve, read one document, write wiki pages) |
| Storage | SQLite catalog + Lucene keyword and vector indexes, build per input set, validated before activation | One SQLite file: FTS5 + sqlite-vec, content addressed by hash |
| Search | Exact symbol first, then keyword + vector fused by RRF (k=60, window 100), graded topic boost for explanations | BM25 + vector fused by RRF (k=60), LLM query expansion (lex/vec/hyde), **cross-encoder rerank of top 40**, weighted blend that protects the top fused ranks; skips expansion when the first keyword hit clearly wins |
| Embeddings | EmbeddingGemma (Ollama for build, in-app at query time) | embeddinggemma-300M GGUF in-process |
| Text pieces | One passage per record section, up to 2,000 chars | About 900 tokens, 15 % overlap, cuts at headings, never inside code fences |
| Reading one document | `get_record` with bounded sections, continuation cursor | `doc_toc`, `doc_read` by address (`line:`, `page:`, `section:`, `slide:`), `doc_grep`, `doc_query`, `doc_elements` |
| API correctness | `resolve_symbol`, `check_symbols` against the Javadoc catalogue (matches the jars) | None |
| Links | Typed graph: USES_TYPE, CALLS, CONSTRUCTS, DESCRIBES_SAMPLE, IDEA_* and more | Markdown links forward and back |
| Model-written knowledge | Ideas and explanations with cited claims, grounding check, approval state, topic hierarchy | Agent writes wiki pages with `doc_write`; `wiki_lint` finds orphan pages, broken links, stale pages |
| Pictures | Kept, described, embedded, linked to their page | Not kept. `doc_elements` returns DOCX/PPTX tables only; figures and equations are not built |
| Citations | Source file, line, section, page or slide | Path:line, heading, docid; no page regions |
| Evidence of quality | 20-task search comparison, idea own-question tests, pilots | Unit tests are broad; the search test is 6 documents and 18 queries and never measures expansion or rerank. 29 commits, v1 April 2026 |

## Worth taking

Ranked by expected value. Each needs the usual check: the 20 committed search tasks, the idea
own-question test and the control queries, on the same build.

1. **Rerank the fused results with a cross-encoder.** A small model scores each (query, passage) pair
   directly, over the top 30–50 fused hits only. This is a general fix for the known search gaps: 5 of 20
   tasks where neither mode finds the expected source, pictures losing to text on the same subject by a
   small margin, and the hand-tuned topic boost for explanations. Use Document-Explorer's weighted blend
   (trust the fused rank more in the top 3, the reranker more further down) so good top hits cannot be
   pushed out, but do not copy its numbers: in their code the top fused hit can never be moved down
   (see the code review below). The enriched-passages trial (2026-12-08) showed that re-ranking every query can break
   control queries. Run it in the server like the query embedder (ONNX), so serving stays offline. Measure
   CPU time per query. If it does not beat the topic boost on the tests, drop it.
2. **A lint report for the model-written knowledge (from `wiki_lint`).** One command that lists groups
   with no idea (40 of 159 now), ideas or topics with no members, links whose target record is missing
   from the new build, and stale ideas (already in `analysis-status --groups`). Fits the end of 3.11 and
   build validation.
3. **Measure whether cited evidence supports the claim (from CiteVQA).** The 3.9 check proves the cited
   lines and names exist, not that they support the claim. A model-judge pass over a sample of grounded
   claims ("does this span support this claim: yes / partly / no") gives a number in place of an
   unmeasured owner spot-check. Use the agent run that already writes the claims. Belongs with the 3.11
   audit, or with the parked evaluation (10.x).
4. **Group deck slides under their chapters (from MinerU-Popo).** Converted decks have one flat `##` per
   slide, so a hit on slide 140 does not carry its chapter. Build the chapter level without a model first
   (section-divider slides, agenda slides, repeated titles like "Labeling (2)"), then let `get_record` return
   the chapter. Only worth it if deck hits show missing context in the MVP task check.

## Not worth taking

- **MinerU in place of docling.** Docling already converts both decks with the spike fixes (code re-read
  from the PDF text layer, notes split from the plain PDF, logo filter). MinerU documents no code-block
  handling. Switching means checking all 424 deck sections and 177 slide pictures again, and the custom
  licence needs review. Revisit only if scanned PDFs or new formats (DOC, XLS, EPUB) arrive. Then MinerU's
  per-page confidence check is the useful part: a cheap text-layer pass, and the layout model only on
  low-confidence pages (about 7 %).
- **Model-based HTML extraction (MinerU-HTML, magic-html).** Built for messy web pages. Javadoc and Luciad
  articles are generated, regular HTML; a fixed parser is exact and cheaper. The 3,055 partial-page issues
  come from parser coverage, not from boilerplate.
- **LLM query expansion (hyde).** The calling coding agent already rewrites its queries. Adding a local LLM
  to serving costs more than it gains.
- **Wiki pages written straight by the agent (`doc_write`).** We already have the controlled version: 3.8
  handoff, 3.9 grounding check, approval.
- **Cloud clients, OCR models and benchmarks** (Ecosystem, Diffusion, vl-utils, PDF-Extract-Kit,
  AgenticOCR, OmniDocBench). They need network or a GPU, or they serve parser builders.

## Already equal

- RRF with k=60 is the same setting as ours. The embedding model family is the same (EmbeddingGemma).
- Change detection by content hash matches our content hashes and `ingest --reuse`.
- MinerU's `read` with continuation locators matches our continuation cursor.
- Document-Explorer skips expansion when the keyword hit clearly wins. Our exact-symbol-first step plays the same role.
- From the [LLMQuant list](research-llmquant-mcp-patterns-2026-08-31.md): section reads (`get_record` sections),
  browse (`search_knowledge` mode BROWSE) and batch reads (`get_record` takes several record IDs) are now built.
  Cross-version lookup stays parked.

## Code review: MinerU-Document-Explorer (2026-12-11)

High-level review of the `main` branch source (about 45 files: `src/`, the Python extractors, the
eval tests). The code was read, not run. Line numbers refer to that snapshot.

### Overall

- It is a fork of QMD (tobi/qmd). Search, storage, chunking and the model handling are QMD's code and
  are the solid part. MinerU added the PDF/DOCX/PPTX readers, the per-document tools and the wiki tools.
  Those additions are thinner, mostly untested against real documents, and contain most of the bugs below.
- TypeScript on Node or Bun, one SQLite file (FTS5 + sqlite-vec), local GGUF models through
  node-llama-cpp, Python subprocesses for Office and PDF extraction.

### Search (QMD code)

- Pipeline in `hybrid-search.ts:332-476`:
  1. BM25 top 20. If the squashed top score is at least 0.85 and leads the second by 0.15, skip expansion.
  2. Otherwise a 1.7B fine-tuned model writes `lex:` / `vec:` / `hyde:` lines, forced by a grammar.
     Lines sharing no word with the query are dropped. The result is cached.
  3. BM25 for the query and each `lex` line. One vector search for the query and each `vec` / `hyde` line,
     over chunks with k = 3 × limit, keeping the best chunk per document.
  4. RRF, k = 60. Lists from the original query weigh 2, expansions 1. Bonus +0.05 for rank 1 in any
     list, +0.02 for ranks 2–3. Keep 40.
  5. Rerank with Qwen3-Reranker-0.6B, one chunk per document (about 3,600 chars), no timeout.
  6. Blend `w·(1/rank) + (1−w)·rerank`, with w = 0.75 / 0.60 / 0.40 for ranks 1–3 / 4–10 / 11+.
- **Bug: the reranker cannot move the top fused hit down.** Rank 1 scores at least 0.75. Rank 2 scores at
  most 0.625 and rank 11+ at most about 0.64 (`hybrid-search.ts:196-205`). Checked by hand.
- **Rerank uses the wrong chunk.** At query time each document is re-chunked, and the chunk with the most
  query words is sent to the reranker. The chunk the vector search matched is dropped.
- A rerank score of exactly 0 counts as "no rerank" and gets the full rank score (`:200`).
- `query` returns a line number relative to the chunk, not the document (`mcp/tools/core.ts:171`), so
  `get path:line` lands on the wrong line.
- The query embedding always uses the EmbeddingGemma prompt format. If another embedding model is
  configured, queries are formatted wrongly (`search.ts:258`).
- The collection and active filters run after the vector KNN, so filtered queries return fewer hits.
- The search eval is weak: 6 documents, 18 queries, Hit@k with loose limits. Its "hybrid" is BM25 +
  vector only. Expansion and rerank are never measured, so their benefit is unproven.

### Storage and indexing

- Content-addressed: `content(hash, doc)` and `documents(collection, path, hash, active)`. Vectors are keyed
  by content hash, so unchanged documents are never embedded again. A changed document is embedded again in full.
- **Document IDs are the first 6 hex chars of the hash** (`store.ts:1511`), looked up with `LIKE 'x%' LIMIT 1`
  (`store.ts:2085-2090`). Collisions become likely at a few thousand documents. The page, section and slide
  caches use the same short ID, so two copies of one file in different collections share cache rows.
- No modification-time check: every update reads and hashes every file, and binary files are extracted
  again before the hash comparison (`backends/indexing.ts:57-63`). With MinerU cloud set, every update
  sends every PDF again.
- Partial embedding failures are not retried (only chunk 0 is checked). The model cache is pruned at
  random to 1,000 rows. Schema migrations run without a transaction.

### Document readers (MinerU additions)

- PDF text: providers tried in order: MinerU cloud, local MinerU VLM, PyMuPDF. **If `MINERU_API_KEY` is
  set, cloud is added first without asking** (`doc-reading-config.ts:160-165`). "Runs 100% locally" holds
  only for the defaults. The key is passed on the command line, so it shows in the process list.
- PDF outline: native bookmarks, or an LLM-built outline (vendored PageIndex). The LLM path reads a
  different key variable than the config writes, and errors are swallowed, so it likely fails silently.
- DOCX: sections only from styles named `Heading N` (misses localized style names); O(n²) element matching.
  PPTX: title, body and speaker notes per slide. `.doc` and `.ppt` are routed to readers that cannot open them.
- `doc_elements`: DOCX and PPTX tables only, extracted again on every call, cell text not HTML-escaped.
  PDF returns `NOT_CONFIGURED`.
- Citations: `doc_query` maps a chunk's character offset to a page, section or slide by binary search over
  cumulative offsets. Only the chunk start is used, so a chunk spanning two pages cites the first.
- Subprocess calls use `spawn` with an argument list, so no shell injection. There is a 100 MB output cap
  but no timeout.
- Errors are mostly `catch { continue }`, so extraction failures are invisible.

### Wiki tools (MinerU additions)

- `wiki_ingest` calls no model. It returns the source text (cut to 20k chars when over 50k), its outline,
  related wiki pages found by the source title, the category layout and suggested file names. The agent
  writes the pages.
- **It marks the source as ingested before any page is written** (`mcp/tools/wiki.ts:233-249`), and the tool
  claims to be read-only. If the agent stops, the next call says `already_ingested`.
- `doc_write` stays inside the collection folder (`index.ts:452-456`). Provenance is one row
  (wiki page, source file): no source hash, no page or line, nothing per claim.
- `wiki_lint` reports orphan pages, broken links, missing pages (a broken target linked from 2+ pages),
  hub pages, and stale pages. Staleness compares file modification times, not hashes, although the source
  hash is stored. Once the generated index exists, it links every page, so no page is ever an orphan.

### What this changes for us

- **Reranker (candidate 1) stays the top candidate, but their results prove nothing for it.** Their rerank is
  unmeasured and capped so it cannot change the top hit. If we try it: rerank the passage the search
  matched, let the reranker move rank 1, and keep only the margin rule (do not reorder when the reranker's
  lead is small).
- **New, small: typed sub-queries from the agent.** Their `query` tool accepts up to 10
  `{type: lex | vec | hyde, query}` items from the caller. The coding agent already rewrites queries, so
  `search_knowledge` could accept a keyword form and a meaning form in one call and fuse them, with no local
  LLM. Cheaper than server-side expansion. Test on the 20 tasks.
- **New, small: per-hit ranks in the search trace.** Our trace already reports `matchedBy`. Their `explain`
  mode also lists each hit's rank and score in each list and its RRF contribution. Useful for diagnosing failed queries, which AGENTS.md requires before changing retrieval.
- **Lint (candidate 2): copy the categories, not the method.** Use content hashes for staleness, and exclude
  generated index pages when counting links.
- **Confirms our choices:** full content hashes as IDs, build validation before activation, per-claim
  citations with a grounding check, and the default zero-egress rule.

## Reranker candidates and published scores (2026-12-11)

**Trial result:** MiniLM fused with the current order improved 10 of the 20 committed tasks and made none worse;
gte was no better and 9 times slower. [Reranker trial](../implementation-artifacts/verification/reranker-trial.md).

For candidate 1. Numbers are copied from each model's HuggingFace card. **They are not comparable across
models**: each card reranks results from a different first-stage search, and most cards give no setup.
Use them to choose what to try, not to predict our result.

| Model | Size | Licence | Max input | ONNX in repo | Scores on its card |
|---|---|---|---|---|---|
| cross-encoder/ms-marco-MiniLM-L6-v2 | 23M | Apache 2.0 | not stated (512 usual) | Yes | TREC DL19 nDCG@10 74.3; MS MARCO dev MRR@10 39.0; 1,800 docs/s on a V100 GPU. No BEIR or code scores. Trained on web search queries, English only. |
| BAAI/bge-reranker-base | 0.3B | MIT | 512 in examples | Yes | Chinese reranking only (C-MTEB avg 65.4). No English or code scores. |
| BAAI/bge-reranker-v2-m3 | 0.6B | Apache 2.0 | 512 in examples | No | BEIR results are images only. On Qwen's table: MTEB-Code 41.4. |
| Alibaba-NLP/gte-reranker-modernbert-base | 149M | Apache 2.0 | 8,192 tokens | Yes | BEIR 56.2 (list) or 56.7 (table), both on the card; **CoIR 80.0** (its own embedding model alone: 79.3); LoCo 90.7. English. |
| mixedbread-ai/mxbai-rerank-base-v2 / large-v2 | 0.5B / 2B | Apache 2.0 | "long context" | No | BEIR 55.6 / 57.5; "Code Search" 31.7 / 32.1 (dataset not named); 0.67 s / 0.89 s on an A100 GPU. |
| Qwen/Qwen3-Reranker-0.6B | 0.6B | Apache 2.0 | 32k | No | MTEB-R 65.8; **MTEB-Code 73.4** (bge-reranker-v2-m3: 41.4; 4B model: 81.2), all reranking the same top 100. LLM-based; scores are read from yes/no output. |

What this says:

- **Code is where general rerankers are weakest.** On Qwen's shared setup, bge-reranker-v2-m3 scores 41 on
  code against 73 for Qwen3-0.6B. The gte card shows its reranker adds only 0.7 points on CoIR over its own
  embedding search. A 2026 code-retrieval benchmark (CORE-Bench, arXiv 2606.11864) reports that off-the-shelf
  rerankers made code retrieval worse; that paper was seen only as a search summary, not read.
- Our passages are mostly prose (Javadoc text, articles, deck sections) with class names in them, so web-text
  rerankers may do better here than on pure code. Only our own tests can show this.
- **First trial: gte-reranker-modernbert-base.** It is small, has an ONNX file in its repo (it runs on our
  existing ONNX Runtime + tokenizer stack), takes our 2,000-character passages whole, has an Apache licence,
  and is the only candidate with a published CoIR score. Keep **MiniLM-L6** as a fast comparison.
  Qwen3-Reranker-0.6B scores best on code but needs its own ONNX conversion and LLM-style scoring, so try it
  only if gte helps but not enough.
- Run all of them through the same check: the 20 committed tasks, the idea own-question test and the control
  queries, plus CPU time per query.

## Sources

- https://github.com/opendatalab/MinerU, its releases page and docs (https://opendatalab.github.io/MinerU/reference/output_files/, https://opendatalab.github.io/MinerU/usage/tiers/)
- https://github.com/opendatalab/MinerU-Document-Explorer (README, docs/mcp.md, docs/architecture.md, docs/cli.md)
- https://github.com/opendatalab/MinerU-Popo, https://github.com/opendatalab/CiteVQA, https://github.com/opendatalab/MinerU-HTML, https://github.com/opendatalab/magic-html
- https://github.com/opendatalab/MinerU-Ecosystem, https://github.com/opendatalab/MinerU-Diffusion, https://github.com/opendatalab/mineru-vl-utils, https://github.com/opendatalab/PDF-Extract-Kit, https://github.com/opendatalab/AgenticOCR, https://github.com/opendatalab/OmniDocBench
- https://github.com/orgs/opendatalab/repositories
- MinerU2.5 paper: https://arxiv.org/abs/2509.22186
- Reranker model cards: https://huggingface.co/cross-encoder/ms-marco-MiniLM-L6-v2, https://huggingface.co/BAAI/bge-reranker-base, https://huggingface.co/BAAI/bge-reranker-v2-m3, https://huggingface.co/Alibaba-NLP/gte-reranker-modernbert-base, https://huggingface.co/mixedbread-ai/mxbai-rerank-base-v2, https://huggingface.co/mixedbread-ai/mxbai-rerank-large-v2, https://huggingface.co/Qwen/Qwen3-Reranker-0.6B
- CoIR: https://arxiv.org/abs/2407.02883; CORE-Bench: https://arxiv.org/pdf/2606.11864
