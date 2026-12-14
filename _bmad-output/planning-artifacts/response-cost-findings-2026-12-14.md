# Response cost: more cuts (2026-12-14)

Source: every MCP response of Observer sites re-run (c) (`local/rerun-2026-12-14c/`, image `41438fe`,
`read-tools/5`): 20 search, 22 get_record (6 of them spilled to files), 10 check_symbols. Each cut was applied
offline to these responses; the saving is measured, not estimated. Already specified on this branch and not
counted here: search summaries and the short snippet window, short section IDs, plain-text source excerpts.

## Where the bytes are

| Tool | Bytes | Largest parts |
|---|---|---|
| get_record | 668 k (22 calls) | block text 33-42%, block `links` 27-32%, record citations 6-8% |
| search_knowledge | 205 k (20 calls) | snippets 26%, linked records 37% (`linkedRecords` 20.5% + `hits[].linked` 16%), citations 19% |
| check_symbols | 109 k (10 calls) | usageRules 21%, toImplement 20%, input 18.5%, selectedRecordId 10%, qualifiedName 9%, modifiers 7.5% |

## Cuts that lose nothing

| # | Cut (`/5` only) | Saving |
|---|---|---|
| 1 | get_record link entries: leave out `label` when it equals the link's path, `sdkVersion` when it equals the response's, give `originalTarget` hashes as 16 characters | 6.8% of get_record |
| 2 | get_record link `locator` when the target section is in the same record (the section already carries it) | 3.5% |
| 3 | get_record `documentContentHash`, `pageContentHash` (no request takes them back) and block `ordered: false` (a default) | 3.7% |
| 4 | Every other 64-character hash ID as 16 characters | 1.7% |
| 5 | check_symbols `toImplement` grouped by declaring class: `{"com.luciad.lucy.format.ALcyFormat": ["createGXYLayerFactory()", …]}` instead of repeating the class on each member | 8.9% of check_symbols |

Together: get_record about 16% smaller, check_symbols about 9%.

## Cuts that drop something

| # | Cut | Saving | What is lost; evidence |
|---|---|---|---|
| 6 | Search linked records: off by default in `/5`, with a request option to turn them on; or only the top 3 hits with 3 links each (today 5 × 6) | 38% of search (off) | Of 88 records the agent fetched, 14 were seen only as a link; 550 links were shown. In (b): 12 of 110. The other links were never used. |
| 7 | get_record "API mention" note blocks without their links | 6.5% of get_record | Where in the guide each API is mentioned. The API name stays and can be looked up. |
| 8 | check_symbols `brief: true` request option: only `input`, `proof`, `selectedRecordId` and failures in full. The skill tells the final after-edit check to use it. | up to 33% of check_symbols | Usage rules on the final check. In (c), 165 of 459 verdicts were names already checked earlier in the run (33% of verdict bytes). |

## Other findings

- **Spills cost calls.** 6 get_record results (50-99 KB) were written to files. The agent then spent 7 Bash
  calls reading them with scripts. The client's limit lies between 36.5 KB (largest result kept) and 50.5 KB
  (smallest spilled). With cuts 1-4 and the plain-text excerpts the six become 51.7, 48.6, 47.3, 32.6, 40.8 and
  70.5 KB: one surely under the limit, three possibly.
- **Wrong usage rule.** The `TLcyXMLAddOnLoader` sentence came back on 9 verdicts in (c) (7 in (b)) and is unrelated
  to those names. This is a correctness bug, already noted in the re-run rules (R6).
- **Usage rules do not repeat within a call** (215 rule texts, 67 distinct, but across calls): a per-call rule
  table saves nothing (measured −1%).
- `index_status` is 1 call of 1.2 KB: not worth changing.

## Suggested order

1. Cuts 1-5 (no loss, contract `/5` only): one spec together with the section-ID and excerpt spec.
2. Cut 6 (linked records) and cut 8 (`brief`): each needs a re-run to show agents do not miss them.
3. The wrong-rule bug: separate fix.
