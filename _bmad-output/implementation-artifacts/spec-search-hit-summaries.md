---
title: 'Search hits say what each record is: a summary line plus a short match window'
type: 'feature'
created: '2026-12-14'
status: draft
baseline_commit: 'd8df376'
route: 'dispatch'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/verification/search-names-in-query-2026-12-14/report.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A search hit's `snippet` is a raw window of up to 512 characters, taken from the block that holds most
query words and starting 80 characters before the first match (`LuceneLexicalIndex.hit`). It shows why a record
matched, not what the record is. On the 20 search tasks about 15% of snippets are a signature followed by a list of
type names, a sentence cut in the middle, or only a file path, for example
`public ALcyGXYNewControllerModel(TLcyCreateGXYLayerAction …)` / `TLcyCreateGXYLayerAction` / `ILcyMapComponent`, or
`config/lucy/map/mapoverview_addon_layer_control.cfg`. The agent then opens the record to learn what it is for.

**Approach (owner, 2026-12-14, option C):** every search hit gets a `summary`: one sentence, taken from the record's
own text by fixed rules, that says what the record is. Under `read-tools/5` the `snippet` becomes a short window
around the matched words and is left out when the summary already shows it. This is what code search tools do
(signature plus the doc's summary sentence) and what Javadoc itself does: its summary is the first sentence of a
description, found with a sentence break iterator. Nothing is written by a model.

## Boundaries & Constraints

**Always:**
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
- Ranking, hits, counts, continuation tokens, linked records and every other tool are unchanged.

**Never:** Model-written text. Query- or topic-specific rules. A summary that is not a substring (after whitespace
collapse and tag removal) of the record's stored text. Change the live server before the owner accepts the check.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| API type | `ALcyLspFormat` hit | `summary`: "This class provides the basic support facilities for adding Lightspeed visualization for some data format to Lucy." | N/A |
| API member, no description | signature-only member | `summary` is the signature | N/A |
| Constructor | `ALcyGXYNewControllerModel(…)` | "Creates a new controller model that is capable of creating new layers for the given map." | N/A |
| Guide section | layer type providers, Model content types | first sentence of its first paragraph | N/A |
| Sample method | `createNewLayerActions` | Javadoc sentence without `<p>` or `*` | N/A |
| Config file | `mapoverview_addon_layer_control.cfg` | first sentence of its header comment | no comment: existing summary line |
| Explanation | lsp_formats explanation | its first sentence | N/A |
| Long sentence | over 240 characters | cut at a word, ends with `…` | N/A |
| `/5` snippet inside summary | match is in the summary sentence | no `snippet` field | N/A |
| `/5` vector-only hit | no highlights | first 200 characters of the excerpt | N/A |
| Record with no usable text | empty blocks | no `summary` field | N/A |

</frozen-after-approval>

## Code Map

- `app/retrieval/.../CitedRetrieval.java` -- `verify` (:384) reads sections from offset 0 to the hit's section;
  compute the summary from the first section there. `Item` record (:49) gains `summary` (`Optional<String>`).
- New `app/retrieval/.../RecordSummary.java` -- the rules above as one pure function
  (record, first section) → `Optional<String>`; the sentence and cut helpers.
- `app/mcp/.../ReadTools.java` -- search item building (:155): add `summary`; for `/5` replace `snippet` with the
  window from `i.highlights()`, or leave it out. `itemWithCitations` (:752) is shared with resolve/get; add the
  field for search only.
- `app/mcp/.../CompactResponse.java` -- no change expected; the window is built in `ReadTools`, which knows the
  highlights.
- `docs/contracts/common.schema.json` (item, :445-492), `search_knowledge.response.schema.json`,
  `search_knowledge.example.json`, `docs/contracts/CHANGELOG.md`.
- `plugins/luciad/skills/luciad-sdk/references/tools.md` -- search section: what `summary` and the `/5` snippet are.
- `app/cli/src/test/.../MvpConnectionTest.java` -- `sameValues`: `/5` `snippet` may be a window of the `/4` one or
  absent when the summary covers it.
- `tools/response-size/measure.py`, `tools/compare-search/compare_search.py` -- the check.

## Tasks & Acceptance

**Execution:**
- [ ] `RecordSummary.java` with unit tests for every matrix row -- the rules
- [ ] `CitedRetrieval` `Item.summary` from the first section in `verify` -- no extra reads
- [ ] `ReadTools` `summary` on search hits; `/5` snippet window and omission -- the response
- [ ] Schemas, examples, CHANGELOG, `tools.md`; `MvpConnectionTest` `/4`-vs-`/5` rule -- the contract
- [ ] Check server on port 8767 against the live index copy; write `verification/search-hit-summaries.md` -- evidence
- [ ] `docs/roadmap.md` -- record

**Acceptance Criteria:**
- Given the 20 search tasks, the 42 agent queries with names and the 130 exact names, when they run on the check
  server, then every hit list is identical to the live server's (same records, same order).
- Given every hit of the 20 tasks and the 42 queries, then each `summary` is a substring of the record's stored text
  after whitespace collapse and tag removal, and is at most 241 characters.
- Given the 20 tasks, when `measure.py` runs with `read-tools/5`, then the average search response is no larger than
  today's 8,321 bytes, and the report gives the new figure.
- Given 60 hits drawn at random (fixed seed) from the 20 tasks and 42 queries, then the verification note lists
  record type, old snippet and new summary side by side, with a count of summaries that do not say what the record
  is. The owner judges the result.
- Given `read-tools/4`, then `snippet` equals today's and `summary` is the only new field.

## Design Notes

Why a separate `summary` field and not a longer snippet: the two answer different questions (what is this record;
why did it match), and agents can read the first alone. Why first section only: `verify` already reads it, so the
cost is CPU, not I/O. Why `BreakIterator`: Javadoc uses it for its own summary sentence, so API summaries match what
developers see in the generated docs. Open question for review: whether a sample's summary should prefer its
linked official sample description (`DESCRIBES_SAMPLE`) over its Javadoc comment; that needs a graph read per hit
and is left out of this spec.

## Verification

**Commands:**
- `app/gradlew -p app test` (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`) -- expected: all tests pass
- `python tools/response-size/measure.py --url http://127.0.0.1:8767/mcp --contract read-tools/5 --out …` -- expected: average search size reported, not above 8,321 bytes
- old/new hit comparison as in `verification/search-names-in-query-2026-12-14` -- expected: identical hit lists
