# Epic 9 Context: PDF and Slide-Deck Conversion into Guides

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Make the owner's PDF and PPTX material searchable by coding agents through the existing six tools. A separate offline Docling step converts the material to frozen Markdown; the guides ingester retains source sections as cited, catalog-linked Guide records. This replaces the retired Training record type, training tools and network-enabled ingestion image. All of the owner's PDF/PPTX material remains in scope. Source ingestion also supplies retained document evidence to the separate contextual-analysis workflow, without making extracted source and generated explanations interchangeable.

## Stories

- Story 9.1: Convert PDF and PPTX files to guide markdown with docling
- Story 9.2: Ingest converted documents as cited, linked Guide records
- Story 9.3: Package the conversion step and its models for the offline host

## Requirements & Constraints

- Conversion precedes Java ingestion and runs outside both ingestion and serving. Java consumes the resulting Markdown only. Ingestion and serving contain no Python, Docling or models and make no outbound network calls.
- Docling models may be downloaded once on a connected machine and carried to the offline host. Conversion runs with networking disabled. A missing model produces a clear diagnostic identifying the model and one-time download command; no implicit download or network fallback is allowed.
- Conversion writes one Markdown file per source file. Its header retains the original source file, SHA-256, Docling version and model identifiers. Page or slide ranges remain attributable to sections. Unchanged source files are skipped and their Markdown stays byte-identical. Unreadable or malformed inputs are reported individually while the remaining inputs continue.
- Frozen Markdown is the downstream source of record. Record identities and content hashes are computed from that retained artifact, never by re-running conversion. Ordinary deterministic identity, persistence, compatibility and verification rules still apply.
- Converted sections retain titles, ordered text, tables and code. Each is a Guide record citing the original source file and truthful page or slide range. A fabricated HTML anchor cannot substitute for a deck/page locator.
- Every Guide record carries its input-derived source kind: `guide`, `pdf` or `slide-deck`. Results display that distinction, and common knowledge search can filter by it.
- Luciad names in prose, tables and code resolve against the indexed Javadoc using the same exact resolution keys as other content. Exact matches link to catalog records; unknown, ambiguous or OCR-damaged names remain explicit resolution outcomes rather than guessed API identities. The ingestion report identifies sections and resolved/unresolved names per source file so damage and partial coverage remain visible.
- Search, fetch and relationship traversal use existing tools and stores. No Training record, training-specific tool, concept tool or vector dependency is introduced.
- Converted guides preserve provenance, source kind, surrounding selected document context and informal-notes distinctions for contextual analysis. Notes must not be relabelled as official slide guidance. Source extraction and analysis/approval/failure coverage are separate outcomes; extraction alone does not claim completion of the enriched workflow.

## Technical Decisions

The conversion worker is outside the Gradle build and ships separately from the serving image. It never runs `cli ingest` and is never composed with `serve`. Its model bundle has SHA-256 checksums for offline transport. The ordinary air-gap bundle requires converted Markdown or a built index, not the worker. Serving-image validation checks the absence of Python, Docling and models. Existing container hygiene applies: non-root execution and read-only proprietary inputs.

Guide records follow the same canonical catalog and two-pass linking discipline as other records. Original source and exact Javadoc evidence remain authoritative for their respective claims. Broad technique tags, inferred practice approval and extra relationship/tool vocabularies cannot be introduced as a shortcut for contextual explanations. Schema, identity and tool-contract changes require the usual version/changelog treatment and technical review; planning authorization does not by itself ratify a new contract.

Contextual preparation is owned by Stories 3.7-3.11. Explicitly configured paid-agent or local/self-hosted providers may be contacted only during preparation; provider settings and credentials are operator-owned, never MCP inputs. Deterministic compilation and serving consume frozen, validated, approved knowledge offline. Analysis-only changes do not require Docling reconversion, and Story 9.3 remains limited to conversion packaging rather than provider packaging.

## Cross-Story Dependencies

- Story 9.2 depends on completed conversion output from 9.1 and the guides ingester from 3.5. The guides path accepts 9.1 provenance headers and page/slide markers.
- Story 9.2 hands retained converted sections and provenance to 3.9 under the contextual contracts established by 3.7. Source ingestion and enrichment remain separately reported; full orchestration belongs to 3.11.
- Story 9.3 depends on 9.1 and on 8.1 for verification of serving-image contents. It supplies the worker/model packaging required for offline-host deployment.
- Epic 9 is scheduled with content delivery ahead of remaining Epic 6 hardening. The current delivery guidance places 9.2 before deployment-focused 9.3; unrelated evaluation and release gates remain in force.
