---
title: 'read-tools/5: search hit summaries, smaller responses, parent text for thin subclass docs, Haiku test fixes, rerank each list's top hits, sample applications as a unit'
type: 'feature'
created: '2026-12-14'
status: draft
baseline_commit: 'd8df376'
route: 'dispatch'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/verification/5-9-compact-responses.md', '{project-root}/_bmad-output/planning-artifacts/response-cost-findings-2026-12-14.md', '{project-root}/_bmad-output/implementation-artifacts/verification/search-names-in-query-2026-12-14/report.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

Six parts. A, B and D are built together because they change the `read-tools/5` response pass (`CompactResponse`,
`ReadTools`) and the same `/4`-vs-`/5` check (`MvpConnectionTest`). C, E and F change ranking or the index; they are
built after A, B and D are checked, so that identical-hit-list check stays clean (owner, 2026-12-14/15: one spec).

**Part A, problem: search hits do not say what a record is.** A hit's `snippet` is a raw window of up to 512
characters, taken from the block that holds most query words and starting 80 characters before the first match
(`LuceneLexicalIndex.hit`). It shows why a record matched, not what the record is. On the 20 search tasks about 15%
of snippets are a signature followed by a list of type names, a sentence cut in the middle, or only a file path, for
example `public ALcyGXYNewControllerModel(TLcyCreateGXYLayerAction …)` / `TLcyCreateGXYLayerAction` /
`ILcyMapComponent`, or `config/lucy/map/mapoverview_addon_layer_control.cfg`. The agent then opens the record to
learn what it is for. Snippets are 26% of search bytes.

**Part A, approach (owner, 2026-12-14):** every search hit gets a `summary`: one sentence, taken from the record's
own text by fixed rules, that says what the record is. Under `read-tools/5` the summary replaces the `snippet`
(owner, 2026-12-14: replace, not add). This is what code search tools do (signature plus the doc's summary
sentence) and what Javadoc itself does: its summary is the first sentence of a description, found with a sentence
break iterator. Nothing is written by a model.

**Part B, problem: `get_record` and `check_symbols` carry text agents get nothing from.**
- Measured on 10 explanation records fetched with `includeContent` under `read-tools/5` (314,602 bytes):
  - Each cited source section has a 64-character hash as its ID (`dec5e6719bb6…8a64e35`), written twice: in
    `sections[].id` and in `record.citations[].sectionId`. 166 IDs, 12,367 bytes, 3.9%.
  - `source excerpt` paragraphs are 33.5% of the bytes. They are raw HTML from the guide pages: tags, links and
    indentation such as `<p>Layer factories to create <a href="../../../../reference/…`. Tags and leading spaces
    are 32% of that text, about 10% of the response.
- Measured on every response of Observer sites re-run (c) ([findings](../planning-artifacts/response-cost-findings-2026-12-14.md)):
  - `get_record` block links are 27-32% of `get_record` bytes. Each link repeats the path as its `label`, the
    response's `sdkVersion`, a 64-character `originalTarget`, and often the full locator of a section that is in the
    same response (6.8% + 3.5%).
  - `documentContentHash`, `pageContentHash` and `ordered: false` on every list block: 3.7%. No request takes the
    hashes back.
  - Other 64-character hashes (`sourceSha256`, `notesBaselineSha256`, picture `sha256`): 1.7%.
  - `check_symbols` `toImplement` repeats the declaring class on each member: 8.9% of `check_symbols` bytes.
  - 6 of 22 `get_record` results (50-99 KB) were spilled to files by the client, and the agent spent 7 shell calls
    reading them.

