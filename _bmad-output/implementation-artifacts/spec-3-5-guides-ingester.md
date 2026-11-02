---
title: 'Ingest allowlisted guide sections as cited, linked GUIDE records'
type: 'feature'
created: '2026-11-02'
status: 'in-review'
baseline_commit: '56c0de0ef3665a7c90bebca0ff49aae8612c80c1'
route: 'dispatch'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `cli ingest` accepts `--guides` but ignores it (`app/ingest-guides` is empty), so SDK guide articles (929 HTML pages under `docs/articles`) and the 9.1 converted decks (markdown) cannot be searched or followed to the Javadoc.

**Approach:** A guides ingester reads the allowlisted HTML and markdown files under `--guides`, splits each into sections, stores each section as a new `GUIDE` record with a truthful locator, and resolves the Luciad names it mentions against the catalog: exact names become links, ambiguous and unknown names are stored as explicit resolutions. The ingestion report lists what was selected, skipped and resolved.

## Boundaries & Constraints

**Always:**
- Allowlist file `guides-allowlist.txt` at the `--guides` root: one glob per line, relative to that root (`#` comments, blank lines ignored); only matching `.html`/`.md` files are read. No allowlist file: no GUIDE records, and the report says so.
- Source-faithful content: title, ordered prose, lists, tables, admonitions and code kept as `DocumentationPayload` blocks; notes from 9.1 kept as `NOTE` blocks labelled `notes`.
- One record per section, ID from `guideId(sdk, relativePath, sectionKey)`; same input, same IDs and hashes.
- Locator: SOURCE, the file's relative path, anchor = HTML heading id (absent for markdown), section = heading text, lines = markdown line range. Page/slide range kept as a `pages`/`slides` paragraph block.
- Name resolution never guesses: Javadoc links and fully qualified names resolve exactly; a simple name resolves only when exactly one catalog type has it; otherwise AMBIGUOUS or UNRESOLVED via `putResolution`.
- An empty or missing allowlist leaves the build identical to today's; a malformed file is a RECOVERABLE `EXAMPLES_WORKFLOWS` failure and the rest continue.

**Never:** No new tool, no new `RelationshipType`, no capability-list change, no `--guides` CLI change. No quality labels or technique tags (3.3), no source-kind field or filter (9.2), no 3.9 handoff (waits for 3.7). No network, no model.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| HTML article | `guide/x.html` with preamble + 3 `sect1` | 4 GUIDE records: preamble titled by the `<h1>`, one per h2; anchors from h2 ids; site nav, scripts, footer and hidden alerts dropped | N/A |
| Oversized HTML section | a `sect1` over the payload limits (Lucy user guide) | split at its `sect2` headings, each its own record | still too large → RECOVERABLE failure for that section only |
| Converted deck | 9.1 `.md` with header, `<!-- page: N -->` markers, `## ` headings | one record per `## ` section; `pages` block gives first–last page; header fields not stored as content | marker-only pages produce nothing |
| Notes | `<!-- notes -->`…`<!-- /notes -->` | `NOTE` block labelled `notes` in that section | unclosed notes → rest of the page is notes, warning recorded |
| Javadoc link | `<a href="…/reference/LuciadLightspeed/com/luciad/model/ILcdModel.html">` | EXACT `SEE_ALSO` link to that catalog record (member when the anchor matches a catalog record) | target not in catalog → UNRESOLVED |
| Simple name | `TLspShapeLayerBuilder` in prose or code | EXACT link if one catalog type has it | 0 → UNRESOLVED, >1 → AMBIGUOUS with candidates |
| Not allowlisted | file under `--guides` matching no glob | not read; counted as skipped | N/A |

</frozen-after-approval>

## Code Map

- `app/domain/.../KnowledgeRecord.java:11,35` -- add `GUIDE` to `RecordType` (last); add `guideId` like `exampleId` (`ContentHashes.digest("guide/1", …)`). `domain/Guide.java` is unused legacy; leave it.
- `app/ingest-examples/.../JavaExampleExtractor.java:146-160` (`add`) -- governance/scope defaults to copy: `AUTHORITATIVE_FACT`, `APPROVED`, `VERSION_SCOPED`.
- `app/ingest-guides/` -- new extractor(s) here (Jsoup for HTML; follow `ingest-javadoc` parsing style). `cli/build.gradle.kts:8` already depends on it.
- `app/cli/.../pipeline/ExamplesStage.java:22-93` -- template for `GuidesStage`; `IngestPipelineRunner.java:136-139` maps one stage per `PipelineStage`: run Examples then Guides under `EXAMPLES_WORKFLOWS` (do not add an enum value; it is the checkpoint contract).
- `app/cli/.../pipeline/RelationshipsStage.java:334-377` (`ResolutionIndex.resolve`) -- template for FQN/simple-name verdicts; `ReferenceResolution` + `RelationshipStore.putResolution` store them.
- `app/catalog-sqlite/.../SqliteDocumentationStore.java:22,83-88,165` -- accept GUIDE (no tuple, no symbol), include it in the orphan-content check.
- `RelationshipStore.java:63-68`, `SqliteRelationshipStore.java:203-228` -- generalise `putExampleLink` to allow GUIDE sources with `SEE_ALSO`; `SqliteCatalogStore.java:224-241` must accept GUIDE edge sources.
- `BoundedRelationshipTraversal.java:61,158`; `ReadTools.java:233,293,301,309` -- treat GUIDE like EXAMPLE as a relationship seed/node.
- `CitedRetrieval.java:152-158` -- every section locator must equal the record locator: one payload section per GUIDE record.
- `docs/contracts/common.schema.json:278`, `get_relationships.response.schema.json:80-87,186-200`, `ingestion-report.schema.json`, `CHANGELOG.md`, `sign-offs.json` -- additive GUIDE enum and a `guides` report object, following the EXAMPLE exemption precedent.
- `IngestionReport.java` -- add per-file guide coverage: sections stored, files skipped, names exact/ambiguous/unresolved.
- Do not change: capability lists (`IndexManifest.java:32` and five siblings), `tools/contracts/audit_ingestion.py` (already rejects EXAMPLE; separate fix).

