---
title: '5.9: smaller read-tools/5 responses, clear errors, better search ranking'
type: 'feature'
created: '2026-12-14'
status: done
baseline_commit: 'd8df376'
route: 'dispatch'
review_loop_iteration: 2
context: ['{project-root}/_bmad-output/implementation-artifacts/verification/5-9-compact-responses.md', '{project-root}/_bmad-output/planning-artifacts/response-cost-findings-2026-12-14.md', '{project-root}/_bmad-output/implementation-artifacts/verification/search-names-in-query-2026-12-14/report.md', '{project-root}/_bmad-output/implementation-artifacts/verification/haiku-small-2026-12-14/report.md', '{project-root}/_bmad-output/implementation-artifacts/review-spec-5-9-2026-12-15.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Scope: one task, one list

Owner, 2026-12-15: "its all the same task". Everything for 5.9 is in this one spec, on branch
`5-9-smaller-responses`. The separate drafts `spec-5-9-stage-2-ranking-and-applications.md` and
`spec-5-11-response-cuts-and-error-messages.md` are folded in here, with their texts unchanged, and deleted.

**What is done and what is left, in build order.**

| # | Work | State |
|---|---|---|
| 1 | Search hit summaries (part A), smaller `get_record` and `check_symbols` (part B), fixes from the 2026-12-14 Haiku run (part D) | Built 2026-12-15, not merged. Open: part B's `check_symbols` target (at least 8% smaller than live) was missed, 1.4% larger, and is met with part H (10.5%); the `get_record` size checks re-run 2026-12-16 on the full build, pass. **Owner accepted the 60-hit summary sample 2026-12-16**, after the summary was changed to skip Javadoc's "Description copied from" note |
| 2 | More `/5` cuts (part H) | Built 2026-12-15, not merged. The stage 1 Haiku run's 33 requests 22.8% smaller (target 20%); part B's `check_symbols` target now met (10.5%, target 8%). Haiku run on this build 2026-12-16: compiles first try, 63 of 63 names `EXACT`, 34 calls, 27% fewer bytes, 7 `get_record` calls against 6 (H2 stays) |
| 3 | Error messages that say what is wrong (part G) | Built 2026-12-15, not merged |
| 4 | Rerank each list's own top hits (part E) | Built 2026-12-16, not merged. Gate and time checks pass; **target missed**: 1 of 5 buried answers moved up (needs 3), see the note. Re-judged 2026-12-16 (314 pairs): no gain or loss in judged relevance with any reranker. **Owner kept E 2026-12-16 despite the missed target** |
| 5 | Parent text for subclass docs that only name their parent (part C) | Built 2026-12-16, not merged. Embedded 2026-12-16 (build `b-b2348036`, 1,253 passages). **Target missed**: 1 of 5 create phrasings in the hybrid top 10 (needs 3); gate fails on 1 name query; no change in judged relevance. **Owner kept C 2026-12-16 despite the missed target and the gate** |
| 6 | Sample applications as a unit (part F) | Built 2026-12-16, not merged. Passes on the real context and a copy of the live catalog; `ingest --reuse` of the live bundle gives a catalog identical to the full ingest (2026-12-16) |

The branch is merged when the owner accepts. The live server is changed only after that. **Owner accepted 2026-12-16; merged into `master` the same day. The live server is not yet changed.**

**Gate after item 1 (passed 2026-12-15).** On the stage 1 build, the 20 search tasks, the 42 agent queries with
names and the 130 exact names give the same records in the same order as the live server. Those hit lists are saved
as the baseline (`verification/5-9-smaller-responses/baseline-hits/`). Items 2 and 3 must keep them unchanged. Item 4
(E) is checked against them; item 5 (C) on the build with E; item 6 (F) on the build with E and C.

**Terms.** "The stage 1 build" is item 1 as built on the branch. "The note" is
`verification/5-9-smaller-responses.md`, where every check writes its results. "Re-run (c)" is the Observer sites
re-run of 2026-12-14 ([report](verification/rerun-2026-12-14c/report.md)); "the Haiku run" is the small Observer
task of 2026-12-14 ([report](verification/haiku-small-2026-12-14/report.md)); "the stage 1 Haiku run" is the same
task run by Haiku 5.5 on the stage 1 build on 2026-12-15 (33 MCP calls, 262,527 response bytes, compiled with no
errors; transcript `local/haiku-2026-12-15/stage1.jsonl`, report `local/haiku-2026-12-15/result.md`). "Left out"
means the field is absent from the `/5` response. All checks use a check server with a copy of the live index, and
every script names its `contractVersion` explicitly. Agent-facing text (`tools.md`, `SKILL.md`, server
instructions) names `read-tools/5` only.

**Never (all parts).** Do not write text with a model. Do not add query- or topic-specific rules. Do not leave out a
value that cannot be rebuilt from the same response, except where part H records the owner's decision. Do not drop
words from cited text, summaries, `usageRules` or `members`. Do not change the live server before the owner accepts
the checks.

---

## Part A: one-sentence summary on search hits (built 2026-12-15)

**Problem.** A hit's `snippet` is a raw window of up to 512 characters from the block with the most query words,
starting 80 characters before the first match (`LuceneLexicalIndex.hit`). It shows where words matched, not what the
record is. On the 20 search tasks about 15% of snippets are a signature followed by type names, a sentence cut in the
middle, or only a file path (for example `config/lucy/map/mapoverview_addon_layer_control.cfg`). Snippets are 26% of
search bytes.

**Decision (owner, 2026-12-14).** Every hit gets a `summary`: one sentence from the record's own text, chosen by fixed
rules. Under `/5` it replaces the `snippet`. This is what Javadoc does for its own summary line, and what code search
tools show next to a signature. Nothing is written by a model.

**Rules.**
- Source: the record's first section, which `CitedRetrieval.verify` already reads. No extra reads, no reingest, no
  index change.
- By record type:

  | Record | Summary | Example |
  |---|---|---|
  | API (type or member) | First sentence of the first `description` block; none: the `signature` | `ALcyLspFormat`: "This class provides the basic support facilities for adding Lightspeed visualization for some data format to Lucy." |
  | GUIDE (guide, PDF, slide deck) | First sentence of the first `text` paragraph or list item | |
  | EXAMPLE, sample source | First sentence of the `summary` block; none or empty: the first code line that is not blank and not a comment | `createNewLayerActions`: its Javadoc sentence without `<p>` or `*` |
  | EXAMPLE, config file (`config/…`) | First sentence of the leading comment lines (`#`, `//`) that are not a license comment; none: the existing summary line | |
  | EXPLANATION | First sentence of the `explanation` paragraph | |
  | NARRATIVE | First sentence of the first paragraph | |

- **Normalising** (used for the summary and for its check): HTML tags removed; `{@link X}`, `{@linkplain X label}`,
  `{@code X}` and `{@literal X}` replaced by their label or `X`; comment markers (`/**`, `*`, `//`, `#`) removed;
  whitespace collapsed.
- **First sentence:** `BreakIterator.getSentenceInstance(Locale.ENGLISH)` on the normalised text, as Javadoc does,
  except that a break directly after "e.g.", "i.e.", "etc.", "vs." or "Fig." is not a sentence end.
- **Length:** at most 240 characters counted with `String.length()`, including the `…` that ends a sentence cut at
  a word boundary.
- **Usable text:** after normalising, the sentence has a letter, is at least 3 characters, and is not the record's
  path or name. A hit without usable text keeps its `snippet` under `/5`, so no hit is empty.
- `/4` keeps `snippet` and adds `summary`. Ranking, hits, counts, continuations and linked records are unchanged.

**Files.** New `app/retrieval/.../RecordSummary.java` (one pure function: record, first section →
`Optional<String>`). `CitedRetrieval.java`: `verify` (:384) computes it; `Item` (:49) gains `summary`.
`ReadTools.java`: search items (:155) carry it; `itemWithCitations` (:752) is shared with resolve and get, so add it
for search only. `CompactResponse.java`: leaves out `snippet` when `summary` is present. Schemas:
`common.schema.json` (item, :445-492), `search_knowledge.response.schema.json`, `search_knowledge.example.json`.

**Tasks.**
- [ ] `RecordSummary` with one unit test per table row, plus: no description, `e.g.` in the first sentence, a
  leading `{@link}`, a sentence over 240 characters, a config file whose first comment is a license, no usable text
- [ ] `verify` sets `summary`; search hits carry it; `/5` leaves out `snippet` when it is present

**Acceptance.**
- Every hit of the 20 tasks and 42 queries: the `summary`, without a trailing `…`, is a substring of the record's
  normalised stored text, and is at most 240 characters.
- `measure.py` on the 20 tasks under `/5`: average search response below today's 8,321 bytes.
- 60 hits drawn at random (seed 59) from the 20 tasks and 42 queries: the note lists record type, old snippet and new
  summary side by side, and counts summaries that do not say what the record is. The owner judges.
- Extra `get_record` calls: the note gives calls per task of re-run (c) and the Haiku run as a baseline. If a later
  run shows more than 20% more `get_record` calls per task, the owner decides whether to give back the `snippet` for
  hits whose matching section is not the first.

**Why.** The snippet does not mark the matched words, and most of the order comes from vectors and the reranker
(re-run (c): 150 of 184 hits matched by words and vector, 21 exact names, 12 vector only), so it rarely explains a
hit's place. An agent that needs the matching passage reads it with `get_record` and the hit's section ID. The first
section only: `verify` already reads it.

---

## Part B: smaller `get_record` and `check_symbols` under `/5` (built 2026-12-15)

**Problem.** Measured under `/5`:
- 10 explanation records (314,602 bytes): 64-character section IDs written twice are 3.9%; `source excerpt`
  paragraphs are raw HTML, and their tags and indentation are about 10% of the response.
- Re-run (c), all responses ([findings](../planning-artifacts/response-cost-findings-2026-12-14.md)): block links are
  27-32% of `get_record` bytes (each repeats the path as `label`, the response's `sdkVersion`, a 64-character
  `originalTarget`, often a locator of a section in the same response); `documentContentHash`, `pageContentHash` and
  `ordered: false` are 3.7%; other 64-character hashes 1.7%; `toImplement` repeats the declaring class on each
  member, 8.9% of `check_symbols` bytes. The client spilled 6 of 22 `get_record` results (50-99 KB) to files.

**Decision.** More `/5` rules in the style of the existing ones. Each value left out can be rebuilt from the same
response.

**Rules (`/5` only unless stated).**
- **Short section IDs.** A 64-hex section ID is given as its first 16 characters wherever it appears
  (`sections[].id`, `sectionId` in citations and hits). Named IDs (`api`, `explanation`, `example`, …) are unchanged.
  If two sections of one record share their first 16 characters, both are given in full.
- **`sectionIds` lookup** (`/4` and `/5`): an exact match on a named or full ID first; otherwise a 16-hex value
  selects the record's one section whose ID starts with it. No match: nothing is selected, as today for an unknown
  ID. A value that matches two or more sections selects none; the server never returns such a value, because
  clashing sections are given in full.
- **Plain-text excerpts.** A `PARAGRAPH` block labelled `source excerpt` that contains an HTML tag (pattern
  `</?[A-Za-z][A-Za-z0-9]*(\s[^>]*)?/?>`, so `a<b` and `List<String>` in prose are not tags) is given as plain text:
  - `p`, `div`, `li`, `ul`, `ol`, `dl`, `dt`, `dd`, `h1`–`h6`, `tr`, `table`, `blockquote`, `br` become line breaks;
    `td` and `th` are joined with ` | `; text inside `pre` keeps its spaces and line breaks; `script` and `style`
    are dropped with their content; other tags are removed and their text kept (link text stays, link targets go);
  - valid named and numeric entities are decoded; invalid or unknown ones are left as written;
  - outside `pre`, spaces in each line are collapsed, lines trimmed, empty lines dropped.
  `CODE` blocks and text without tags are unchanged. The section's `locator` and citation are unchanged.
- **Block links** (`sections[].blocks[].links[]`):
  - `label` is left out when `locator` is present and `label` equals `locator.relativePath` exactly;
  - `sdkVersion` is left out when it equals the response's `sdkVersion`;
  - `originalTarget`: a 64-hex section ID of this record is shortened by the section-ID rule; a record ID by the
    short record ID rule; anything else is unchanged;
  - `locator` is left out only when `originalTarget` names a section of this record, that section is in this same
    response, and the locator equals that section's locator. Otherwise the link is kept whole.
- **Hashes and defaults:** `documentContentHash` and `pageContentHash` are left out (continuations read them from
  the store, not from the response); `ordered` is left out when false; `sourceSha256`, `notesBaselineSha256` and a
  picture's `sha256` are given as 16 characters (provenance, not lookup keys).
- **`check_symbols` `toImplement`:** an object keyed by the qualified name of the declaring type, each value that
  type's member signatures in today's order, for example
  `{"com.luciad.lucy.format.ALcyFormat": ["createGXYLayerFactory()", "isModelOfFormat(ILcdModel)"]}`. Types appear
  in the order of their first member. Empty or null: left out, as today. The MCP output schema allows the object.
- The server still builds the `/4` response, checks it against the full schema, then compacts it. `/4` is the
  internal checked shape, used only by the project's scripts (owner, 2026-12-14), and may change where simpler.
- The shape changes (`toImplement`, no `snippet`) are listed in `CHANGELOG.md` with the date, as a change to
  `read-tools/5`.

**Cases.**

| Case | Input | `/5` output |
|---|---|---|
| HTML excerpt | `<p>Layer factories … <a href="…">layers</a> &amp; styles</p>` | `Layer factories … layers & styles` |
| List | `<ul><li>A</li><li>B</li></ul>` | `A` and `B` on separate lines |
| Table | `<tr><td>a</td><td>b</td></tr>` | `a | b` |
| `pre` | `<pre>  int x;\n  y();</pre>` | indentation kept |
| Not a tag | `if a<b then` | unchanged |
| Java excerpt | `List<String> names` (CODE) | unchanged |
| Link to a cited section in this response | label = path, same locator | only `originalTarget` (16 characters) |
| Same link, section not in this response | target section paged out or not selected | link kept whole (short `originalTarget`) |
| Link to an API record | "API mention" note | `label` and `locator` kept; `originalTarget` short; no `sdkVersion` |
| Short section ID passed back | `sectionIds: ["dec5e6719bb649d5"]` | that section, under `/4` and `/5` |
| Unknown short ID | 16-hex, no match | no section selected, as today |
| Two sections share 16 characters | clash within one record | both IDs given in full |
| `toImplement` | members of two types | object with two keys, members in order |

**Files.** `CompactResponse.java` (section-ID, excerpt, link, hash and default rules next to the existing field
rules; `toImplement` in the `verdicts` post-pass). `ReadTools.java` `fetch` (:222) section lookup.
`ExplanationCompiler.java` (read only: citation sections :198-202, links :142 and :231).
`DocumentationPayload.java` (:34) `Link`. `MvpConnectionTest.java` `sameValues`: expands each `/5` value back with
an explicit inverse (short ID → matches the `/4` ID; plain text → equals the `/4` text after the same conversion)
and fails on any other difference, with one negative test.

**Tasks.**
- [ ] `CompactResponse` rules with one unit test per case row
- [ ] `fetch` section lookup with prefix, not-found and ambiguous cases
- [ ] Schemas, examples, `check_symbols` output schema, `CHANGELOG.md`, `tools.md`; `MvpConnectionTest` inverses
- [ ] Replay the 22 `get_record` and 10 `check_symbols` requests of re-run (c) under `/4` and `/5`; new script
  `tools/response-size/excerpt_words.py` for the excerpt word check

**Acceptance.**
- The same 10 explanation records under `/5`: at least 10% smaller than 314,602 bytes.
- The 22 `get_record` requests of re-run (c) under `/5`: at least 15% smaller in total than today's `/5` responses
  (offline estimate 15.7%). The note lists how many of the six results over 50 KB are now under 36.5 KB.
- The 10 `check_symbols` requests: at least 8% smaller (offline 8.9%).
- Every explanation record fetched in the 14b and 14c re-runs: the `/5` excerpt holds every word of the `/4`
  excerpt's visible text, in order. Visible text: text nodes outside `script` and `style`, read with Python's
  `html.parser` (script `tools/response-size/excerpt_words.py`).
- A short section ID returned under `/5` and passed back in `sectionIds` returns that section.

**Why.** 16 characters is the short record ID length; a section ID only has to be unique within its record, and a
clash is handled by giving both in full. The excerpt and links are converted in the response, not at ingest, because
the stored text is the cited evidence used by search and the projection check.

---

## Part D: fixes from the Haiku run (built 2026-12-15)

**Problem and rule, one per gap.**

1. **Large results spilled.** A 61.9 KB `get_record` result was spilled to a file; the agent's script failed and it
   went on without five records. The server pages `get_record` by `limits.responseBytes`, but the default is 1 MiB,
   above the client's spill limit (36.5-50.5 KB, re-run (c)).
   **Rule:** under `/5`, with no `limits.responseBytes`, the default is 32,768 bytes (UTF-8 bytes of the final `/5`
   JSON response, envelope included). A request that sets `limits.responseBytes` keeps its value; other tools and `/4`
   keep 1 MiB. Today a section that does not fit is refused (`PAYLOAD_TOO_LARGE`, "One section exceeds response
   budget"), and 28 of the 2,038 sample Java files are over 24 KB, each one section. So under the default a section
   that alone does not fit is sent in pieces: its blocks are cut at line boundaries, and `sectionContinuation`
   resumes at the next line. **Decision (owner, 2026-12-15):** a single line that alone does not fit (for example an "All known implementing classes" list of a large interface, one line over 24 KB) is cut further after ", ", or at spaces when that is not enough; each block link stays with the piece whose text holds its label. The default never refuses a request that the 1 MiB default answers: when the record IDs
   alone leave less than 8 KiB of room, the server answers the records that fit and continues the rest.
2. **Uncaught checked exception.** `javac` failed on `TLcdOutOfBoundsException`; `check_symbols` had reported
   `worldPoint2modelSFCT` as `EXACT`. The stored signature and a `THROWS_TYPE` edge both hold the `throws` clause.
   **Rule:** an `EXACT` verdict on a method or constructor gets `throws`: the types in the stored signature's declared
   `throws` clause, in order, each as its qualified name when a `THROWS_TYPE` edge resolves it, otherwise as written
   (a type variable such as `E` stays `E`). Left out when the clause is empty. Javadoc `@throws` tags outside the
   clause are not listed.
3. **Wrong citations.** Verdicts carry `selectedRecordId` but no path; the agent rebuilt an ID-to-path table from its
   own transcript (12 calls), mixed up a class and a member, and built one nested-class path from the class name.
   **Rule:** every `EXACT` verdict gets `path`, the selected record's `locator.relativePath`: the file of the
   top-level type, also for members and nested types. Left out only when the record has no locator. `tools.md`: cite
   `path` and the member's full name.
4. **Missing contract version.** The first `index_status` call had no `contractVersion`; a missing version means
   `read-tools/2`, and the call failed.
   **Rule:** a request without `contractVersion`, or with `null`, is served as `read-tools/5`. A version the server
   does not know is refused with `INVALID_REQUEST` listing the supported versions (today it falls back to the legacy
   contract). `CHANGELOG.md` states that clients sending no version now get `/5` shapes. Project scripts and tests
   that relied on the old default name their version.

**Files.** `ReadTools.java`: default `responseBytes` (:84) by contract version and the admission check (:84-90);
`fetch` (:221-294) for line pieces; verdicts (:627) gain `throws` and `path` (`facts` already reads the selected
record's edges); contract version default (:132). `CompactResponse` keeps both fields. `common.schema.json` and the
`check_symbols` output schema. `tools.md`: 32 KB pages and `sectionContinuation`, `path`, `throws` must be caught or
declared.

**Tasks.**
- [ ] Default budget, section pieces, admission rule; tests: a 60 KB single-section record, many IDs at the default
- [ ] `throws` and `path`; tests: one checked exception, none, a constructor, a type, a nested type, an unresolved
  exception type, `throws E`
- [ ] Contract version default and unknown-version error; pin the version in `tools/` scripts and tests

**Acceptance.**
- The 22 `get_record` requests of re-run (c) and the 10 of the Haiku run under `/5` without `limits`: no response
  over 32,768 bytes; every record and section of the 1 MiB answer is reached by following `sectionContinuation`; the
  note counts the extra calls.
- Each of the 28 sample files over 24 KB, fetched with `includeContent` under `/5`: read in full through
  continuations, no `PAYLOAD_TOO_LARGE`.
- `worldPoint2modelSFCT(ILcdPoint,ILcd3DEditablePoint)`: `throws: ["com.luciad.util.TLcdOutOfBoundsException"]`.
- The 10 `check_symbols` requests of re-run (c): every `EXACT` verdict has `path` equal to its record's
  `locator.relativePath`; the note gives the size change.
- `index_status` without `contractVersion` answers as `read-tools/5`; with `read-tools/9` it is refused.

---

## Part G: error messages that say what is wrong (not built)

**Problem.** Every error's `message` repeats its `code`: `{"code":"INVALID_REQUEST","message":"INVALID_REQUEST"}`
(`ReadTools.error`, :925). The only exception is an unknown `contractVersion` (:55). The schema validator finds the
cause and the server throws it away (`Wire.validate`, :78). In the stage 1 Haiku run, `check_symbols` with 60 names (the
limit is 50) came back as `INVALID_REQUEST`; Haiku guessed the cause and split the call.

Bad requests sent to the stage 1 server on 2026-12-15, all with the code as their message:

| Request | Code |
|---|---|
| `check_symbols` with 60 names | `INVALID_REQUEST` |
| `search_knowledge` with `pageSize: 500` | `INVALID_REQUEST` |
| `search_knowledge` with an unknown field `maxHits` | `INVALID_REQUEST` |
| `search_knowledge` with `sourceSdkVersion: "2023.1"` | `UNKNOWN_SDK` |
| `get_record` with `recordIds: []` | `INVALID_REQUEST` |
| `get_record` with `continuation: "xyz"` | `INVALID_CONTINUATION` |
| `resolve_symbol` with `symbol: ""` | `INVALID_REQUEST` |
| `get_relationships` with `direction: "UP"` | `INVALID_REQUEST` |

**Rule.** `message` says what is wrong and what is allowed, in one or two plain sentences, and names the request
field and the value sent. `code` and `retryable` are unchanged. Every contract version gets the message.

| Cause | Message |
|---|---|
| Schema: too many items | `symbols: 60 items, at most 50 are allowed. Split the request.` |
| Schema: number out of range | `pageSize: 500 is over the maximum of 50.` |
| Schema: unknown field | `maxHits is not a field of search_knowledge. Fields: query, mode, pageSize, …` |
| Schema: value not in a list | `direction: "UP" is not allowed. Allowed: IN, OUT, BOTH.` |
| Schema: too few items, empty string | `recordIds: at least 1 item is required.`; `symbol: must not be empty.` |
| Other schema errors | The validator's own message with the field path, at most 3 of them |
| Request over 8 MB | `The request is 9,100,000 bytes; at most 8,388,608 are allowed.` |
| Unknown tool | `No tool named "x". Tools: search_knowledge, resolve_symbol, …` |
| `UNKNOWN_SDK` | `sourceSdkVersion "2023.1" is not served. This server serves 2024.0.` |
| `BUILD_UNAVAILABLE` (buildId sent) | `buildId "b-…" is not the active build. The active build is b-032ba5ca….` |
| `INVALID_CONTINUATION` | `This continuation does not belong to this request or build. Send the request again without it.` |
| `WORK_LIMIT` (too many record IDs) | `recordIds: 1,200 IDs, at most 1,000 (limits.candidates) per call.` |
| `WORK_LIMIT`, `DEADLINE` (retrieval) | Which limit was reached and its value, and that a narrower request or a higher limit helps |
| `PAYLOAD_TOO_LARGE` | The byte limit, and that fewer records, `sectionIds` or a higher `limits.responseBytes` helps |
| `INTERNAL_ERROR` | `The server failed on this request.` No stack trace, class names or file paths. |

The exact wording may differ. Each message names the field and the value sent, and the limit or the allowed values
where there are any.

**Files.** `ReadTools.java`: `error` (:918) takes a message; each `throw new IllegalArgumentException()` and each
`error(...)`/`admittedError(...)` call site in `call` and `respond` (:49-141) passes one. `Wire.java`: `validate` (:76)
and `parse` (:30) put the validator's errors and the size into the exception message. A new small class turns
validator errors into the sentences above.

**Tasks.**
- [ ] Messages for every row above, with one test per row
- [ ] The 8 requests above, sent through `ReadTools.call`, in a test that checks each message names the field and
  the value sent

**Acceptance.**
- The 8 requests above: each message names the field and the value sent, and the limit or the allowed values where
  there are any. The note lists the 8 messages.
- No message has a stack trace, a Java class name or a file path.

---

## Part H: more `/5` cuts (not built)

**Problem.** In the stage 1 Haiku run, these values repeat or say nothing new. Each was measured by applying the rule to the
run's 33 responses:

| # | Value | Saves | Why it can go |
|---|---|---|---|
| H1 | `get_record` block link `originalTarget` when the link has a `locator` | 11,052 B, 4.2% | It is the raw HTML href (`../../../../gui/ILcdUndoableSource.html`); `locator.relativePath` is the same target resolved |
| H2 | `citations` on API search hits | 10,584 B, 4.0% | Path and section follow from `symbol`; `get_record` returns the full citation |
| H3 | `relation` and `direction` on every search link | 9,600 B, 3.7% | Grouped once per pair |
| H4 | `"kind":"SOURCE"` in locators | 5,360 B, 2.0% | Always the same value |
| H5 | `input` on `EXACT` verdicts that have `qualifiedName` | 4,705 B, 1.8% | The agent sent it; verdicts are in request order |
| H6 | `coverage` when it is the build's standing "Partial ingestion coverage" | 3,008 B, 1.1% | The same in every response; `index_status` carries it |
| H7 | `matchedBy: LEXICAL_AND_VECTOR` | 2,871 B, 1.1% | The usual value; nothing acts on it |
| H8 | `linkedRecords` API titles past the name | 2,699 B, 1.0% | `public class X extends Y implements …` → `class X` |
| H9 | `tool` and `contractVersion` | 1,866 B, 0.7% | The agent sent both |
| H10 | `buildId` given in full | 1,536 B, 0.6% | 16 characters, as record IDs |
| H11 | `modifiers: ["public","abstract"]` on interface members | 884 B, 0.3% | Always true for an interface member |
| H12 | Four long key names: `relativePath`, `recordType`, `selectedRecordId`, `linkedTruncated` | 5,824 B, 2.2% | Shorter plain words say the same: `path`, `type`, `recordId`, `moreLinks` |
| | **All together** (measured with H1-H12 applied together) | **58,217 B, 22.2%** | |

Short codes for key names or enum values (`dir`, `rel`, `EA` for `EXPLAINS_API`) are not used:
common words are already about one token each, so codes save bytes but few tokens, and the agent has to learn them.
Enum values are 5.7% of the bytes; H4 and H7 remove the two biggest (`SOURCE`, `LEXICAL_AND_VECTOR`).

**Decision (owner, 2026-12-15).** Make these cuts. Some of the values cannot be rebuilt from the same response: the
raw href (H1), the search hit's anchor (H2), the extends and implements list (H8), and the echoed request values
(H5, H9). Each one is available from the request, from `index_status` or from `get_record`. This relaxes the stage 1
rule "do not leave out a value that cannot be rebuilt from the same response" for these values only.

**Rules (`/5` only).**
- **H1.** A block link with a `locator` leaves out `originalTarget` unless it names a section or record of this
  response (stage 1 keeps those, shortened). A link without a `locator` keeps `originalTarget`.
- **H2.** A search hit with `recordType: API` and a `symbol` leaves out `citations`. Its page is the `symbol`'s type
  with `.` replaced by `/` and `.html` added. A nested type keeps the dot before its own name:
  `com/luciad/view/lightspeed/ILspView.ViewType.html`. `tools.md` says this, and that `get_record` gives the full
  citation with its anchor. Other record types keep their citations.
- **H3.** `linked` becomes an object: each key is the relation and the direction joined by a space, and each value
  is the record IDs in today's order. Keys appear in the order of their first link:
  `{"CONSTRUCTS OUT":["295191a3e60b1a91","ec51381a6223ce25"],"CALLS OUT":["1bd096d252acde46"]}`.
  `linkedTruncated` (renamed by H12) and `data.linkedRecords` are unchanged.
- **H4.** `kind` is left out of a locator when it is `SOURCE`.
- **H5.** An `EXACT` verdict that has `qualifiedName` leaves out `input`. Verdicts stay in request order. `tools.md`
  says so.
- **H6.** `coverage` is left out when it is incomplete with the same reason `index_status` gives for the build. Any
  other `coverage` is kept, and `index_status` always keeps its own.
- **H7.** `matchedBy` is left out when it is `LEXICAL_AND_VECTOR`. `tools.md` says that a hit without `matchedBy`
  matched by words and meaning.
- **H8.** An API `title` in `linkedRecords` loses its leading modifiers and everything from ` extends `,
  ` implements ` or ` permits `. Member titles are unchanged.
- **H9.** `tool` and `contractVersion` are left out of every response, error responses included.
- **H10.** `buildId` is given as its first 16 characters after `b-`. A `buildId` sent in a request is matched on
  those 16 characters as well as in full.
- **H11.** A member of an interface leaves out `modifiers` when they are exactly `public` and `abstract`. A `static`
  or `default` interface member keeps them.
- **H12.** Four keys get shorter plain names wherever they appear: `relativePath` → `path` (as in `check_symbols`
  verdicts and `data.paths` today), `recordType` → `type`, `selectedRecordId` → `recordId`, `linkedTruncated` →
  `moreLinks`. No response object or schema object has both an old name and its new name (checked on the stage 1
  Haiku run's responses and on `docs/contracts/*.json`, 2026-12-15). Values are unchanged. `tools.md`, the skill
  examples and the server instructions use the new names. Other key names are unchanged.
- **Error responses.** Under `/5` an error response holds only `error` and `buildId`. `proof`, `counts`,
  `coverage`, `emptyReason` and `truncated` are left out.
- The server still builds the `/4` response, checks it against the full schema, then compacts it, as in stage 1.
  `MvpConnectionTest.sameValues` expands each cut value back where the response or the request allows (H3, H4, H5,
  H7, H9, H10, H12) and accepts the others as left out.
- The changes are listed in `CHANGELOG.md` with the date, as a change to `read-tools/5`. Schemas and examples are
  updated.

**Files.** `CompactResponse.java` (H1-H12 and the error shape, next to the stage 1 rules). `ReadTools.java`:
`buildId` match in `respond` (:96). `docs/contracts/*.schema.json` and examples. `tools.md`, `CHANGELOG.md`.
`tools/response-size/replay.py` covers all six tools, not only `get_record` and `check_symbols`.

**Tasks.**
- [ ] One unit test per rule H1-H12 and the error shape, each with a case where the rule must not apply
- [ ] `replay.py` for all six tools; replay the stage 1 Haiku run's 33 requests on the stage 1 build and on this build
- [ ] Schemas, examples, `CHANGELOG.md`, `tools.md`; `MvpConnectionTest` inverses

**Acceptance.**
- The stage 1 Haiku run's 33 requests replayed under `/5`: at least 20% fewer response bytes in total than the same
  requests on the stage 1 build (estimate 22.2%). The note gives bytes per tool for both builds.
- The same 33 requests: the same hits, records and verdicts in the same order on both builds.
- A Haiku run of the same task, from a fresh workspace, on this build: compiles, and every class and member in its
  report is `EXACT` in `check_symbols`. The note compares calls, bytes and time with the stage 1 Haiku run. If it
  makes more than 20% more `get_record` calls than the stage 1 Haiku run, the owner decides whether to give back H2.

---

## Part E: rerank each list's own top hits (not built)

**Problem.** On 20 everyday-word queries over 10 topics (Haiku report, "The general gap"), keyword search alone
ranks the answer 1-12 in 5 of them, and the live hybrid search ranks it 8, 10, 30, 33 and 13. Reciprocal rank fusion
(offset 60) scores a record that both lists rank about 40th above a record that one list ranks first: 2/(60+40) =
0.020 against 1/(60+1) = 0.016. The reranker moves the answer up on 8 queries (for example 17→8, 25→9), but it
scores only the fused top 30 (`RERANK_WINDOW`), so an answer fused below 30 never reaches it.

**Decision (owner, 2026-12-15).** The reranker also scores the top 10 of the keyword list and the top 10 of the
vector list. Prior art: reranking the union of each search method's top results. Fusion is unchanged.

**Rules.**
- Hybrid search with a reranker only. Exact-symbol hits stay first and are not scored.
- Candidates: the fused top 30 (without exact hits, as today), then every record in the keyword top 10 or the vector
  top 10 (after filters, as both lists are filtered inside search) that is not an exact hit and not in the fused top
  30, in fused order. A record taken from below the top 30 is removed from its fused place. A candidate with no
  passage is not added. At most 50 candidates.
- Rank of a candidate for the order rule: its fused rank for the top 30; for an added one, its best rank in the
  keyword or vector list. Order: today's rule (1/(60 + rank) + 1/(60 + model rank)), ties broken by fused rank. The
  reranked candidates take the first places after the exact hits; the rest of the fused order follows.
- Stopping: the top 30 are scored first. If the stop comes before all of them are scored, today's behaviour applies
  (fused order). If it comes after, the top 30 are ordered as today and added candidates not yet scored go back to
  their fused places. The trace reports a stop and how many added candidates were scored.
- Continuations and page offsets apply to the final order; the rerank recipe string (:450) changes, so tokens from
  the old order are refused.

**Files.** `CitedRetrieval.java`: hybrid flow (:155-156) passes `lexical.hits()` and `near` to `rerank` (:292);
`RERANK_WINDOW` (:73); order rule (:325-333); `stopped` (:339) keeps per-candidate scores; recipe (:450).

**Tasks.**
- [ ] `rerank` with the keyword and vector lists; tests: an added keyword-only candidate moves up; a candidate
  already in the top 30 is not doubled; a candidate from below 30 is not listed twice; exact hits untouched; cap 50;
  stop before and after the top 30 are scored; a candidate with no passage
- [ ] Check on port 8767 against the stage 1 baseline; times at 1 and 4 clients as in the reranker check

**Acceptance.**
- Held out (the gate): the 20 search tasks and the idea questions: judged relevance in the top 10 does not drop
  (`rerank_trial.py servers`); no record in a task's top 5 leaves its top 10; the 130 exact names keep their first hit.
- Target set: the 20 everyday-word queries: at least 3 of the 5 buried answers (live 8, 10, 30, 33, 13) move up, and
  no answer moves down more than 2 places. The note gives every rank before and after.
- Time: median and 95th percentile at 1 and 4 clients within 20% of today. At 4 clients, added candidates are scored
  on at least 90% of queries; the note reports the share.

---

## Part C: parent text for subclass docs that only name their parent (not built)

**Problem.** In the Haiku run, across 5 plain phrasings of "let the user click on the map to create an object",
Lucy's `ALcyLspCreateControllerModel` and `TLcyLspCreateControllerActiveSettable` are not in the top 100 hybrid hits.
Their docs only refer to their parent ("Extension of ALspCreateControllerModel which has a currentLayer property.");
the task words are on the parent. It is common: in random samples, 15 of 60 subclasses outside Lucy and 3 of 15 Lucy
subclasses of Lightspeed classes open with a sentence that names the parent.

**Decision (owner, 2026-12-14).** When a type's first sentence names its direct supertype, add that supertype's first
sentence to the type's search text (keyword and vector). Responses, snippets and summaries are unchanged. Prior art:
Javadoc `{@inheritDoc}`; document expansion (adding related text to a document before indexing). The rule uses only
Java structure, no names or packages.

**Rules.**
- API `TYPE` records only. Supertypes: the type's `EXTENDS_CLASS`, `EXTENDS_INTERFACE` and `IMPLEMENTS` edges whose
  target is a resolved SDK record; `java.*` types are not used.
- The type's first sentence (part A rules) contains the supertype's simple name as a whole word, case-sensitive. Each
  named supertype is used, in edge order. One level only. A supertype whose first sentence is empty is skipped.
- Added text: the supertype's first sentence, cut to 240 characters by the part A rule.
- Keyword index: added to the type's document as text that is not stored, so it never appears in a snippet, excerpt
  or highlight (`LuceneLexicalIndex.project`). A hit that matched only on added text shows the type's description
  section as usual.
- Vector index: appended after the type's own text in the passage that holds its description
  (`EmbeddingText.prepare`). The passage hash covers the added text, so a changed parent sentence changes the vector.
  The embedding recipe changes; passages that did not change keep their vectors.
- Before any embed run, the ingest report gives the number of types with parent text and the number of passages to
  re-embed, compared with the last manifest; the owner confirms before the run (vector reuse rule).

**Files.** One shared function (type record, supertype edges, first sentences → added text) used by
`LuceneLexicalIndex.java` `project` (:100) and `EmbeddingText.java` `prepare` (:39), `RECIPE` (:22). Sections come
from `DocumentationSource`, edges from the relationship store.

**Tasks.**
- [ ] The shared function; tests: one supertype named, two named, none named, a name inside a longer word, a `java.*`
  supertype, an unresolved supertype, a supertype that is also thin, cut at 240
- [ ] Rebuild the port 8767 index copy (keyword index and changed vectors only); run the checks below

**Acceptance.**
- Held out (the gate): the 20 search tasks and 42 agent queries against the stage 1 + E baseline: the note lists
  every changed hit list; no record in a task's top 5 leaves its top 10; the 130 exact names keep their first hit.
  The 20 everyday-word queries of part E: the note lists changed top 10s.
- Target set: the 5 create phrasings: `ALcyLspCreateControllerModel` or `TLcyLspCreateControllerActiveSettable` in
  the top 10 on at least 3 (today none in the top 100).
- 10 types drawn at random (seed 10) from those with parent text; one plain query per type, written from the
  parent's first sentence and saved before the build (`…/part-c-queries.json`): each type's rank before and after in
  the note; at least 6 of 10 move up.

**Why.** Search hits already list subclasses as linked records, but only once the parent is a hit; a query in task
words reaches neither when the subclass has no task words. One level and the first sentence only, so long parent
docs do not outweigh the subclass's own text. Not in the response: the text is not the subclass's own evidence.

---

## Part F: sample applications as a unit (not built)

**Problem.** A Luciad sample is a whole application (launcher, add-ons, format, controller, configuration), but the
server returns one class or method per record. The grouping exists: the
[sample catalogue](analysis/lightspeed-2024.0.07-catalogue/catalogue.md) (2026-11-06) puts all 2,038 Java files in
218 applications, 34 feature/helper groups and 62 shared-helper groups, and ingest already reads the same membership
from the analysis batch's context (`SampleDescriptionLinks`: `membership`, `application`, `entryHints`,
`sharedSourceIds`). Today it only links sample cards to explanations. The 218 sample cards and their "application: …"
explanations carry no file list, and no file links to its application. The Lucy trajectory sample (14 files: add-on,
Lightspeed format, create controller model, format bar) is close to the Observer task; all four MCP runs saw its files,
only re-run (b) used them much, and Haiku used neither its create controller nor its format. An application owns a
median of 3 files (maximum 84) and uses a median of 212 shared helper files, counting indirect ones (maximum 492).
Every sample file response starts with the same ~10-line license comment.

**Decision (owner, 2026-12-15).** Serve the existing grouping: each application gets a file list, and each sample
file links to its application. Prior art: returning the parent document of a matched piece; a repository file tree in
code search. No whole-application dump: the agent opens the files it needs, with the part D paging.

**Rules.**
- The application's record is its sample card (the `docs/samples.html` GUIDE record with `DESCRIBES_SAMPLE` to the
  launcher). Membership comes only from the analysis batch's context; nothing is regrouped. `UNASSIGNED` files get
  no application.
- New edge type `APPLICATION_FILE` from the card to the file-level EXAMPLE record (the record of the file's top-level
  type, `KnowledgeRecord.exampleId(sdk, path, fqn, "")`) of each file the application has: its launcher, its
  `APPLICATION` members (through `entryHints`, as `ownersByPath` does) and its reused launch-package peers. A file of
  several applications gets one edge from each card. A file with no file-level record (`package-info.java`, a file
  with no top-level type) gets no edge; the ingest report counts these. It is a contextual edge like
  `DESCRIBES_SAMPLE` and comes right after it in `LinkedRecords` order. Ingest deletes existing `APPLICATION_FILE`
  edges before writing them, also on `--reuse`.
- `get_record` on a card with `APPLICATION_FILE` edges adds an `application` field: `files`, in path order, each
  `{path, recordId, role, summary}` with role `LAUNCHER`, `OWN` or `REUSED` and the part A summary cut to 120
  characters; and `sharedFolders`, each folder of the card's `sharedSourceIds` with its file count
  (`{"folder": "samples/common/", "files": 42}`), not the files. Built when served from edges and stored records;
  the card's own content and vectors are unchanged. The card's `linked` list leaves out its `APPLICATION_FILE`
  edges, which the outline already shows.
- An EXAMPLE hit or record whose file belongs to an application lists its card(s) in `linked` (relation
  `APPLICATION_FILE`, direction `IN`), also for method-level records: the file-level record is found by path.
- `/5`: a `CODE` block whose first line is line 1 of the file and that starts with a block comment containing
  "Copyright (c)" and "Luciad" leaves that comment out and adds `firstLine` (the locator's first line plus the
  removed lines). A block that is only the comment is unchanged. `/4` keeps it.
- `get_relationships` serves `APPLICATION_FILE` in both directions within its existing limits and paging.
- `tools.md`: from a sample hit, open its application (the linked card) to see which files work together.

**Files.** `RelationshipType.java` (new type, `contextual()`); `LinkedRecords.java` (`ORDER`);
`SampleDescriptionLinks.java`: `explanationLinks` (:87) already maps files to cards (`ownersByPath`), `write` (:51)
writes edges, both `stage` and `relinkExplanations`; `ReadTools.java` `fetch` for the outline and `linked`;
`CompactResponse.java` for the license comment. Check data: `analysis/lightspeed-2024.0.07-catalogue/catalogue.json`.

**Tasks.**
- [ ] Edge type, ingest writing and deleting, outline, `linked` on files, license comment; tests: launcher, own,
  reused, a file in two applications, unassigned, no file-level record, method-level hit, card without files,
  license comment present, absent, and comment-only block
- [x] `ingest --reuse` into the port 8767 index copy; compare with `catalogue.json` (2026-12-16: identical to the full ingest, 218 cards, 1,214 files)

**Acceptance.**
- All 218 cards: `LAUNCHER`, `OWN` and `REUSED` files equal the catalogue's `entryPoints`,
  `exclusiveMemberSourceIds` and `reusedMemberSourceIds`, except files with no file-level record, which the note
  lists; the 175 unassigned files have no application.
- "Lucy trajectory creation": the outline lists its 14 files with roles and summaries; a hit on
  `TrajectoryCreateControllerModel#create(ILspView,…)` lists the card in `linked`.
- Outline size under `/5`: median at most 3 KB, the 84-file application under 24 KB; the note gives both.
- Every sample file fetched in the 14b and 14c re-runs: no license comment in the `/5` code, and `firstLine` is the
  number of the first line shown.
- Hit lists (record IDs and order) are identical to the stage 1 + E + C build.

---

## Done when

- Every acceptance item above passes and is written in the note.
- `app/gradlew -p app test` passes (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`). Unit tests
  live in `app/retrieval/src/test/…` and `app/mcp/src/test/…/CompactResponseTest.java`.
- `docs/roadmap.md`, the `5-9-compact-responses.md` note and `sprint-status.yaml` are updated in the same merge.

**Check commands** (check server, contract version named in each):
- Item 1: `python tools/response-size/measure.py --url http://127.0.0.1:8767/mcp --contract read-tools/5 --out …`;
  the hit comparison as in `verification/search-names-in-query-2026-12-14` (`tools/compare-search/compare_search.py`),
  saving the baseline files; the replay of
  re-run (c) and Haiku-run requests; `tools/response-size/excerpt_words.py`.
- Items 2-3: `tools/response-size/replay.py` on the stage 1 Haiku run's 33 requests; the hit comparison against the
  baseline files.
- Items 4-6: `rerank_trial.py servers` (E), the everyday-query and part C query scripts against the baseline files,
  `ingest --reuse` and the catalogue comparison (F).

**Rollback.** The live server is changed only after the owner accepts. The previous image and index stay available
(`hybrid-runtime` rollback); the `/5` default budget is a setting, not a constant.

</frozen-after-approval>

## Code Map

Paths under `app/`. RT = `mcp/.../mcp/ReadTools.java`, CR = `retrieval/.../retrieval/CitedRetrieval.java`.

- RT:45-52 `call` — builds the `/4` response, then `CompactResponse.of(...)` (only call site, :51). Budget is checked
  on the `/4` shape today (:84-108, `wrappedBytes` :135).
- RT:84-90 — `responseBytes` default `asInt(1048576)` and get_record pre-check (`bytes-8192`); :103-108 final
  post-check replaces records from the end with `PAYLOAD_TOO_LARGE`.
- RT:121-133 — `contextualVersion` / `currentVersion` / `compactVersion` / `toolVersion`; plain string compares.
  Constants: `domain/.../ContractVersions.java:12-19`. Today a missing version is refused by the request schemas
  (`docs/contracts/*.request.schema.json`: `contractVersion` is `required`, `enum` of versions), not by RT.
- RT:221-301 `fetch` — sections read one at a time (`content.sectionPage(id,at,1)`, :253); selection by exact
  `selected.contains(section.id())` (:257); oversize verdict :273-278; `sectionContinuation` built in `found()`
  :299-301. Cursor: `sectionCursor` :743-747 / `sectionOffsets` :732-742 — signed base64url, one int per record
  (-1..255 = next section index). No position inside a section today.
- RT:540-662 `check` — EXACT verdict built :627-637; facts pass :645-662 (`TypeFacts` with `relationships`,
  `symbols.byRecordId` → `CatalogRecord.relativePath`). `THROWS_TYPE` exists (`domain/.../RelationshipType.java:16`,
  written by `cli/.../pipeline/RelationshipsStage.java:325`) but is not read anywhere yet.
- RT:155-158 search items via `itemWithCitations` (:752-757, shared with resolve/get); `link()` :172-189 builds
  `linked` (first 5 hits, ≤6 per hit, `LinkedRecords.ranked`). Block serialization :770 (`links` with label,
  originalTarget, sdkVersion, locator).
- `mcp/.../CompactResponse.java` — all `/5` field rules; post-passes `linkedRecords` and `verdicts` (:63-98).
  Tests: `mcp/src/test/.../CompactResponseTest.java`; equivalence: `cli/src/test/.../MvpConnectionTest.java`
  `sameValues` :363-400, `withLinkedDetails` :350-361.
- CR:49-53 `Item`; CR:384-405 `verify` reads sections from offset 0 until the hit's section, so section 0 is
  always in hand. CR:117-156 search flow: `priority` (exact), `near` (:139-145), `lexical` (:146-153),
  `fuse` (:154), `rerank` (:155-156) — unchanged in stage 1. Tests: `retrieval/src/test/.../CitedRetrievalTest.java`,
  `HybridRetrievalTest.java`.
- Parts E, C, F code (`LuceneLexicalIndex`, `EmbeddingText`, `SampleDescriptionLinks`, `RelationshipType`,
  `LinkedRecords`, rerank): map it when those parts are built. Part C reuses `domain/.../RecordSummary.java` for the
  first-sentence rule.
- Parts G and H: see their **Files** lines. Errors: `ReadTools.error` builds every message from the code today.
- Block labels: API `description` (PARAGRAPH), `signature` (CODE); GUIDE `text` (`MarkdownGuideExtractor.java:255`)
  and LIST blocks; sample Java `summary` (`JavaExampleExtractor.java:57,74`) and `source` CODE (:205); config
  `summary` + `source` (`ConfigFileExtractor.java:51-53`); explanation `explanation`, `source excerpt`
  (`cli/.../preparation/ExplanationCompiler.java:202`).
- Module rule (`app/build.gradle.kts:14-25`, `checkDependencyDirection`): `domain` depends on nothing;
  `search-lucene` and `embeddings-onnx` see only `domain`; `retrieval` sees both.
- Check tools: `tools/response-size/measure.py` (`--contract`), `tools/compare-search/compare_search.py`
  (`CONTRACT = "read-tools/4"` hard-coded, :21), `tools/compare-search/rerank_trial.py` (imports it). Query sets:
  20 tasks `verification/4-3-search-comparison-tasks.json`; 130 names `tools/compare-search/exact-symbols.json`;
  42 name queries `verification/search-names-in-query-2026-12-14/results.json` `nameQueries`; ideas
  `tools/idea-groups/hierarchy-tasks.json`. Replay sources (git-ignored): `local/rerun-2026-12-14c/*.jsonl`,
  `local/haiku-2026-12-14/mcp5.jsonl`, `local/rerun-2026-12-14b/*.jsonl` (dedupe tool calls by `tool_use` id).
  Port 8767: no script; `cli serve --config` with `port: 8767` and an index copy (`docs/server-guide.md` §4).

## Tasks & Acceptance

Acceptance is the frozen block's per-part **Acceptance** lists. Execution order, one commit per item:

**Execution (stage 1):**
- [x] `domain/.../RecordSummary.java` (+ test) -- normalising, first sentence, 240 cut, usable-text rules, one
  function per record type -- part A; in `domain` because part C needs the same first-sentence rule from
  `search-lucene` and `embeddings-onnx`
- [x] `CR` `Item`/`verify`, `RT` search items, `CompactResponse`, schemas and examples -- part A `summary`
- [x] `CompactResponse` + `RT` `fetch` lookup + `MvpConnectionTest` inverses -- part B rules, cases table as tests
- [x] `RT` budget, cursor, `check` (`throws`, `path`), version default; request schemas -- part D
- [x] `docs/contracts/CHANGELOG.md`, `plugins/luciad/skills/luciad-sdk/references/tools.md`; pin
  `contractVersion` in `tools/` scripts (add `--contract` to `compare_search.py`) -- parts B, D
- [x] `tools/response-size/excerpt_words.py`, `tools/response-size/replay.py`; stage 1 checks and the baseline
  files -- the gate

**Execution (rest, in the order of the Scope table):**
- [x] Part H rules, `replay.py` for all six tools; first measure part B's `check_symbols` target with H applied (2026-12-15; Haiku run on this build 2026-12-16, pass)
- [x] Part G messages (2026-12-15)
- [x] Part E (2026-12-16; target missed, see the note)
- [x] Part C (2026-12-16; embedded and checked, target missed, owner kept it)
- [x] Part F (2026-12-16; ingest --reuse into an index copy run, identical)

**Closing:**
- [x] `docs/roadmap.md`, `verification/5-9-compact-responses.md`, `sprint-status.yaml` -- updated for item 1
- [x] The same files, updated again when the rest is built (2026-12-16: roadmap, tracker, note, contract CHANGELOG, `tools.md`)

## Design Notes

Implementation choices (not owner intent; reversible):
- **`/5` budget on the `/5` bytes.** For `/5`, `call` compacts before the size checks, so the 32,768 default counts
  what the client receives. `/4` is unchanged.
- **Section pieces.** The section cursor carries, per record, a section index and a line offset inside it; old
  tokens stay readable only for their own digest (the digest changes, so they are refused as today).
  A piece is the section with its blocks cut at line boundaries, locator lines narrowed to the piece.
- **Version default.** `contractVersion` becomes optional and nullable in every request schema; RT maps
  missing/null to `read-tools/5`. Unknown values stay refused by the schema `enum`; the error text lists the
  supported versions.
- **`throws`** from `relationships.neighbors(id, {THROWS_TYPE})` matched to the stored signature's clause in order;
  **`path`** from the selected record's `KnowledgeRecord.locator().relativePath()`.
- **Check server.** `local/check-8767/application.yaml` (git-ignored) with `port: 8767` and a copy of the live
  index root; stage 1 runs from this branch's build.

## Verification

**Commands:**
- `$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk'; app/gradlew -p app test checkDependencyDirection`
  -- expected: all tests pass, no AD-1 violation
- The frozen block's **Check commands**, each with `--contract` named -- expected: every acceptance item written in
  `verification/5-9-smaller-responses.md`

## Implementation Notes

- 2026-12-15: review fixes in `273b82e` (all four findings). Lines over 2,000 characters are cut after ", ", then at
  a space, then hard; links go with the fragment that holds their label. Known limits: a hard cut inside a line
  cannot be told apart from a line break by the client; a generic named like an HTML element (`<B>`, `<P>`) is
  still read as a tag. Check-server measurements were not re-run after the fixes; only `:mcp:test`,
  `MvpConnectionTest` and `ReadToolsBoundaryTest` ran (owner: no full-suite runs).

- 2026-12-15: part B's `check_symbols` target was missed with part D's `path` and the spec was marked done anyway
  (wrong). `/5` now lists a shared path once in `data.paths`; same 10 requests: 1.4% larger than live (was 6.5%
  larger). Target still missed; owner decision pending. See the note's follow-up section.

- 2026-12-16 (owner left it to the agent): H2 stays on search hits only. `check_symbols`, `get_record`, `resolve_symbol` and
  `get_relationships` keep their paths and citations: they are where agents copy citations from, `get_record` is H2's
  fallback, and part D added `path` to verdicts because Haiku built a wrong nested-type path itself. Extending H2 would
  save at most 7.4% of the part H Haiku run's bytes.

- 2026-12-15 (parts G and H built, `37d3bd0`, `545a121`): choices. (1) The unknown-`contractVersion` message still lists every supported version (kept, the earlier test and design note ask for it). (2) `continuation` message names the value sent, which the table's sentence did not. (3) H6: coverage is dropped when incomplete with the reason `ReadTools` was built with, for every tool but `index_status`. (4) H8 reads a title as a type's when, after modifiers and annotations, it starts with class, interface, enum, record or @interface and a name; anything else (members) is unchanged. (5) H10 shortens the top-level `buildId` only; `index_status` `data.buildId` stays full. (6) H11 uses a per-call set of interface member record IDs filled in `check`. (7) Response schemas given to clients list both old and new names of the four renamed keys (added in `Wire.advertisedSchemaMap`); the schema files got `linked` as array or object, and `required` on two `if` conditions so an absent `kind` or `contractVersion` no longer matches them. (8) A graph edge keeps its own `type`; only record `recordType` became `type`. (9) The unit-test inverse of `MvpConnectionTest` still checks `/4` against `/5`; `tools.md` examples are unchanged, no `/5` example files exist.

- 2026-12-16 (parts E, C, F built): choices. (1) E: the first 10 hits of each list are taken after exact hits are removed; an added candidate's rank is its best rank in its own list; a stop after the last batch still keeps the fused order, as before. The rerank recipe string is `rerank/30+10+10/60`. (2) C: the type's own first sentence is the part A summary, so a type whose only text is its signature (which names its parent) also gets parent text in the keyword index; the passage side only changes a passage that starts with a `description` block (305 of the 1,558 types have none). `LexicalIndex.RECIPE` and `EmbeddingText.RECIPE` end in `parent-text/1`. The embedding recipe moves the text vector identity, so `embed` copies the saved text vectors of the same producer into the new folder first (`VectorCache.seedFromSameProducer`), which keeps "passages that did not change keep their vectors". The reranker's passage text has no parent text. Supertypes are read by `DocumentationSource.directSupertypeIds` (a query on the `edges` table of the catalog), not through the relationship store. (3) F: a card's own files are the Java files of the launcher's frozen `application`, not those whose single entry hint is the launcher (20 of 218 cards differ from the catalogue with the hint rule); reused files are the shared Java files of the launch package of a shared launcher. Shared folders are stored as extra `APPLICATION_FILE` edges to the launcher's file with evidence `SHARED_FOLDER <count> <folder>`. A reuse run writes the application links again only when it has the frozen context. `APPLICATION_FILE` is added to the request and response schemas; the `application` outline and `firstLine` are in `get_record.response.schema.json`.

## Spec Change Log

## Review Triage Log

Review pass 1 (2026-12-15), one layer (verification-gap). Outcome: all four fixed in `273b82e`.

| # | Finding | Verdict | Evidence | Route |
|---|---|---|---|---|
| 1 | `HtmlText.TAG` treats `<String>`-style generics as tags; `plain` drops them from a `source excerpt` | medium | Pattern matches `<TLcdMapScale>`; in the check index 1 of 2,586 PARAGRAPH excerpts has a generic (`TLcdDimensionInterval<TLcdMapScale>`), with no HTML tag. Breaks the "do not drop words" rule; the frozen text says `List<String>` in prose is not a tag, so the only reading is: keep generics | patch: count a tag only when its name is an HTML element |
| 2 | `MvpConnectionTest.sameValues` accepts any omitted link `locator` (`path.contains("sections")` clause first) and any omitted link `sdkVersion`; `plain` accepts any string when conversion is empty | low | Confirmed at `MvpConnectionTest.java:394-402`; the test cannot fail on these link rules | patch |
| 3 | Under the `/5` default, a section whose big block cannot be cut at line breaks is refused (`One section exceeds response budget`, no continuation), although `/4` answers it | high | Check index: 53 API sections are single PARAGRAPHs over 24 KB ("All known implementing classes", subinterfaces, subclasses of large interfaces) — one line with links, so `SectionPieces` keeps it whole; a `/5` default get_record with content stops there. Frozen part D says pieces are cut at line boundaries and that the default never refuses what 1 MiB answers; the two conflict for these blocks | intent_gap; owner decided 2026-12-15: cut long lines after ", " or at spaces (recorded in part D) |
| 4 | The "answer what fits" path drops already-finished records from `data.records` on a continuation call | medium | `fetch`: `answered=open` keeps only IDs with offset != -1, so entries no longer line up with `recordIds` (contract: one entry per requested ID, in order) | patch |

Review pass 2 (2026-12-16, parts E, C, F and H; diff since `d8df376`), one layer (verification-gap, Sonnet as the owner set for this run). Outcome: both patched.

| # | Finding | Verdict | Evidence | Route |
|---|---|---|---|---|
| 1 | `get_relationships` returns each `SHARED_FOLDER` note on a card's launcher link as one more `APPLICATION_FILE` edge (same source and target, no evidence shown); they also use up the 50-edge window | medium | Confirmed: `BoundedRelationshipTraversal.adjacencySql` filters only by type; the C build has 8,376 `APPLICATION_FILE` rows for 1,214 card-file pairs. `ApplicationOutlineTest` only checked that the type appears | patch: traversal leaves out evidence `SHARED_FOLDER %`; the test asserts the exact edges both ways and one IN edge on the launcher |
| 2 | Under `/5` a `source excerpt` of a `.cfg` or `.xml` file that holds an element named like HTML (`<param>`, `<script>`, `<option>`) is converted as HTML and loses tags or text | medium | Confirmed: `CompactResponse` converts any excerpt with a tag; `local/config` has 11 `<param` and 1 `<option>` in `.cfg`/`.xml` files that explanations may cite | patch: only excerpts of sections whose locator is an `.html`/`.htm` page are converted; test with `.cfg` and `.xml` locators |

## Left out of this build

- Search linked records, links on "API mention" notes, a `brief` option for `check_symbols`: they drop information
  (see the findings).
- A sample's summary from its official description (`DESCRIBES_SAMPLE`) instead of its Javadoc (owner, 2026-12-15:
  Javadoc only). On 20 sample queries on the live server, 3 of 47 sample hits had a description (launchers only), and
  neither source was better: trajectory card better, GeoPackage Javadoc better, highlighting the same. A card
  describes the whole application, so it is not a file's summary either.
- The wrong `TLcyXMLAddOnLoader` usage rule: a separate bug.
- `toImplement` (23% of `check_symbols` bytes in the stage 1 Haiku run): it lists every method a class must write,
  even when the agent only checks that the type exists. **Owner, 2026-12-16: keep it on every exact abstract type;**
  a class that leaves one out does not compile.
- `usageRules` repeated across calls: Haiku checks the same names more than once. The server does not remember
  earlier calls.

## Parked (owner, 2026-12-15): response format from academic and vendor work

Not part of this build. Measure and test before any spec.
- **Per-record graph text** for `linked` lists and `get_relationships`: each record followed by its neighbours,
  instead of one JSON object per edge. Google Research, "Talk like a Graph" (ICLR 2024,
  [arXiv 2310.04560](https://arxiv.org/abs/2310.04560)): the graph encoding changed results by 4.8-61.8%; the
  "incident" (per-node) encoding did best on most tasks.
- **Table form for lists whose items have the same fields** (search hits, `check_symbols` verdicts). Microsoft
  Research, "Table Meets LLM" (WSDM 2024, [arXiv 2305.13062](https://arxiv.org/abs/2305.13062v4)): accuracy depends
  on the table format.
- **Field selection:** the agent asks only for the fields it reads (as GraphQL and OData `$select` do).
- Already done in this spec or `/5`: each linked record listed once by ID (as JSON:API compound documents do), and an
  extracted one-sentence summary (part A; the RECOMP method also extracts). Not suitable: compression that drops
  words, such as Microsoft's LLMLingua, which would change cited text.
- Test on Haiku as well as Sonnet: He et al., "Does Prompt Formatting Have Any Impact on LLM Performance?"
  ([arXiv 2411.10541](https://arxiv.org/abs/2411.10541)) found no format best everywhere, with smaller models
  swinging up to 40%.
- First step when picked up: size savings of the first two on the re-run (c) responses, offline.

## Owner decision 2026-12-16: serve read-tools/5 only (built 2026-12-16)

"This is all still in Dev. Stop holding on to the versions and just upgrade." Mapped, not changed yet:

- `ReadTools.java`: `VERSIONS` becomes `/5` only; any other value is refused; remove `contextualVersion`,
  `currentVersion`, `compactVersion` and their branches (lines 56, 111, 162, 177, 234, 236, 239, 308, 313, 320,
  340, 435, 790, 801, 809, 961, 962) so all behaviour is the `/5` behaviour; `toolVersion` returns `/5`.
- `ContractVersions`: drop `LEGACY_INTERFACE`, `CONTEXTUAL_INTERFACE`; `INTERFACE` stays only as the internal long
  form used by cursors and fingerprints. Leave `STORED_INTERFACE` (changing it forces a rebuild for no behaviour change).
- Schemas `docs/contracts/*.request.schema.json` and `*.response.schema.json`: `contractVersion` becomes `/5` only;
  remove the version conditions in `search_knowledge.request` allOf[1..2], `search_knowledge.response` allOf[0],
  `index_status.response` allOf[0] (keep "data requires vectorSearch"), `get_relationships.request` CONTEXTUAL branch.
- Tests using `/2`, `/3`, `/4`: MvpConnectionTest (28), ApplicationOutlineTest (6), ReadToolsBoundaryTest (6),
  ReadToolsErrorMessagesTest (5), HybridBuildTest (3), and 7 more files with 1–2 each.
- Docs: `docs/contracts/README.md`, examples, `plugins/luciad/skills/luciad-sdk/references/tools.md`, `AgentGuidance`.

Built on the same branch:

- `ReadTools` answers `/5` only; the version branches are gone, and so is the wrapped-size measure that only `/2`–`/4`
  `get_record` used. `uncompacted(name, request)` returns the long form before compaction, for tests; it is not served.
- `ContractVersions`: `LEGACY_INTERFACE` and `CONTEXTUAL_INTERFACE` removed; `INTERFACE` stays internal.
- Schemas: `contractVersion` is `read-tools/5` (or null in requests); the version conditions are removed. The
  `index_status` example gains `vectorSearch`, now always required.
- Tests: calls that read the long form use `uncompacted`; checks of `/2`–`/3` behaviour are removed; the
  `get_record` sizing tests use explicit budgets and the client-size measure (a first section larger than the budget
  now comes in pieces, also with an explicit limit). `p.Big`'s constant names are longer so its 200 members pass the
  65,536-byte minimum and the halving path is still tested.
- Scripts: `compare_search.py`, `hit_lists.py`, `idea-groups/report.py` and `response-size/measure.py` send `/5` and
  read its shape (short IDs, renamed keys, API page from the symbol); `excerpt_words.py` is marked historical;
  `verify_contracts.py` updated (not run here: `jsonschema` is not installed).
- Docs: contracts README and CHANGELOG, server guide, `app/mcp/CONTRACTS.md`, roadmap.