**Part C, problem: a subclass whose docs only name its parent cannot be found by task words.** Found in the
Haiku small-task test ([report](verification/haiku-small-2026-12-14/report.md)): across 5 plain phrasings of "let the
user click on the map to create an object", Lucy's `ALcyLspCreateControllerModel` and
`TLcyLspCreateControllerActiveSettable` are not in the top 100 hybrid hits. Their docs describe them only relative to
their parent: "Extension of ALspCreateControllerModel which has a currentLayer property." The task words are on the
parent ("Controller model used by the TLspCreateController for the retrieval of the layer on which an object should
be created …"). This is general: in random samples, 15 of 60 subclasses outside Lucy and 3 of 15 Lucy subclasses of
Lightspeed classes open with a sentence defined by the parent ("An implementation of ILcd2DEditableCircle that …",
"An ALspViewXYZWorldTransformation which …").

**Part C, approach (owner, 2026-12-14):** when a type's first sentence names its direct supertype, add that
supertype's first sentence to the type's search text (keyword and vector). Only matching changes; responses, snippets
and summaries still come from the record's own text. Prior art: Javadoc `{@inheritDoc}`, and document expansion in
retrieval. The rule uses only Java structure (supertype edges and the doc's first sentence), no names or packages.

**Part D, problem: four server gaps found in the Haiku small-task test** ([report](verification/haiku-small-2026-12-14/report.md)):
1. A `get_record` result of 61.9 KB was spilled to a file by the client; the agent's script to read it failed and it
   went on without the five records (the action bar tutorial and explanation among them). The server already pages
   `get_record` by `limits.responseBytes`, but the default is 1 MiB, far above the client's spill limit (between
   36.5 KB and 50.5 KB, measured in re-run (c)).
2. `javac` failed on an uncaught `TLcdOutOfBoundsException`. `check_symbols` had said `worldPoint2modelSFCT` is
   `EXACT`; the declared `throws` clause is in the stored signature and as a `THROWS_TYPE` edge, but the verdict does
   not carry it.
3. Two of 60 citations were wrong. Verdicts carry `selectedRecordId` but no path, so the agent rebuilt an ID-to-path
   table by grepping its own transcript (12 calls), mixed up a class and a member, and built one nested-class path
   from the class name.
4. The first `index_status` call had no `contractVersion`; a missing version means `read-tools/2`, and the call failed.

**Part D, approach:** fix each at the server, generally: a `/5` default response budget below the spill limit, the
declared `throws` clause and the record path on `EXACT` verdicts, and a missing `contractVersion` read as the newest.

**Part E, problem: fusion buries good keyword-only hits, and the reranker never sees them.** Measured on 20
everyday-word queries over 10 topics ([report](verification/haiku-small-2026-12-14/report.md), "The general gap"):
in 5 of them keyword search alone ranks the answer 1-12 and hybrid search drops it to 7-33 (12→30 for "Lucy let the
user click on the map to create a point", 10→33 for "Lucy add-on add a layer to the Lightspeed map component").
Reciprocal rank fusion with offset 60 scores a record found by both lists at middling ranks above one that a single
list ranks first (2/(60+40) = 0.020 against 1/(60+1) = 0.016). The reranker lifts the answer on 8 queries (17→8,
25→9, 12→4, 6→3), but it only scores the fused top 30 (`RERANK_WINDOW`), so answers fused past 30 are never shown
to it.

**Part E, approach (owner, 2026-12-15):** the reranker also scores each list's own top 10: its candidates are the
fused top 30 plus any record in the keyword top 10 or the vector top 10 that is not already among them. Prior art:
rerank the union of each retriever's top-k. The fusion itself is unchanged.

**Part F, problem: sample applications are served only in pieces.** A Luciad sample is a whole application
(launcher, add-ons, format, controller, configuration), but the server returns one class or method per record. The
grouping exists: the [sample catalogue](analysis/lightspeed-2024.0.07-catalogue/catalogue.md) (merged 2026-11-06)
puts all 2,038 Java files in 218 applications, 34 feature/helper groups and 62 shared-helper groups, from launchers,
imports, literal reflection and Lucy configuration, and ingest already reads the same membership from the analysis
batch's context (`SampleDescriptionLinks`, `units()`: `membership`, `application`, `entryHints`, `sharedSourceIds`).
It is used only to link sample cards to explanations. The served application records (the 218 sample cards from
`docs/samples.html` and their "application: …" explanations) carry no file list, and no file links to its
application. In the Observer runs the Lucy trajectory sample (14 files: add-on, Lightspeed format, create controller
model, format bar) is close to the task; all four MCP runs saw its files in results, only re-run (b) used it heavily,
and Haiku took neither its create controller nor its format. The roadmap lists "which files work together" under
"Detailed pages for all 218 sample applications"; it is not built. Sizes: own files per application median 3, max 84;
shared helper files median 212 (transitive), max 492. Every sample file response also starts with the same ~10-line
Luciad license comment.

**Part F, approach (owner, 2026-12-15):** serve the existing grouping. Each application gets a file list (an
outline); each sample file links to its application. Prior art: parent-document retrieval (find a small piece,
return the unit it belongs to), and a repository file tree in code search. No whole-application dump: the agent opens
the files it needs, with the part D paging.

**Part B, approach:** more `read-tools/5` compaction rules, in the same style as the existing ones (short record
IDs, left-out defaults). Nothing is lost: each value left out can be rebuilt from the rest of the response.

## Boundaries & Constraints

**Always, part A (search hits):**
- The summary comes from the record's first section, which `CitedRetrieval.verify` already reads. No extra reads,
  no reingest, no index change.
- Summary rules by record type:

  | Record | Summary |
  |---|---|
  | API (type or member) | First sentence of the first `description` block. None: the `signature` block. |
  | GUIDE (guide, pdf, slide deck) | First sentence of the first `text` paragraph or list item. |
  | EXAMPLE, sample source | First sentence of the `summary` block with HTML tags and comment markers removed. None or empty: the first non-blank code line. |
  | EXAMPLE, config file (`config/…`) | First sentence of the leading comment lines (`#`, `//`) of the `source` block. None: the existing summary line. |
  | EXPLANATION | First sentence of the `explanation` paragraph. |
  | NARRATIVE | First sentence of the first paragraph. |

- First sentence: `java.text.BreakIterator.getSentenceInstance(Locale.ENGLISH)`, as Javadoc uses. Whitespace
  collapsed. At most 240 characters; a longer sentence is cut at a word boundary and ends with `…`.
- Search hits carry `summary`. Under `/5` they have no `snippet`. The internal `/4` shape keeps `snippet` (search
  and the projection check still use the stored excerpt) and adds `summary`.
- A hit with no usable text for a summary keeps its `snippet` under `/5`, so every hit says something.
- Ranking, hits, counts, continuation tokens, linked records and every other tool are unchanged by part A.

**Always, part B (`/5`):**
- **Short section IDs.** A section ID that is 64 lowercase hex characters is given as its first 16 characters,
  wherever a section ID appears (`sections[].id`, `sectionId` in citations and search hits). Named IDs (`api`,
  `guide`, `explanation`, `example`, `subclasses`, …) are unchanged. `get_record` `sectionIds` accepts the
  16-character form as well as the full ID, under `/4` and `/5`.
- **Plain-text excerpts.** A block with label `source excerpt`, kind `PARAGRAPH`, whose text contains an HTML tag,
  is given as plain text:
  - block tags (`p`, `div`, `li`, `ul`, `ol`, `dl`, `dt`, `dd`, `h1`–`h6`, `tr`, `table`, `pre`, `blockquote`,
    `br`) become line breaks; other tags are removed;
  - entities are decoded (`&lt;`, `&gt;`, `&amp;`, `&quot;`, `&apos;`, `&nbsp;`, numeric);
  - spaces in each line are collapsed, lines trimmed, empty lines dropped.
  Code excerpts (kind `CODE`, from Java sources) and text without tags are unchanged: `<` in code is code. Link text
  is kept; link targets are dropped. The section's `locator` and citation still point at the source lines.
- **Block links** (`sections[].blocks[].links[]`):
  - `label` is left out when it equals the link's `locator.relativePath`;
  - `sdkVersion` is left out when it equals the response's `sdkVersion`;
  - `originalTarget` that is a 64-character section ID of the same record is given as 16 characters (the
    section-ID rule); one that is a record ID follows the short record ID rule (16 characters when no other record
    of the build starts with them);
  - `locator` is left out when `originalTarget` names a section of the same record and the link's locator equals
    that section's `/4` locator.
- **Hashes and defaults:** `documentContentHash` and `pageContentHash` are left out; a block's `ordered` is left out
  when false; `locator.original.sourceSha256`, `locator.original.notesBaselineSha256` and a picture's `sha256` are
  given as 16 characters.
- **`check_symbols` `toImplement`:** an object keyed by declaring type, each value the list of that type's member
  signatures in today's order, for example
  `{"com.luciad.lucy.format.ALcyFormat": ["createGXYLayerFactory()", "isModelOfFormat(ILcdModel)"]}`. Types keep
  the order of their first member.
- The server keeps building the `/4` response, checking it against the full schema, and then compacting it, as
  today. The tool output schemas given to MCP clients allow the `/5` shapes (`toImplement` as an object).
- `/4` is the internal checked shape and is used only by the project's own scripts (owner, 2026-12-14). It may
  change where that is simpler; it need not stay identical to today.

**Always, part C (search text):**
- Applies to API `TYPE` records only. Supertypes: the `EXTENDS_CLASS`, `EXTENDS_INTERFACE` and `IMPLEMENTS` edges
  from the type, SDK family, resolved.
- The type's first sentence (same `BreakIterator` rule as part A) must contain a supertype's simple name. If several
  supertypes are named, use each, in edge order. A supertype whose own first sentence is also defined by its parent is
  used as is: one level only, no chains.
- Added text: the supertype's first sentence, at most 240 characters by the part A cut rule.
- Keyword index: added as unstored prose text of the type's document (`LuceneLexicalIndex.project`). It never becomes
  a stored segment, so it can never be a snippet, an excerpt or a highlight.
- Vector index: appended to the passage that holds the type's description (`EmbeddingText.prepare`), after the
  type's own text. The embedding recipe string changes so the vectors of changed passages are recomputed; unchanged
  passages keep their saved vectors. Before any embed run, compare with the last manifest as usual.
- Ingest report: the number of types that got parent text.

**Always, part D:**
- `get_record` under `/5`: when the request gives no `limits.responseBytes`, the default is 32,768 bytes (was
  1,048,576). The existing paging applies unchanged: records that do not fit come back with `sectionContinuation` or
  `PAYLOAD_TOO_LARGE`, as today. A request that sets `limits.responseBytes` keeps its value. Other tools and `/4` keep
  today's default.
- `check_symbols`, `EXACT` verdict on a method or constructor: new `throws`, the types of the declared `throws`
  clause of the stored signature, in order, as qualified names where a `THROWS_TYPE` edge resolves them, else as
  written. Left out when the clause is empty. Javadoc `@throws` tags that are not in the clause are not listed.
- `check_symbols`, `EXACT` verdict: new `path`, the selected record's `locator.relativePath`, always given (one
  string; it is what a citation needs).
- A request without `contractVersion` is served as the newest version (`read-tools/5`). Requests that name a version
  are unchanged. Tests that relied on the old default name `read-tools/2` explicitly.
- `tools.md` (skill reference): `get_record` pages at 32 KB under `/5` and how to read the rest with
  `sectionContinuation`; cite `path` from verdicts; `throws` must be caught or declared.

**Always, part E (rerank candidates):**
- Hybrid search with a reranker only. Exact-symbol hits stay first and are not scored, as today.
- Candidates: the fused top 30 (non-exact, as today), then, in fused order, every record of the keyword top 10 and
  the vector top 10 that is not among them. At most 50 candidates.
- Order after reranking: today's rule (reciprocal rank of the candidate's place plus reciprocal rank of the model's
  score, offset 60), where an added candidate's place is its best rank in its own list (keyword or vector), not its
  fused place. The reranked candidates fill the first places after the exact hits; the rest of the fused order follows
  unchanged, without the added candidates.
