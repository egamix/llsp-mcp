---
title: 'read-tools/5: smaller get_record and check_symbols responses (section IDs, plain excerpts, links, hashes, toImplement)'
type: 'feature'
created: '2026-12-14'
status: draft
baseline_commit: 'd8df376'
route: 'dispatch'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/verification/5-9-compact-responses.md', '{project-root}/_bmad-output/planning-artifacts/response-cost-findings-2026-12-14.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `get_record` and `check_symbols` responses still carry text that agents get nothing from.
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

**Approach:** More `read-tools/5` compaction rules, in the same style as the existing ones (short record IDs,
left-out defaults). Nothing is lost: each value left out can be rebuilt from the rest of the response. `read-tools/4`
is unchanged.

## Boundaries & Constraints

**Always:**
- **Short section IDs.** Under `/5`, a section ID that is 64 lowercase hex characters is given as its first 16
  characters, wherever a section ID appears (`sections[].id`, `sectionId` in citations and search hits). Named IDs
  (`api`, `guide`, `explanation`, `example`, `subclasses`, …) are unchanged. `get_record` `sectionIds` accepts the
  16-character form as well as the full ID, under `/4` and `/5`.
- **Plain-text excerpts.** Under `/5`, a block with label `source excerpt`, kind `PARAGRAPH`, whose text contains an
  HTML tag, is given as plain text:
  - block tags (`p`, `div`, `li`, `ul`, `ol`, `dl`, `dt`, `dd`, `h1`–`h6`, `tr`, `table`, `pre`, `blockquote`,
    `br`) become line breaks; other tags are removed;
  - entities are decoded (`&lt;`, `&gt;`, `&amp;`, `&quot;`, `&apos;`, `&nbsp;`, numeric);
  - spaces in each line are collapsed, lines trimmed, empty lines dropped.
  Code excerpts (kind `CODE`, from Java sources) and text without tags are unchanged: `<` in code is code. Link text
  is kept; link targets are dropped. The section's `locator` and citation still point at the source lines.
- **Block links** (`sections[].blocks[].links[]`), under `/5`:
  - `label` is left out when it equals the link's `locator.relativePath`;
  - `sdkVersion` is left out when it equals the response's `sdkVersion`;
  - `originalTarget` that is a 64-character section ID of the same record is given as 16 characters (the
    section-ID rule); one that is a record ID follows the short record ID rule (16 characters when no other record
    of the build starts with them);
  - `locator` is left out when `originalTarget` names a section of the same record and the link's locator equals
    that section's `/4` locator.
- **Hashes and defaults**, under `/5`: `documentContentHash` and `pageContentHash` are left out; a block's `ordered`
  is left out when false; `locator.original.sourceSha256`, `locator.original.notesBaselineSha256` and a picture's
  `sha256` are given as 16 characters.
- **`check_symbols` `toImplement`**, under `/5`: an object keyed by declaring type, each value the list of that
  type's member signatures in today's order, for example
  `{"com.luciad.lucy.format.ALcyFormat": ["createGXYLayerFactory()", "isModelOfFormat(ILcdModel)"]}`. Types keep
  the order of their first member.
- The server keeps building the `/4` response, checking it against the full schema, and then compacting it, as
  today. The tool output schemas given to MCP clients allow the `/5` shapes (`toImplement` as an object).

**Never:** Change stored records, the index, ingestion or the build. Change `/4` responses. Change search ranking,
snippets or the projection check (search reads stored text, not the compacted response). Drop words from an excerpt.
Leave out a value that cannot be rebuilt from the same response.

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
| Link to a cited section of the same record | label = path, target = section hash, same locator | only `originalTarget` (16 characters) remains |
| Link to an API record | "API mention" note, target = record ID | `label` (the class name) and `locator` kept; `originalTarget` short; no `sdkVersion` |
| Link whose label differs from its path | Javadoc `see also` link | `label` kept |
| Link to a section, different locator | lines differ from the section's | `locator` kept |
| Record hashes | any FOUND record | no `documentContentHash`, `pageContentHash` |
| List block | `ordered: true` / `false` | kept / left out |
| `toImplement` | members of two types | object with two keys, members in order |
| `toImplement` empty or null | concrete type | left out, as today |
| `/4` request | any | byte-identical to today |