## Tasks & Acceptance

**Execution:**
- [x] `app/domain/.../KnowledgeRecord.java` -- GUIDE type and `guideId` -- identity.
- [x] `app/ingest-guides/...` -- allowlist matcher, HTML and markdown section extractors, name finder -- parsing.
- [x] `app/ingest-guides/src/test/...` -- every matrix row with small synthetic HTML/markdown fixtures, plus determinism (two runs, same IDs and hashes).
- [x] `app/cli/.../pipeline/GuidesStage.java` + `IngestPipelineRunner.java` -- store, resolve, link, report -- pipeline.
- [x] `app/catalog-sqlite/...` stores and `BoundedRelationshipTraversal`, `ReadTools` -- accept and serve GUIDE.
- [x] `docs/contracts/*` + `IngestionReport.java` -- additive schema and report changes.
- [x] `app/cli/src/test/.../GuidesRoundtripTest.java` -- ingest a fixture folder; `search_knowledge`, `get_record`, `get_relationships` return the GUIDE records with complete citations; empty allowlist build equals the no-guides build.
- [x] `plugins/luciad/skills/luciad-sdk/SKILL.md`, `references/tools.md` -- document GUIDE records.

**Acceptance Criteria:**
- Given the 2024.0 Javadoc and an allowlist naming 5 real articles (one FAQ, one guide, one how-to, one tutorial, one with a Javadoc-linked code sample), when `cli ingest` → `publish-staged` → `activate` run, then `search_knowledge` finds each article by its title and `get_record` returns its sections with path, anchor and section in the citation.
- Given those records, when `get_relationships` is called on one, then its exact Javadoc links are listed, and the report shows the same counts of exact, ambiguous and unresolved names.
- Given a `--guides` folder with no allowlist file, when ingest runs, then the stored records and edges equal those of the same build with an empty `--guides` folder, and the report says no allowlist was found.

## Verification

**Commands:**
- `./app/gradlew -p app test` (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`) -- expected: all green.
- `python tools/contracts/verify_contracts.py` -- expected: pass.
- Fresh ingest into a clean root under `D:/tmp/luciad-test/3-5` with the 5-article allowlist, serve on a spare port, probe the three tools -- expected: as in the acceptance criteria.

## Review Triage Log

| # | Finding | Verdict | Route | Evidence |
|---|---------|---------|-------|----------|
| 1 | `GuideLinker` indexes catalog member anchors with `normalizeAnchor(anchor, "")`, so JDK 8 legacy constructor anchors (`TLcdX-java.lang.Iterable-`) never become `<init>(…)` and guide links to them fall back to the type | low | patch | 2024.0 Javadoc uses `<init>(…)` ids (checked `TLcdModelDescriptor.html`), but the ingester supports JDK 8 pages; the index side must use the same type name the lookup side uses. |
| 2 | `HtmlGuideExtractor.items()` / `definitions()` / admonitions flatten `listingblock` code inside `li`/`dd` into item text and drop lists nested more than one wrapper deep | medium | patch | 116 `<li>` elements with a `listingblock` across 48 real 2024.0 articles; code loses its CODE block, contradicting "code kept as blocks". |
| 3 | Container branch of `HtmlGuideExtractor.block()` emits `ownText()` before inline children, reordering mixed inline text | low | reject | 0 `<blockquote>` with inline markup in the 2024.0 articles; Asciidoctor wraps prose in `.paragraph > p`, handled earlier. Fix adds branches for a path not met in practice. |
| 4 | No tests for the new store guards (GUIDE source → SEE_ALSO only, non-empty evidence, GUIDE resolution validation) or for an allowlist file with no patterns | medium | patch | `GuidesRoundtripTest` only exercises the valid path and the missing-allowlist case. |