- Time: the existing stop rule applies; candidates beyond the fused top 30 are scored last, so a stop keeps today's
  behavior for the top 30. The trace still reports a stopped rerank.
- The ranking recipe string (`rerank/…`) changes, so cached pages and repeat checks do not mix old and new orders.

**Always, part F (sample applications):**
- The application's record is its sample card (the `docs/samples.html` GUIDE record with `DESCRIBES_SAMPLE` to the
  launcher). Membership comes only from the analysis batch's context, the same input as the catalogue; nothing is
  regrouped, and a file whose membership is `UNASSIGNED` gets no application.
- Ingest adds one new edge type, `APPLICATION_FILE`, from the card to the file-level EXAMPLE record (the record of the
  file's top-level type) of every file the application owns: its launcher, its `APPLICATION` members (the
  launcher's card through `entryHints`, as `ownersByPath` does today) and the reused launch-package peers. Contextual,
  like `DESCRIBES_SAMPLE`; in `LinkedRecords` order right after `DESCRIBES_SAMPLE`. Evidence: the context's source ID.
- `get_record` on a card that has `APPLICATION_FILE` edges adds `application`: `files` in path order, each
  `{path, recordId, role, summary}` (role `LAUNCHER`, `OWN` or `REUSED`; summary by the part A rule for that file
  record), then `sharedFolders`: the folders of its `sharedSourceIds` with a file count each (for example
  `samples/common/` 42), not the files. Computed when served, from edges and stored records; the card's own content is
  unchanged, so its vectors are reused.
- Search and `get_record`: an EXAMPLE hit or record whose file has an application lists the card in `linked`
  (relation `APPLICATION_FILE`, direction `IN`), also for method-level records of that file (looked up through the
  file-level record of the same path).
- `/5`: a sample `CODE` block that starts with the SDK's license comment (a leading block comment containing
  "Copyright (c)" and "Luciad") leaves the comment out and gives `firstLine`, the first line shown. `/4` keeps it.
