# Hybrid search compared with keyword search (Work Items 4.3–4.5)

Run 2026-12-03 on the full 2024.0 corpus, through MCP, on a separate index and port 8770. The
[tasks and expected sources](4-3-search-comparison-tasks.json) were committed in `1e5e723` before any
hybrid search ran. Both modes ran every task five times with `pageSize` 10 and no filters.
Tool: `tools/compare-search/compare_search.py`. [Raw results](4-3-search-comparison-results.json).

This measures whether search finds the expected sources. It says nothing about coding results; that is
Feature 10.

## Result

Hybrid was better on 9 of 20 tasks, the same on 10 and worse on 1 (T13). On the 14 tasks never run
before, it was better on 5, the same on 8 and worse on 1. On 5 tasks (T02, T05, T07, T12, T15) neither
mode found an expected source. Most gains are small: one relevant hit, at rank 6 to 10 in T03, T10, T11
and T14. The five tasks keyword search was expected to win (T16–T20) came out as four ties and one
hybrid gain.

"First" is the rank of the first relevant hit in the top 10; "found" is the number of relevant hits.

| Task | Query | Keyword first / found | Hybrid first / found | Hybrid, first run (see below) | Keyword ms median / max | Hybrid ms median / max | Hybrid is |
|---|---|---|---|---|---|---|---|
| T01 | labelling data | none / 0 | 2 / 1 | 2 / 1 | 24 / 95 | 159 / 171 | better |
| T02 | add text next to features on the map | none / 0 | none / 0 | none / 0 | 27 / 74 | 153 / 186 | same |
| T03 | let the user edit a shape by dragging its points | none / 0 | 8 / 1 | 9 / 1 | 30 / 36 | 132 / 140 | better |
| T04 | show live moving tracks with history trail | 1 / 2 | 1 / 3 | 1 / 3 | 31 / 35 | 121 / 150 | better |
| T05 | draw a distance measuring tool on the map | none / 0 | none / 0 | none / 0 | 27 / 37 | 113 / 118 | same |
| T06 | load a GeoJSON file | 3 / 1 | 2 / 2 | 2 / 2 | 33 / 37 | 111 / 125 | better |
| T07 | let people reverse their last change on the map | none / 0 | none / 0 | none / 0 | 31 / 43 | 130 / 144 | same |
| T08 | hide a layer until the user zooms in far enough | 1 / 1 | 1 / 1 | 1 / 1 | 26 / 39 | 116 / 130 | same |
| T09 | save a screenshot of the map as a georeferenced image | 4 / 1 | 2 / 1 | 2 / 1 | 35 / 38 | 124 / 137 | better |
| T10 | UI freezes while a large dataset loads, do the work in the background | none / 0 | 6 / 1 | none / 0 | 33 / 38 | 125 / 148 | better |
| T11 | information window that pops up and points at an object | none / 0 | 9 / 1 | none / 0 | 30 / 38 | 113 / 119 | better |
| T12 | stop the user from moving the camera below the ground or outside an area | none / 0 | none / 0 | none / 0 | 32 / 35 | 125 / 139 | same |
| T13 | find the quickest path through a road network | 3 / 2 | 8 / 1 | 8 / 1 | 29 / 35 | 119 / 132 | worse |
| T14 | compute how big a polygon is in square metres | none / 0 | 10 / 1 | 9 / 1 | 32 / 39 | 114 / 150 | better |
| T15 | show where many points are concentrated using colours | none / 0 | none / 0 | none / 0 | 32 / 36 | 98 / 120 | same |
| T16 | com.luciad.netcdf.cachedir | 1 / 2 | 1 / 2 | 1 / 2 | 25 / 27 | 98 / 107 | same |
| T17 | NVIDIA threaded optimization setting | 1 / 1 | 1 / 1 | 1 / 1 | 22 / 39 | 102 / 111 | same |
| T18 | ProGuard configuration obfuscation | 1 / 6 | 1 / 6 | none / 0 | 26 / 30 | 127 / 144 | same |
| T19 | cpg file character encoding SHP | 1 / 3 | 1 / 3 | 1 / 3 | 31 / 34 | 116 / 121 | same |
| T20 | vertical exaggeration of elevation | none / 0 | 3 / 1 | 3 / 1 | 36 / 36 | 102 / 110 | better |