</frozen-after-approval>

## Code Map

- `app/mcp/.../CompactResponse.java` -- the `/5` pass: add each rule next to the existing field rules; javadoc
  list of rules. Link rules need the record's sections (for target and locator) and the response's `sdkVersion`;
  `toImplement` grouping goes in the existing `verdicts` post-pass.
- `app/mcp/.../ReadTools.java` -- `fetch` (:222) section filter: match a selected 16-character ID against the
  first 16 characters of a 64-character section ID. `shortId` is already passed to `CompactResponse` for record IDs.
- `app/cli/.../preparation/ExplanationCompiler.java` -- read only: citation sections get their hash ID and
  `source excerpt` block (:198-202); links to cited sections (:231, label = path, target = section ID) and to API
  records (:142, target = record ID).
- `app/domain/.../DocumentationPayload.java` (:34) -- `Link(label, originalTarget, sdkVersion, locator)`.
- MCP tool output schema for `check_symbols` (where the server builds the client schemas) -- `toImplement` object.
- `app/mcp/src/test/.../CompactResponseTest.java` -- one test per matrix row.
- `app/cli/src/test/.../MvpConnectionTest.java` -- `sameValues`: each `/5` value may be the compacted form of the
  `/4` one as defined above, and each left-out value must be rebuildable from the `/5` response.
- `docs/contracts/CHANGELOG.md` (read-tools/5 section), `plugins/luciad/skills/luciad-sdk/references/tools.md`
  (get_record `sectionIds`, check_symbols `toImplement` shape).

## Tasks & Acceptance

**Execution:**
- [ ] `CompactResponse`: section-ID, excerpt, link, hash/default and `toImplement` rules, with unit tests for every
  matrix row
- [ ] `ReadTools.fetch` accepts short section IDs; test
- [ ] Client output schema for `toImplement`
- [ ] `MvpConnectionTest` `/4`-vs-`/5` rules
- [ ] CHANGELOG, `tools.md`, `5-9-compact-responses.md` note
- [ ] Check server on port 8767 against the live index copy; replay the `get_record` and `check_symbols` requests
  of re-run (c) under `/4` and `/5`; measure

**Acceptance Criteria:**
- Given the same 10 explanation records, when fetched under `/5`, then the response is at least 10% smaller than
  today's 314,602 bytes, and the note gives the figure.
- Given the 22 `get_record` requests of re-run (c) replayed under `/5`, then their total is at least 15% smaller than
  today's `/5` (offline: 15.7% from the link, hash and ID rules alone), and the note lists how many of the six
  results over 50 KB fall under 36.5 KB.
- Given the 10 `check_symbols` requests of re-run (c), then their total is at least 8% smaller (offline: 8.9%).
- Given every explanation record that an agent fetched in the 14b and 14c reruns, then each `/5` excerpt contains
  every word of the `/4` excerpt's visible text, in order.
- Given a short section ID returned under `/5`, when passed back in `sectionIds`, then `get_record` returns that
  section.
- Given `/4`, then responses are byte-identical to today's on the 20 tasks' searches and fetches.
- Full test suite passes.

## Design Notes

Why 16 characters: the same length as short record IDs. A section ID only has to be unique within its record, which
has at most a few dozen sections, so a 16-character prefix of a SHA-256 cannot clash in practice; `fetch` still
compares against the record's own sections only. Record IDs in `originalTarget` use the existing uniqueness-checked
rule, since they are looked up across the build. File hashes (`sourceSha256`, …) are provenance, not lookup keys, so
a prefix is enough to compare two answers.

Why in the response and not at ingest: the stored excerpt and links are the cited evidence and are used by search
and the projection check; `/4` keeps them as stored.

Left out of this spec (they drop information, see the findings): search linked records, links on "API mention"
notes, a `brief` option for `check_symbols`. The wrong `TLcyXMLAddOnLoader` usage rule is a separate bug.

## Verification

**Commands:**
- `app/gradlew -p app test` (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`) -- expected: all tests pass
- replay and size script against port 8767 -- expected: acceptance numbers above