- `get_relationships` serves `APPLICATION_FILE` both ways with no change to its request.
- `tools.md`: from a sample hit, open its application (the linked card) to see which files work together.

**Never:** Model-written text. Query- or topic-specific rules. A summary that is not a substring (after whitespace
collapse and tag removal) of the record's stored text. In parts A and B: change stored records, the index, ingestion or the build, or
change search ranking or the projection check
(search reads stored text, not the compacted response). Drop words from an excerpt. Leave out a value that cannot be
rebuilt from the same response. Change the live server before the owner accepts the check.

## I/O & Edge-Case Matrix

**Part A:**

| Scenario | Input / State | Expected Output / Behavior |
|----------|--------------|---------------------------|
| API type | `ALcyLspFormat` hit | `summary`: "This class provides the basic support facilities for adding Lightspeed visualization for some data format to Lucy." |
| API member, no description | signature-only member | `summary` is the signature |
| Constructor | `ALcyGXYNewControllerModel(…)` | "Creates a new controller model that is capable of creating new layers for the given map." |
| Guide section | layer type providers, Model content types | first sentence of its first paragraph |
| Sample method | `createNewLayerActions` | Javadoc sentence without `<p>` or `*` |
| Config file | `mapoverview_addon_layer_control.cfg` | first sentence of its header comment; no comment: existing summary line |
| Explanation | lsp_formats explanation | its first sentence |
| Long sentence | over 240 characters | cut at a word, ends with `…` |
| Any hit, `/5` | summary found | `summary`, no `snippet` |
| Record with no usable text | empty blocks | no `summary`; `snippet` kept |

