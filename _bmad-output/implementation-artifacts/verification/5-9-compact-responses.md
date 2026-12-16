# Work Item 5.9: compact responses, `read-tools/5` (2026-12-14)

Why: in the Observer sites re-run ([report](rerun-2026-12-14/report.md)) the MCP arm compacted its context
3 times; each search response was 19.6–27 KB of JSON.

## What changed

`read-tools/5` answers exactly as `read-tools/4`. The server builds the `/4` response, checks it against the full
schema, then leaves out null, empty and repeated values; record IDs are cut to 16 characters when unique and
`symbol` is the readable name. Rules: [contract CHANGELOG](../../../docs/contracts/CHANGELOG.md). Code:
`app/mcp/src/main/java/com/luciadmcp/knowledge/mcp/CompactResponse.java`, `ReadTools.call`.

- Short IDs are checked per ID against the catalog when the response is made (one indexed range query): the
  16-character form is used only when no other record of the build starts with it, otherwise the full ID. The
  acceptance criteria asked for a build-validation check; the per-response check covers every build without
  reingestion and cannot go stale. `get_record` and `get_relationships` accept both forms.
- MCP clients are given the response schemas without `required` / `dependentRequired` lists (fields may be left
  out); the schema files keep them and describe the `/4` shape.
- `read-tools/2` to `/4` are unchanged. The plugin (0.2.3), skill, tool reference, `.java` edit hook and the
  server instructions now use `read-tools/5`.

## Checks

- `MvpConnectionTest.compactResponsesKeepEveryValueOfTheFullOnes`: for search, resolve, get_record,
  get_relationships and check_symbols, every value of the `/5` response equals the `/4` one (short IDs as
  prefixes, readable symbols), every value left out is one of the documented omissions, both pass the advertised
  schema, and `/5` is smaller. A short ID fetches its record and seeds the graph; a readable symbol resolves
  `EXACT`. Full test suite passes.
- Live build b-032ba5ca, same server, `tools/response-size/measure.py` (20 committed search tasks, hybrid, 10 hits;
  get_record on ILspView and TLcdVectorModel; check_symbols on 6 names; get_relationships IN on TLcyLOSAddOn):

  | Tool | `/4` bytes | `/5` bytes | Smaller by |
  |---|---|---|---|
  | search_knowledge (average of 20) | 18,327 | 10,979; 10,754 without source evidence hashes; 9,195 with linked records listed once without citations; 8,321 without implied knowledgeKind, record proof NOT_APPLICABLE and trace | 40%; 41%; 50%; 55% |
  | get_record ILspView | 8,550 | 5,105 | 40% |
  | get_record TLcdVectorModel | 4,955 | 2,817 | 43% |
  | check_symbols (6 names) | 9,458 | 8,059 | 15% |
  | get_relationships | 6,764 | 4,230 | 37% |

  In `/4` search responses, record IDs were 14.4% of the bytes, `buildId` 5.0%, `symbol` 4.9%, governance
  about 6%; in `/5` the snippet is the largest field (24%). check_symbols shrinks least because most of it is
  `toImplement` and usage rule text.
- The 20 search tasks return the same hits in the same order under `/4` and `/5`.
- Live container redeployed 2026-12-14 with image `luciad-mcp-gpu:7477ebd` (also tagged `live`); a `/5` search
  and a `get_record` on a short ID from it work. Later the same day image `793924e` (source evidence hashes left out). Image rollback: retag `luciad-mcp-gpu:c5c6750` as `live`, then
  `compose up -d` (and revert the plugin to `read-tools/4`).

Later the same day (owner, 2026-12-14):

- Source evidence hashes (`sourceId`, `sourceHash`) left out: search 10,979 to 10,754 bytes (image `793924e`).
- Linked records: `linked` was 34% of a search response, about 12 per search; 23% were repeats. In the
  Observer sites re-run the agent fetched 10 of its 77 records from `linked` only, all API classes or guides chosen
  by title. Listing each linked record's type and title once in `data.linkedRecords` (as graph results list nodes
  once) saved only 4% on its own (3 of 20 responses grew up to 3%, because the ID is written twice). Leaving out
  linked citations as well (`get_record` returns them) brings search to 9,195 bytes: 14% below the earlier `/5`
  (3–27%), 50% below `/4`, same hits on all 20 tasks. Image `14f0a54`, plugin 0.2.4.

- Implied `knowledgeKind`, a record's `proof: NOT_APPLICABLE` and the diagnostic `trace` left out: search
  9,195 to 8,321 bytes (7-14% per task), get_record 4-7%, check_symbols 5%, graph 6%; same hits. Image `eb9717b`,
  plugin 0.2.5.

- check_symbols: an `EXACT` verdict leaves out the standard reason (a note after it stays) and `qualifiedName`
  when it equals the input; `usageRulesTruncated` and a rule's `forImplementers` when false; a rule's `recordId`
  when it is the verdict's own record. Applied to the 13 recorded check_symbols responses of the
  [Observer sites re-run](rerun-2026-12-14b/report.md) (`trace` already removed): 229,771 to 160,925 bytes, 30% smaller
  (average 17.7 to 12.4 KB). Unit test and the `/4`-vs-`/5` test pass. Plugin 0.2.6. Live 2026-12-14 in image `41438fe`.

Agent run: the Observer sites [re-run with `/5`](rerun-2026-12-14b/report.md) (image `14f0a54`) compacted its
context twice instead of three times, held 39% less MCP text and finished in 909 s instead of 1052 s.

Not checked: `tools/contracts/verify_contracts.py`
needs the Python `jsonschema` package, which is not installed here; it was not run.

Stage 1 of the follow-up (2026-12-15, branch `5-9-smaller-responses`, built and checked on a check server, live server unchanged;
owner review pending): [smaller responses and Haiku-run fixes](5-9-smaller-responses.md). Search hits carry a one-sentence
`summary` instead of the snippet (search responses 8,321 to 6,727 bytes), `get_record` is 22-42% smaller and held to 32,768 bytes
by default with sections in pieces when needed, `check_symbols` is 8.9% smaller before `path` and `throws` are added, and a
request without `contractVersion` is served as `read-tools/5`. Same hits as the live server on 192 queries.

Parts H and G (2026-12-15) and E, C, F (2026-12-16) on the same branch: [checks](5-9-smaller-responses.md) (E: rerank the keyword and vector top 10, target missed; C: parent text for subclass docs, vectors not yet embedded; F: sample applications as a unit, passes).
