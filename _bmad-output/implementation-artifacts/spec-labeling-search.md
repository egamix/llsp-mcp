---
title: Find map-labeling guidance with either spelling
type: fix
created: '2026-12-03'
status: done
route: oneshot
review_loop_iteration: 1
context:
  - app/search-lucene
---

## Intent

An ordinary MCP search for `labelling data` should surface guidance about adding or placing labels on map data. British and American spellings should find the same material. Keep exact API lookups and source filters working and reuse the published SDK index.

## Implementation Notes

Expand the spelling variants in prose, notes, and excerpt highlighting at query time. Treat both spellings as one term for ranking approved explanations. A multi-term labeling query gives extra weight to records whose prose matches a labeling spelling plus at least one other query term.

## Verification

- The blind review flagged that single-term labeling matches could receive the bonus and that deduplicating unrelated repeated words could change their scores. The final patch requires an additional matching term and limits scoring deduplication to spelling variants.
- All 26 search, retrieval, and exact-resolution tests passed. The search regression tests both spellings, highlights, single-term distractors, and an exact API lookup.
- On the running MCP server with the existing Luciad SDK 2024.0 index, `labelling data` and `labeling data` returned the same ten records in the same order. The GXY dynamic-data sample explanation ranked first with citations to the official description and Java code. The GXY and Lightspeed basic labeling tutorials ranked fourth and fifth.
- `TLcdGXYLabelPlacer` resolved exactly and ranked first in ordinary search. The decluttering, layer factory, and custom styler queries continued to find approved explanations.