**Part B:**

| Scenario | Input / State | Expected Output / Behavior |
|----------|--------------|---------------------------|
| Explanation record, `/5` | hash section IDs | `sections[].id` and `citations[].sectionId` are 16 characters |
| Named section | `api`, `explanation` | unchanged |
| Fetch by short section ID | `sectionIds: ["dec5e6719bb649d5"]` | that section returned, under `/4` and `/5` |
| Fetch by full section ID | 64-character ID | unchanged behavior |
| HTML excerpt | `<p>Layer factories … <a href="…">layers</a> &amp; styles</p>` | `Layer factories … layers & styles` |
| List in excerpt | `<ul><li>A</li><li>B</li></ul>` | `A` and `B` on separate lines |
| Java excerpt | `List<String> names` (CODE) | unchanged |
| Markdown excerpt (PDF/PPTX guides) | no tags, `a < b` | unchanged |
| Link to a cited section of the same record | label = path, target = section hash, same locator | only `originalTarget` (16 characters) remains |
| Link to an API record | "API mention" note, target = record ID | `label` (the class name) and `locator` kept; `originalTarget` short; no `sdkVersion` |
| Link whose label differs from its path | Javadoc `see also` link | `label` kept |
| Link to a section, different locator | lines differ from the section's | `locator` kept |
| Record hashes | any FOUND record | no `documentContentHash`, `pageContentHash` |
| List block | `ordered: true` / `false` | kept / left out |
| `toImplement` | members of two types | object with two keys, members in order |
| `toImplement` empty or null | concrete type | left out, as today |

</frozen-after-approval>

## Code Map

- `app/retrieval/.../CitedRetrieval.java` -- `verify` (:384) reads sections from offset 0 to the hit's section;
  compute the summary from the first section there. `Item` record (:49) gains `summary` (`Optional<String>`).
- New `app/retrieval/.../RecordSummary.java` -- the summary rules as one pure function
  (record, first section) → `Optional<String>`; the sentence and cut helpers.
- `app/mcp/.../ReadTools.java` -- search item building (:155): add `summary`. `itemWithCitations` (:752) is shared with resolve/get; add the
  field for search only. `fetch` (:222) section filter: match a selected 16-character ID against the first 16
  characters of a 64-character section ID. `shortId` is already passed to `CompactResponse` for record IDs.
- `app/mcp/.../CompactResponse.java` -- the `/5` pass: section-ID, excerpt, link, hash/default rules next to the
  existing field rules; `toImplement` grouping in the existing `verdicts` post-pass; javadoc list of rules. Link
  rules need the record's sections (for target and locator) and the response's `sdkVersion`.
- `app/cli/.../preparation/ExplanationCompiler.java` -- read only: citation sections get their hash ID and
  `source excerpt` block (:198-202); links to cited sections (:231, label = path, target = section ID) and to API
  records (:142, target = record ID).
- `app/domain/.../DocumentationPayload.java` (:34) -- `Link(label, originalTarget, sdkVersion, locator)`.
- `docs/contracts/common.schema.json` (item, :445-492), `search_knowledge.response.schema.json`,
  `search_knowledge.example.json` -- `summary`; the MCP tool output schema for `check_symbols` -- `toImplement`
  object.
