# Luciad Knowledge — architecture

Updated 2026-11-03. This is the text companion to the
[interactive architecture](architecture.html). It distinguishes implemented behavior from the
approved contextual-ingestion plan. The [roadmap](../roadmap.md) tracks delivery; the
[architecture spine](../../_bmad-output/planning-artifacts/architecture/architecture-luciad-mcp-2026-08-20/ARCHITECTURE-SPINE.md)
records design decisions, including targets that are not all implemented.

## Ingestion today

1. **Convert PDF/PPTX separately.** The [Docling worker](../../tools/docling-convert/README.md)
   writes Markdown and conversion metadata before Java ingestion. Conversion uses downloaded
   models locally; the worker is outside the Gradle modules and serving process. Story 9.1 is
   complete. Full source-kind and page/slide citations in served Guide records (9.2), and offline
   worker/model packaging (9.3), remain planned.
2. **Parse local sources.** Javadoc produces versioned API identities and documentation.
   Java samples produce searchable examples and API usage links. The guide ingester accepts
   allowlisted HTML and converted Markdown, preserving headings, instructions, code, lists,
   tables and notes. Source extraction and linking report partial or unresolved content.
   No sample code is compiled or executed during ingestion.
3. **Build knowledge deterministically.** SQLite holds records and typed relationships;
   Lucene supplies exact and keyword/BM25 retrieval. Relationships do not require a separate
   graph database. Embedding/vector search remains deferred.
4. **Publish and activate.** `cli publish-staged` validates and publishes an immutable build;
   `cli activate` selects it. Serving validates a replacement before switching readers. Failed
   reloads retain the previous usable build. Full build-hardening, rollback/retention tooling,
   backups and release packaging remain roadmap work.

The proposed serving/conversion container split is a packaging target. The Python conversion
worker exists; two packaged production images have not shipped.

## Serving today

The coding agent uses the plugin skill and six read-only MCP tools over loopback HTTP or stdio:

| Tool | Purpose |
|---|---|
| `search_knowledge` | Find relevant stored knowledge with exact and lexical retrieval. |
| `resolve_symbol` | Resolve an API reference using the versioned catalog. |
| `get_record` | Read a stored record and its evidence. |
| `get_relationships` | Follow stored typed relationships. |
| `check_symbols` | Check proposed API references against the catalog. |
| `index_status` | Inspect the loaded knowledge build and coverage. |

Retrieval reads the selected immutable SQLite/Lucene build. Search relevance does not prove an
API exists; catalog resolution establishes API identity and exposes uncertainty. The coding
agent writes application code and runs the project's compiler and tests outside this service.
Serving performs no model/provider calls and needs no provider credentials.

There are no separate `search_api`, `search_concepts` or training tools. The old interactive
view's network-enabled training-ingest mode and vector-search flows have been replaced because
they misrepresented the current system and agreed direction.

## Context preparation: implemented foundation

Story 3.7 is complete. `context/1` and `analysis-package/1` were technically owner-ratified on
2026-11-03. See the [preparation contract](../contracts/contextual-preparation.md).

```powershell
cli prepare-context --samples <install>/samples --out <preparation-dir> --sdk-version <version>
```

The enclosing `samples` root includes the launch index; ordinary example ingestion uses
`samples/src`. Preparation freezes source files and metadata in a self-contained digest-named
bundle. It retains package/import structure, application membership, shared-source hints,
source hashes and explicit issues. Retained evidence remains readable if the installation moves.

Current grouping uses launch-index application roots and package layout, with explicit root
overrides for other layouts. Coverage can be partial; unmatched sources remain unassigned.
Import-reachability grouping is planned before Story 3.9 and is not implemented by 3.7.
Freezing context does not analyze an application, approve model output or publish knowledge.
Guide descriptors exist in the format; this CLI currently prepares sample sources.

## Contextual enrichment: approved plan, not implemented

Stories 3.8–3.11 extend normal sample/guide ingestion so agents can retrieve what a guide teaches
and how a complete application implements a concept across files and APIs.

1. **Analyze frozen context** using a configurable paid coding-agent adapter (such as Codex or
   Claude) or a local/self-hosted LLM adapter (including LiteLLM/Ollama options). Planned source
   coverage includes sample applications, guides, and converted PDF/PPTX documents.
2. **Produce grounded candidates** containing concepts, implementation explanations, multiple
   source spans, API mentions, provider provenance and partial-coverage issues. The model
   explains existing structure; directory/package context supplies grouping.
3. **Review a frozen batch.** The corpus owner approves derived explanations before publication.
   A structurally valid approval object alone does not establish publication authority.
4. **Compile approved knowledge deterministically.** Resolve API mentions through the catalog;
   retain ambiguous and unresolved mentions explicitly. Exact API links, source associations
   and model interpretations keep distinct meanings. Store concepts and explanations in the
   existing SQLite/Lucene build and retrieve them through the same six tools.
5. **Integrate the resumable workflow** so incomplete analysis, provider failures and pending
   review remain visible rather than silently publishing incomplete interpretations.

Only preparation may call the configured provider. Deterministic knowledge compilation and
serving stay offline. Knowledge compilation means building records and indexes, not compiling
or running SDK samples. No new graph database, vector service or runtime LLM is required.

## Separate deferred webpage

Feature 11 is a personal local ingestion console and knowledge viewer: choose/save source
folders, inspect material types, trigger Docling conversion as a separate step, operate ingestion
and inspect progress/failures. Browse stored knowledge through a searchable list and a focused,
expandable relationship graph with shared selection and details.

It operates the existing backend. It is deferred, unimplemented and not a prerequisite for
contextual ingestion. It does not introduce a visual pipeline designer.

## Module boundaries

The [module map](../diagrams/luciad-module-map.svg) shows all twelve Gradle modules. `domain`
owns shared identities, records, evidence and preparation contracts. `cli` coordinates operations;
`config` supplies settings. `ingest-javadoc`, `ingest-examples` and `ingest-guides` produce knowledge;
`catalog-sqlite`, `search-lucene`, `retrieval` and `mcp` store and deliver it. Dependencies point
inward toward domain contracts. `embeddings-onnx` remains deferred. `ingest-trainings` is a retired
module shell; PDF/PPTX content takes the Docling → Markdown → Guide path instead.

## Opening the interactive view

Open [architecture.html](architecture.html) in a browser. Select an ingestion, serving or planned
enrichment view with the navigation links; **Show all views** restores the full page. URL fragments
link directly to a view. All content remains readable without JavaScript and in print. Fonts are
system fallbacks so the diagrams need no network connection.
