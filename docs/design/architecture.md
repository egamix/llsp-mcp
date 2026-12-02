# Luciad Knowledge — architecture

This is the text companion to the [interactive architecture](architecture.html). The
[roadmap](../roadmap.md) tracks delivery. The
[architecture spine](../../_bmad-output/planning-artifacts/architecture/architecture-luciad-mcp-2026-08-20/ARCHITECTURE-SPINE.md)
records design decisions.

## Ingestion today

1. **Convert PDF/PPTX separately.** The [Docling worker](../../tools/docling-convert/README.md)
   writes Markdown and conversion metadata before Java ingestion. Conversion uses downloaded
   models locally, outside the Gradle modules and serving process. Served Guide records retain
   the original source kind and page or slide citation.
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
   reloads retain the previous usable build.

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

## Sample and guide explanations

1. **Freeze context.** `prepare-context` retains samples, guides, source hashes and issues in a
   self-contained bundle. Launch roots, imports and supported configuration establish application
   membership. Explicit layouts can override grouping, and unmatched sources remain visible.
2. **Draft and check explanations.** The current coding agent reads selected sources and writes
   a draft. Offline CLI commands validate evidence, check API mentions against the catalog and
   report which applications and guide sections are covered, missing or stale.
3. **Publish approved explanations.** The remaining workflow records human approval, compiles
   reviewed explanations into the existing SQLite/Lucene build, and connects them to samples,
   guides and exact APIs. Compilation and serving remain offline. The roadmap gives the delivery
   order and tracks parked ideas such as automated providers and the operator webpage.

See the [preparation contract](../contracts/contextual-preparation.md) for formats and the
[server guide](../server-guide.md) for commands.

## Module boundaries

The [module map](../diagrams/luciad-module-map.svg) shows all twelve Gradle modules. `domain`
owns shared identities, records, evidence and preparation contracts. `cli` coordinates operations;
`config` supplies settings. `ingest-javadoc`, `ingest-examples` and `ingest-guides` produce knowledge;
`catalog-sqlite`, `search-lucene`, `retrieval` and `mcp` store and deliver it. Dependencies point
inward toward domain contracts. `embeddings-onnx` remains deferred. `ingest-trainings` is a retired
module shell; PDF/PPTX content takes the Docling → Markdown → Guide path instead.

## Opening the interactive view

Open [architecture.html](architecture.html) in a browser. Select an ingestion, serving or sample
explanations view with the navigation links. **Show all views** restores the full page. URL fragments
link directly to a view. All content remains readable without JavaScript and in print. Fonts are
system fallbacks so the diagrams need no network connection.