- `app/retrieval/src/test/...`, `app/mcp/src/test/.../CompactResponseTest.java` -- one test per matrix row.
- `app/cli/src/test/.../MvpConnectionTest.java` -- `sameValues`: a `/5` hit may leave out `snippet` when it has a
  `summary`; every part B value may be the compacted form of the `/4` one, and each
  left-out value must be rebuildable from the `/5` response.
- `docs/contracts/CHANGELOG.md` (new entry; read-tools/5 section), `plugins/luciad/skills/luciad-sdk/references/tools.md`
  (search `summary` instead of `snippet`, get_record `sectionIds`, check_symbols `toImplement` shape).
- `tools/response-size/measure.py`, `tools/compare-search/compare_search.py` -- the checks.
- Part D: `ReadTools.java` -- default `responseBytes` (:84) by contract version; `check_symbols` verdict building
  (:627) gains `throws` and `path` (the stored signature and `THROWS_TYPE` edges; `facts` already reads edges for the
  selected record); contract version default (:132, `LEGACY_INTERFACE`). `CompactResponse` keeps `path` and `throws`.
  `common.schema.json` / `check_symbols` output schema -- the two fields.
- Part F: `app/domain/.../RelationshipType.java` (new type, `contextual()`); `app/retrieval/.../LinkedRecords.java`
  (`ORDER`); `app/cli/.../pipeline/SampleDescriptionLinks.java` -- `explanationLinks` (:87) already maps each file to
  its card (`ownersByPath`), the edges are written by `write` (:51); `ReadTools.java` `fetch` (:221) for the outline;
  `KnowledgeRecord.exampleId(sdk, path, fqn, "")` for file-level record IDs; data:
  `analysis/lightspeed-2024.0.07-catalogue/catalogue.json` for the check only.
- Part E: `app/retrieval/.../CitedRetrieval.java` -- hybrid flow (:155-156) passes `lexical.hits()` and `near` to
  `rerank` (:292); `RERANK_WINDOW` (:73); the order rule (:325-333); recipe (:450).
- Part C: `app/search-lucene/.../LuceneLexicalIndex.java` -- `project` (:100) adds the parent text as unstored
  `prose`; `app/embeddings-onnx/.../EmbeddingText.java` -- `prepare` (:39) appends it to the description passage,
  `RECIPE` (:22) changes. The shared function needs the type's supertype edges and their first sentences at build
  time; `DocumentationSource` gives sections, edges come from the relationship store.

## Tasks & Acceptance

**Execution:**

Parts A, B and D first, then parts C and E:
- [ ] `RecordSummary.java` with unit tests for every part A matrix row -- the rules
- [ ] `CitedRetrieval` `Item.summary` from the first section in `verify` -- no extra reads
- [ ] `ReadTools`: `summary` on search hits; short `sectionIds` in `fetch`; `CompactResponse` leaves out `snippet`
  when `summary` is present
- [ ] `CompactResponse`: section-ID, excerpt, link, hash/default and `toImplement` rules, with unit tests for every
  part B matrix row
- [ ] Schemas, examples, client output schema for `toImplement`, CHANGELOG, `tools.md`; `MvpConnectionTest`
  `/4`-vs-`/5` rules -- the contract
- [ ] Check server on port 8767 against the live index copy: search checks; replay the `get_record` and
  `check_symbols` requests of re-run (c) under `/4` and `/5`; write `verification/5-9-smaller-responses.md`
- [ ] Part C: one shared function (type record, its supertype edges, first sentences) → added text, with unit
  tests (one supertype named, two named, none named, supertype unresolved, supertype also thin, cut at 240); used by
  `LuceneLexicalIndex.project` and `EmbeddingText.prepare`; recipe and ingest report updated
- [ ] Part C check: rebuild the index copy for port 8767 (keyword index and changed vectors only); run the queries
  below; write the results into the same note
- [ ] Part D: `/5` `get_record` default budget; `throws` and `path` on `EXACT` verdicts (schemas, `/4`-vs-`/5`
  rules, unit tests: method with one checked exception, none, a constructor, a type, an unresolved exception
  type); missing `contractVersion` → newest; `tools.md`
- [ ] Part E: `CitedRetrieval` -- `rerank` takes the keyword and vector lists; candidates and places as above;
  unit tests (added keyword-only candidate moves up, added candidate already in top 30 not doubled, exact hits
  untouched, 50-candidate cap, stop during the added candidates keeps the top-30 order)
