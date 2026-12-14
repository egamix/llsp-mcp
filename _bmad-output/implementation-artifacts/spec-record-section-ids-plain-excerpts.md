---
title: 'read-tools/5: short section IDs and plain-text source excerpts'
type: 'feature'
created: '2026-12-14'
status: draft
baseline_commit: 'd8df376'
route: 'dispatch'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/verification/5-9-compact-responses.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** In `get_record` responses for explanation records, two things take space and give agents nothing.
Measured on 10 explanation records fetched with `includeContent` under `read-tools/5` (314,602 bytes):
- Each cited source section has a 64-character hash as its ID (`dec5e6719bb6…8a64e35`), written twice: in
  `sections[].id` and in `record.citations[].sectionId`. 166 IDs, 12,367 bytes, 3.9%.
- `source excerpt` paragraphs are 33.5% of the bytes. They are raw HTML from the guide pages: tags, links and
  indentation such as `<p>Layer factories to create <a href="../../../../reference/…`. Tags and leading spaces are
  32% of that text, about 10% of the response.

**Approach:** Two more `read-tools/5` compaction rules, in the same style as the existing ones (short record IDs,
left-out defaults). `read-tools/4` is unchanged.

## Boundaries & Constraints

**Always:**
- Short section IDs: under `/5`, a section ID that is 64 lowercase hex characters is given as its first 16
  characters, wherever a section ID appears (`sections[].id`, `sectionId` in citations and search hits). Named IDs
  (`api`, `guide`, `explanation`, `example`, `subclasses`, …) are unchanged.
- `get_record` `sectionIds` accepts the 16-character form as well as the full ID, under `/4` and `/5`.
- Plain-text excerpts: under `/5`, a block with label `source excerpt`, kind `PARAGRAPH`, whose text contains an
  HTML tag, is given as plain text:
  - block tags (`p`, `div`, `li`, `ul`, `ol`, `dl`, `dt`, `dd`, `h1`–`h6`, `tr`, `table`, `pre`, `blockquote`,
    `br`) become line breaks; other tags are removed;
  - entities are decoded (`&lt;`, `&gt;`, `&amp;`, `&quot;`, `&apos;`, `&nbsp;`, numeric);
  - spaces in each line are collapsed, lines trimmed, empty lines dropped.
- Code excerpts (kind `CODE`, from Java sources) and text without tags are unchanged: `<` in code is code.
- Link text is kept; link targets are dropped. The section's `locator` and citation still point at the source lines.

**Never:** Change stored records, the index, ingestion or the build. Change `/4` responses. Change search ranking,
snippets or the projection check (search reads stored text, not the compacted response). Drop words from an excerpt.

## I/O & Edge-Case Matrix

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
| `/4` request | any | byte-identical to today |

</frozen-after-approval>

## Code Map

- `app/mcp/.../CompactResponse.java` -- the `/5` pass: add the section-ID rule and the excerpt rule next to the
  existing field rules; javadoc list of rules.
- `app/mcp/.../ReadTools.java` -- `fetch` (:222) section filter: match a selected 16-character ID against the
  first 16 characters of a 64-character section ID.
- `app/cli/.../preparation/ExplanationCompiler.java` (:198-202) -- where citation sections get their hash ID and
  `source excerpt` block (read only; explains which blocks are HTML).
- `app/mcp/src/test/.../CompactResponseTest.java` -- one test per rule.
- `app/cli/src/test/.../MvpConnectionTest.java` -- `sameValues`: a `/5` section ID may be the 16-character prefix
  of the `/4` one; a `/5` excerpt may be the plain text of the `/4` one.
- `docs/contracts/CHANGELOG.md` (read-tools/5 section), `plugins/luciad/skills/luciad-sdk/references/tools.md`
  (get_record `sectionIds`).

## Tasks & Acceptance

**Execution:**
- [ ] `CompactResponse` section-ID and excerpt rules, with unit tests for every matrix row
- [ ] `ReadTools.fetch` accepts short section IDs; test
- [ ] `MvpConnectionTest` `/4`-vs-`/5` rule
- [ ] CHANGELOG, `tools.md`, `5-9-compact-responses.md` note
- [ ] Check server on port 8767 against the live index copy; measure

**Acceptance Criteria:**
- Given the same 10 explanation records, when fetched under `/5`, then the response is at least 10% smaller than
  today's 314,602 bytes, and the note gives the figure.
- Given every explanation record that an agent fetched in the 14b and 14c reruns, then each `/5` excerpt contains
  every word of the `/4` excerpt's visible text, in order.
- Given a short section ID returned under `/5`, when passed back in `sectionIds`, then `get_record` returns that
  section.
- Given `/4`, then responses are byte-identical to today's on the 20 tasks' searches and fetches.
- Full test suite passes.

## Design Notes

Why 16 characters: the same length as short record IDs. A section ID only has to be unique within its record, which
has at most a few dozen sections, so a 16-character prefix of a SHA-256 cannot clash in practice; `fetch` still
compares against the record's own sections only. Why in the response and not at ingest: the stored excerpt is the
cited evidence and is used by search and the projection check; `/4` keeps it as stored.

## Verification

**Commands:**
- `app/gradlew -p app test` (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`) -- expected: all tests pass
- size and word check script against port 8767 -- expected: acceptance numbers above
