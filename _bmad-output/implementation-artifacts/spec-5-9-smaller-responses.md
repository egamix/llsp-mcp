---
title: 'read-tools/5: search hit summaries and smaller get_record and check_symbols responses'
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

Two parts, built together because both change the `read-tools/5` response pass (`CompactResponse`, `ReadTools`) and
the same `/4`-vs-`/5` check (`MvpConnectionTest`).

**Part A, problem: search hits do not say what a record is.** A hit's `snippet` is a raw window of up to 512
characters, taken from the block that holds most query words and starting 80 characters before the first match
(`LuceneLexicalIndex.hit`). It shows why a record matched, not what the record is. On the 20 search tasks about 15%
of snippets are a signature followed by a list of type names, a sentence cut in the middle, or only a file path, for
example `public ALcyGXYNewControllerModel(TLcyCreateGXYLayerAction …)` / `TLcyCreateGXYLayerAction` /
`ILcyMapComponent`, or `config/lucy/map/mapoverview_addon_layer_control.cfg`. The agent then opens the record to
learn what it is for. Snippets are 26% of search bytes.

**Part A, approach (owner, 2026-12-14, option C):** every search hit gets a `summary`: one sentence, taken from the
record's own text by fixed rules, that says what the record is. Under `read-tools/5` the `snippet` becomes a short
window around the matched words and is left out when the summary already shows it. This is what code search tools
do (signature plus the doc's summary sentence) and what Javadoc itself does: its summary is the first sentence of a
description, found with a sentence break iterator. Nothing is written by a model.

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
- `summary` is added to search hits under `read-tools/4` and `read-tools/5` (additive, optional field). `/4`
  `snippet` is unchanged (512 characters).
- `read-tools/5` `snippet`: at most 200 characters of the current excerpt, starting at a word boundary up to 60
  characters before the first highlight (the excerpt start when there is none), cut at a word boundary, with `…`
  where text was cut. Left out when, after whitespace is collapsed, it is contained in the summary or the summary
  is contained in it.
- Ranking, hits, counts, continuation tokens, linked records and every other tool are unchanged by part A.

**Always, part B (`/5` only):**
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

**Never:** Model-written text. Query- or topic-specific rules. A summary that is not a substring (after whitespace
collapse and tag removal) of the record's stored text. Change stored records, the index, ingestion or the build.
Change `/4` responses other than adding `summary` to search hits. Change search ranking or the projection check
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
| `/5` snippet inside summary | match is in the summary sentence | no `snippet` field |
| `/5` vector-only hit | no highlights | first 200 characters of the excerpt |
| Record with no usable text | empty blocks | no `summary` field |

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
| `/4` request | any | identical to today, except `summary` on search hits |

</frozen-after-approval>

## Code Map

- `app/retrieval/.../CitedRetrieval.java` -- `verify` (:384) reads sections from offset 0 to the hit's section;
  compute the summary from the first section there. `Item` record (:49) gains `summary` (`Optional<String>`).
- New `app/retrieval/.../RecordSummary.java` -- the summary rules as one pure function
  (record, first section) → `Optional<String>`; the sentence and cut helpers.
- `app/mcp/.../ReadTools.java` -- search item building (:155): add `summary`; for `/5` replace `snippet` with the
  window from `i.highlights()`, or leave it out. `itemWithCitations` (:752) is shared with resolve/get; add the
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
- `app/cli/src/test/.../MvpConnectionTest.java` -- `sameValues`: a `/5` snippet may be a window of the `/4` one or
  absent when the summary covers it; every part B value may be the compacted form of the `/4` one, and each
  left-out value must be rebuildable from the `/5` response.
- `docs/contracts/CHANGELOG.md` (new entry; read-tools/5 section), `plugins/luciad/skills/luciad-sdk/references/tools.md`
  (search `summary` and `/5` snippet, get_record `sectionIds`, check_symbols `toImplement` shape).
- `tools/response-size/measure.py`, `tools/compare-search/compare_search.py` -- the checks.

## Tasks & Acceptance

**Execution:**
- [ ] `RecordSummary.java` with unit tests for every part A matrix row -- the rules
- [ ] `CitedRetrieval` `Item.summary` from the first section in `verify` -- no extra reads
- [ ] `ReadTools`: `summary` on search hits; `/5` snippet window and omission; short `sectionIds` in `fetch`
- [ ] `CompactResponse`: section-ID, excerpt, link, hash/default and `toImplement` rules, with unit tests for every
  part B matrix row
- [ ] Schemas, examples, client output schema for `toImplement`, CHANGELOG, `tools.md`; `MvpConnectionTest`
  `/4`-vs-`/5` rules -- the contract
- [ ] Check server on port 8767 against the live index copy: search checks; replay the `get_record` and
  `check_symbols` requests of re-run (c) under `/4` and `/5`; write `verification/5-9-smaller-responses.md`
- [ ] `docs/roadmap.md`, `5-9-compact-responses.md` note, `sprint-status.yaml` -- record

**Acceptance Criteria:**
- Given the 20 search tasks, the 42 agent queries with names and the 130 exact names, when they run on the check
  server, then every hit list is identical to the live server's (same records, same order).
- Given every hit of the 20 tasks and the 42 queries, then each `summary` is a substring of the record's stored text
  after whitespace collapse and tag removal, and is at most 241 characters.
- Given the 20 tasks, when `measure.py` runs with `read-tools/5`, then the average search response is no larger than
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
- Given `/4`, then responses on the 20 tasks' searches and fetches are identical to today's except for `summary` on
  search hits.
- Full test suite passes.

## Design Notes

Why a separate `summary` field and not a longer snippet: the two answer different questions (what is this record;
why did it match), and agents can read the first alone. Why first section only: `verify` already reads it, so the
cost is CPU, not I/O. Why `BreakIterator`: Javadoc uses it for its own summary sentence, so API summaries match what
developers see in the generated docs.

Why 16 characters for IDs: the same length as short record IDs. A section ID only has to be unique within its
record, which has at most a few dozen sections, so a 16-character prefix of a SHA-256 cannot clash in practice;
`fetch` still compares against the record's own sections only. Record IDs in `originalTarget` use the existing
uniqueness-checked rule, since they are looked up across the build. File hashes (`sourceSha256`, …) are
provenance, not lookup keys, so a prefix is enough to compare two answers.

Why in the response and not at ingest: the stored excerpt and links are the cited evidence and are used by search
and the projection check; `/4` keeps them as stored.

Open question for review: whether a sample's summary should prefer its linked official sample description
(`DESCRIBES_SAMPLE`) over its Javadoc comment; that needs a graph read per hit and is left out.

Left out (they drop information, see the findings): search linked records, links on "API mention" notes, a `brief`
option for `check_symbols`. The wrong `TLcyXMLAddOnLoader` usage rule is a separate bug.

## Verification

**Commands:**
- `app/gradlew -p app test` (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`) -- expected: all tests pass
- `python tools/response-size/measure.py --url http://127.0.0.1:8767/mcp --contract read-tools/5 --out …` -- expected: average search size reported, not above 8,321 bytes
- old/new hit comparison as in `verification/search-names-in-query-2026-12-14` -- expected: identical hit lists
- replay and size script against port 8767 -- expected: part B acceptance numbers