- [ ] Part E check: the 20 everyday-word queries of the report, the 20 search tasks, the idea questions and the 130
  exact names on port 8767, live index copy; time per query, 4 concurrent clients as in the reranker check
- [ ] Part F: `APPLICATION_FILE` in `RelationshipType` and `LinkedRecords`; edges written in
  `SampleDescriptionLinks` (both `stage` and `relinkExplanations`); `application` outline and the linked card in
  `ReadTools`; license-comment rule in `CompactResponse`; schemas, examples, `tools.md`; unit tests (launcher, own,
  reused, unassigned file, method-level hit, card without files, license comment present and absent)
- [ ] Part F check: `ingest --reuse` into the port 8767 index copy; outline and links compared with `catalogue.json`
- [ ] `docs/roadmap.md`, `5-9-compact-responses.md` note, `sprint-status.yaml` -- record

**Acceptance Criteria:**
- Given the 20 search tasks, the 42 agent queries with names and the 130 exact names, when they run on the check
  server, then every hit list is identical to the live server's (same records, same order).
- Given every hit of the 20 tasks and the 42 queries, then each `summary` is a substring of the record's stored text
  after whitespace collapse and tag removal, and is at most 241 characters.
- Given the 20 tasks, when `measure.py` runs with `read-tools/5`, then the average search response is smaller than
  today's 8,321 bytes, and the note gives the new figure.
- Given 60 hits drawn at random (fixed seed) from the 20 tasks and 42 queries, then the note lists record type, old
  snippet and new summary side by side, with a count of summaries that do not say what the record is. The owner
  judges the result.
- Given the same 10 explanation records, when fetched under `/5`, then the response is at least 10% smaller than
  today's 314,602 bytes.
- Given the 22 `get_record` requests of re-run (c) replayed under `/5`, then their total is at least 15% smaller than
  today's `/5` (offline: 15.7% from the link, hash and ID rules alone), and the note lists how many of the six
  results over 50 KB fall under 36.5 KB.
- Given the 10 `check_symbols` requests of re-run (c), then their total is at least 8% smaller (offline: 8.9%).
- Given every explanation record that an agent fetched in the 14b and 14c reruns, then each `/5` excerpt contains
  every word of the `/4` excerpt's visible text, in order.
- Given a short section ID returned under `/5`, when passed back in `sectionIds`, then `get_record` returns that
  section.
- Part D: given the 22 `get_record` requests of re-run (c) and the 10 of the Haiku run replayed under `/5` without
  `limits`, then no response is over 32,768 bytes, and every record and section of the 1 MiB answer is reachable by
  following `sectionContinuation` (the note counts the extra calls).
- Part D: given `TLcdDefaultModelXYZWorldTransformation#worldPoint2modelSFCT(ILcdPoint,ILcd3DEditablePoint)`, then the
  verdict has `throws: ["com.luciad.util.TLcdOutOfBoundsException"]`; given the 10 `check_symbols` requests of re-run
  (c), then every `EXACT` verdict has a `path` equal to its record's `locator.relativePath`, and the note gives the
  size change.
- Part D: given `index_status` with no `contractVersion`, then it answers as `read-tools/5`.
- Part F: given all 218 cards, then each card's `LAUNCHER`, `OWN` and `REUSED` files equal the catalogue's
  `entryPoints`, `exclusiveMemberSourceIds` and `reusedMemberSourceIds` for that application (the note lists any
  difference with its cause); the 175 unassigned files have no application.
- Part F: given the "Lucy trajectory creation" card, then the outline lists its 14 files with roles and summaries;
  given a search hit on `TrajectoryCreateControllerModel#create(ILspView,…)`, then `linked` holds the card.
- Part F: outline size median at most 3 KB and largest under 32 KB under `/5`; the note lists both.
- Part F: given every sample file fetched in the 14b and 14c reruns, then each `/5` code block has no license comment
  and its `firstLine` points at the first line shown.
- Given the A+B+D build, before parts C, E and F, the identical-hit-list check above passes.
- Part E: given the 20 everyday-word queries, then none ranks its answer lower than today's live rank, and at least 3
  of the 5 buried answers (live 8, 10, 30, 33, 13) improve; the note gives every rank before and after.
- Part E: given the 20 search tasks and the idea questions, then judged relevance in the top 10 does not drop (as in
  the reranker check, `rerank_trial.py servers`); the 130 exact names keep the same first hit.
