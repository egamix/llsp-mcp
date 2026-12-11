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
| Reading one document | `get_record` with bounded sections, continuation cursor | `doc_toc`, `doc_read` by line range or heading, `doc_grep`, `doc_query`, `doc_elements` |
| API correctness | `resolve_symbol`, `check_symbols` against the Javadoc catalogue (matches the jars) | None |
| Links | Typed graph: USES_TYPE, CALLS, CONSTRUCTS, DESCRIBES_SAMPLE, IDEA_* and more | Markdown links forward and back |
| Model-written knowledge | Ideas and explanations with cited claims, grounding check, approval state, topic hierarchy | Agent writes wiki pages with `doc_write`; `wiki_lint` finds orphan pages, broken links, stale pages |
| Pictures | Kept, described, embedded, linked to their page | Tables/figures/equations listed per document; no descriptions |
| Citations | Source file, line, section, page or slide | Path:line, heading, docid; no page regions |
| Evidence of quality | 20-task search comparison, idea own-question tests, pilots | None published; 29 commits, v1 April 2026 |

## Worth taking

Ranked by expected value. Each needs the usual check: the 20 committed search tasks, the idea
own-question test and the control queries, on the same build.

1. **Rerank the fused results with a cross-encoder.** A small model scores each (query, passage) pair
   directly, over the top 30–50 fused hits only. This is a general fix for the known search gaps: 5 of 20
   tasks where neither mode finds the expected source, pictures losing to text on the same subject by a
   small margin, and the hand-tuned topic boost for explanations. Use Document-Explorer's weighted blend
   (trust the fused rank more in the top 3, the reranker more further down) so good top hits cannot be
   pushed out. The enriched-passages trial (2026-12-08) showed that re-ranking every query can break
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

## Sources

- https://github.com/opendatalab/MinerU, its releases page and docs (https://opendatalab.github.io/MinerU/reference/output_files/, https://opendatalab.github.io/MinerU/usage/tiers/)
- https://github.com/opendatalab/MinerU-Document-Explorer (README, docs/mcp.md, docs/architecture.md, docs/cli.md)
- https://github.com/opendatalab/MinerU-Popo, https://github.com/opendatalab/CiteVQA, https://github.com/opendatalab/MinerU-HTML, https://github.com/opendatalab/magic-html
- https://github.com/opendatalab/MinerU-Ecosystem, https://github.com/opendatalab/MinerU-Diffusion, https://github.com/opendatalab/mineru-vl-utils, https://github.com/opendatalab/PDF-Extract-Kit, https://github.com/opendatalab/AgenticOCR, https://github.com/opendatalab/OmniDocBench
- https://github.com/orgs/opendatalab/repositories
- MinerU2.5 paper: https://arxiv.org/abs/2509.22186