T13 got worse because large routing samples matched both lists and displaced two network-analysis
explanations. Reciprocal rank fusion favours records found by both searches.

`labelling data` has labelling guidance at rank 2, without any labelling rule: the "The full code"
section of the basic labelling tutorial. It is the only relevant hit in that top 10.

## First run and the fix made after it

The first run used Lucene's approximate graph search. T18 dropped from six relevant hits to none, with
unrelated imaging classes as vector hits, so the index was checked for a defect:

- Stored vectors were right. On 400 random passages the in-app model agreed with them at cosine 0.9993 or
  better.
- The graph search was wrong. Compared with a full scan, it returned 97, 42, 86, 89 and 91 of the true 100
  nearest records for five queries (T01, T18, T07, T15, T19). All six best matches for T18 were missed.

Vector search now scans all vectors exactly and returns 100 of 100 on the same queries. The fix was chosen
from this recall measurement, after seeing the first run's results, and those five queries are comparison tasks.
The fusion constants (60 and 100) did not change. Exact search changed T10 and T11 from no relevant hit to one,
restored T18, and moved T03 from 9 to 8 and T14 from 9 to 10. It costs about 45 ms per query. The
index still contains the graph, which is no longer used.

## Exact symbols

130 exact names (five from the spec and plugin docs, the rest picked by position in the Javadoc file list)
ranked first with `matchedBy: COORDINATE` in default search: 130 of 130. The committed list also held 24 Javadoc
`class-use` pages by mistake; they are not types and were removed after the run.

## Keyword mode is unchanged

A copy of the live bundle `b-a8f8520e…` was served with the new code and compared with the live server
(read-only queries) on the 20 tasks and 130 names. Record IDs, order, `matchedBy` and snippets were identical
for `mode: LEXICAL` and for default `read-tools/3`: 0 differences in 150 queries. It also reports vector state
`NONE`. Comparing the live server with the newly ingested build gave 10 differences in order, all on
long member signatures. The code gives identical results on the same index, so the difference comes
from the index. The likely cause is the order of equal scores; it was not traced further.

## Latency and memory

Four requests at once, 100 requests per mode, no errors. Server on the owner's i9-12900H.

| | Keyword | Hybrid | Target |
|---|---|---|---|
| p50 | 24 ms | 143 ms | |
| p95 | 38 ms | 176 ms | 2 s |
| max | 40 ms | 193 ms | |

Server memory after the run: 1.65 GiB working set, 1.7 GiB peak, 1.2 GiB private
(target 8 GiB). The vector index on disk is 400 MB.

## Build

Build `b-f18b8d9f…`: 139,494 records, 112,800 embedded as 124,217 passages, 26,694 skipped as signature-only.
All skipped records are API records and none has prose to embed. Exact count, replacing an earlier approximate one:

| Skipped because the record has only a signature and | Records |
|---|---|
| nothing else (the 13,700 the spec expected) | 13,703 |
| links: `specified by`, `overrides`, `see also` | 11,480 |
| `Deprecated` with no explanation, some with links | 1,254 |
| a `since` version or a list of types, some with links | 254 |
| a `throws` entry with no text, with links | 3 |
| Total | 26,694 |

The blank `Deprecated` blocks are in the source: all 6,203 stored blank blocks match 6,203 Javadoc entries with the
label alone. Skipped records remain in exact and keyword search. They have no vector.

Ollama 0.40.16 made the vectors in 47 minutes; the probe's lowest cosine was 0.99965. The second `ingest`
took 6 minutes, and publish and activate took about a minute each.