- Part E: median and 95th-percentile search time, 1 and 4 clients, within 20% of today's; the stop rate of the
  reranker is reported.
- Part C: given the 5 create phrasings of the Haiku report, then `ALcyLspCreateControllerModel` or
  `TLcyLspCreateControllerActiveSettable` reaches the top 10 on at least 3 of them (today: none in the top 100).
- Part C: given 10 types drawn at random (fixed seed) from those that got parent text, each with one plain query
  written from its parent's first sentence before the build, then the note lists each type's rank before and after;
  the type improves on at least 6 of 10.
- Part C: given the 20 search tasks and the 42 agent queries with names, then the note lists every hit list that
  changed; no record that was in a task's top 5 leaves its top 10. The 130 exact names keep the same first hit.
- Full test suite passes.

## Design Notes

Why the summary replaces the snippet: the snippet only shows where query words occur, the matched words are not
marked in the response, and most order comes from vectors and the reranker (rerun (c): 150 of 184 hits matched by
words and vector, 21 exact names, 12 vector only), so it rarely says why a hit ranks where it does. An agent that
needs the matching passage reads it with `get_record` and the hit's section ID. Why first section only: `verify` already reads it, so the
cost is CPU, not I/O. Why `BreakIterator`: Javadoc uses it for its own summary sentence, so API summaries match what
developers see in the generated docs.

Why 16 characters for IDs: the same length as short record IDs. A section ID only has to be unique within its
record, which has at most a few dozen sections, so a 16-character prefix of a SHA-256 cannot clash in practice;
`fetch` still compares against the record's own sections only. Record IDs in `originalTarget` use the existing
uniqueness-checked rule, since they are looked up across the build. File hashes (`sourceSha256`, …) are
provenance, not lookup keys, so a prefix is enough to compare two answers.

Why in the response and not at ingest: the stored excerpt and links are the cited evidence and are used by search
and the projection check; `/4` keeps them as stored.

Why part C adds text instead of linking records: search hits already list linked records, including subclasses,
but only once the parent is a hit, and only from the parent; a query that names the task reaches neither record when
the subclass carries no task words. Why one level and the first sentence only: it closes the "Extension of X" gap
without letting long parent docs outweigh the subclass's own text. Why not in the response: the text is not the
subclass's own evidence, and citations must point at the record that says it.

Open question for review: whether a sample's summary should prefer its linked official sample description
(`DESCRIBES_SAMPLE`) over its Javadoc comment; that needs a graph read per hit and is left out.

Left out (they drop information, see the findings): search linked records, links on "API mention" notes, a `brief`
option for `check_symbols`. The wrong `TLcyXMLAddOnLoader` usage rule is a separate bug.

## Verification

**Commands:**
- `app/gradlew -p app test` (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`) -- expected: all tests pass
- `python tools/response-size/measure.py --url http://127.0.0.1:8767/mcp --contract read-tools/5 --out …` -- expected: average search size reported, below 8,321 bytes
- old/new hit comparison as in `verification/search-names-in-query-2026-12-14` -- expected: identical hit lists
- replay and size script against port 8767 -- expected: part B acceptance numbers

## Parked (owner, 2026-12-15): response format from academic and vendor work

Not part of this build. Measure and test before any spec.
- **Per-node graph text** for `linked` lists and `get_relationships`: each record followed by its neighbours,
  instead of one JSON object per edge. Google Research, "Talk like a Graph" (ICLR 2024,
  [arXiv 2310.04560](https://arxiv.org/abs/2310.04560)): the graph encoding changed results by 4.8-61.8%; the
  "incident" (per-node) encoding did best on most tasks.
- **Table form for uniform lists** (search hits, `check_symbols` verdicts). Microsoft Research, "Table Meets LLM"
  (WSDM 2024, [arXiv 2305.13062](https://arxiv.org/abs/2305.13062v4)): accuracy depends on the table format.
- **Field selection** (as GraphQL / OData `$select`): the agent asks only for the fields it reads.
- Already done in this spec or `/5`: listing linked records once by ID (as JSON:API compound documents), and an
  extractive one-sentence summary (part A, the RECOMP kind of compression). Not suitable: word-dropping compression
  such as Microsoft's LLMLingua, which would change cited text.
- Test on Haiku as well as Sonnet: He et al., "Does Prompt Formatting Have Any Impact on LLM Performance?"
  ([arXiv 2411.10541](https://arxiv.org/abs/2411.10541)) found no format best everywhere, with smaller models
  swinging up to 40%.
- First step when picked up: size savings of the first two on the re-run (c) responses, offline.
