# SDK configuration files in the index (2026-12-14)

Owner request 2026-12-14: ingest the SDK's XML, `.cfg`, properties and other configuration files. The Observer
sites re-run ([report](rerun-2026-12-14/report.md)) showed the gap: the MCP arm could not find `addons_data.xml`
or `TLcyLOSAddOn.cfg`.

## What was built

- `tools/config-files/collect.py` copies 540 files from the 2024.0.07 install into `local/config`
  (410 `.cfg`, 82 `.xml`, 18 `.properties`, 14 `.sld`, 9 `.xsd`, 7 launch scripts).
- `cli ingest --config <folder>` stores each file as one `EXAMPLE` record titled with its install path:
  a summary line (kind and base name), the `com.luciad` classes it names, then the text verbatim. Every
  named class is a `USES_TYPE` link, so `get_relationships` (direction `IN`) on an add-on class finds the
  add-on lists that load it.
- 519 records; 21 files skipped (empty or one byte). 68 records name classes, 679 links. No new ingest
  failures (30,566 recoverable, the same as b-832fc279).
- Build **b-032ba5ca**, live 2026-12-14 in the container server. Same inputs as b-832fc279 plus `--config`.

## Regression found and fixed before going live

The first build (b-1f52c9a0) titled every record `Configuration <path>` and wrote "configuration file" in
each summary. Example titles also feed the keyword camel-case field (2× boost), so all 519 records matched
"configuration" there. Live, "TLcyLOSAddOn configuration file" lost the API page from the top 5: unrelated
`.cfg` files took places 2 to 6. The file name itself was not a keyword: the tokenizer keeps
`TLcyLOSAddOn.cfg` as one term.

Fix (d46a595): the title is the path alone, and the summary writes the base name as its own word. The
record format version (`config-records/2`) is now part of the build ID; without it the changed code resumed
the finished build b-1f52c9a0 and changed nothing. Live was rolled back to b-832fc279 while the fix was built.

## Checks (b-832fc279 vs b-032ba5ca, same server code, CPU reranking)

- 130 exact symbol names: all still first.
- 20 committed search tasks (4.3): unchanged except T06 "load a GeoJSON file", hybrid, first relevant hit
  2nd to 3rd (`TLcyGeoJsonAddOn.cfg` entered 6th); still 2 relevant hits.
- 130 idea questions: totals unchanged (138 found as hits, 201 with topics, 87 first). Five questions
  moved one place: four up, one down (AIS idea 8th to 9th).
- Ten configuration-style questions, top 10 hybrid:
  - "TLcyLOSAddOn configuration file": API page 2nd as before, the `.cfg` now 6th.
  - "change the default line of sight radius in Lucy": `LOSLegendAddOn.cfg` 3rd, `TLcyLOSAddOn.cfg` 5th
    (neither before).
  - "which add-ons does Lucy load addons.xml": `addons.xml` 5th.
  - "logging properties configuration": `logging.properties` 1st to 3rd.
  - "configure map units in Lucy": `map_units.cfg` 1st.
  - "TLcyLspMapAddOn config": six `TLcyLspMapAddOn*.cfg` files fill the top 6, and the API page moved
    3rd to 9th.
  - "ProGuard configuration obfuscation": unchanged.

Scripts and raw results: `local/analysis/build-live-config.sh`; `D:/tmp/config-check/` (not in git).
