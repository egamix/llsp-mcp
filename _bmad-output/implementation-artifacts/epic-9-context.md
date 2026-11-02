# Epic 9 Context: PDF and Slide-Deck Conversion into Guides

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Make the owner's PDF and slide-deck material (currently two Luciad training decks exported as PDF, with and without notes) searchable by coding agents through the existing six MCP tools. A docling conversion step runs before ingest and writes markdown into the guides input folder; the guides ingester stores each section as a `Guide` record that cites its source file and page or slide and links the Luciad names it mentions to the catalog. This replaced an earlier design with a separate `Training` record type, training tools and a network-enabled ingest image. The material is for purely internal team use (owner, 2026-10-30).

## Stories

- Story 9.1: Convert PDF and PPTX files to guide markdown with docling
- Story 9.2: Ingest converted documents as cited, linked Guide records
- Story 9.3: Package the conversion step and its models for the offline host

## Requirements & Constraints

- Conversion runs before ingest, outside the Java ingest and serve paths. Ingest reads only the markdown and contains no Python or docling.
- Ingest and serve make zero network calls. Conversion also runs with networking disabled, from docling models downloaded once on a machine with internet access; a missing model fails with a clear error naming the model and the download command.
- One markdown file per source file. Each records the source file, its SHA-256, the docling version and model identifiers, and a page or slide range per section.
- The markdown is the frozen source of record: downstream record IDs and content hashes come from it, never from re-running docling. An unchanged source file (same hash) is not converted again and its markdown stays byte-identical.
- Unreadable or malformed files are recorded in a conversion report with path and reason; the remaining files are still converted.
- Converted sections become `Guide` records carrying a source kind (`guide`, `pdf`, `slide-deck`) set from the input file type, shown in results and filterable in search.
- Citations give the source file and page or slide range, never a fabricated anchor.
- Luciad names in text, tables and code blocks resolve against the catalog with the same exact keys as other records; unresolved or OCR-damaged names stay explicit unresolved references, never guessed. The ingestion report counts resolved and unresolved names per source file.
- No new MCP tool and no new record type.

## Technical Decisions

- Docling is pinned (spike used 2.145.0 on Python 3.13; PyTorch CPU build is sufficient at about 2.7 s/page).
- The conversion worker lives outside the Gradle build and ships separately from the serving image; it never runs `cli ingest` and is never composed with `serve`. The serving image stays free of Python, docling and models.
- Records go through the same catalog store and two-pass linking as every other record type; deterministic identity and hashing rules apply unchanged.
- Spike findings to design for: docling collapses code-block line breaks (the PDF text layer keeps them); notes in the "with notes" PDFs are mixed into slide text and can be separated by diffing against the plain PDF (page counts match); screenshot-only slides yield no text; nested bullets flatten; HTML entities and stray slide numbers appear; slides contain API typos (for example `TLcyBingMapsAddon`).
- Notes are informal annotations and must be labelled separately from slide text, at lower trust.

## Cross-Story Dependencies

- 9.2 depends on 9.1's markdown format and on Story 3.5 (the guides ingester, not yet built), which must accept markdown with the 9.1 header and page/slide markers.
- 9.3 depends on 9.1 and on Story 8.1 (serving image) for the image-content check.
- Container hygiene defaults (non-root, read-only inputs) apply to the worker image as to the serving image.
