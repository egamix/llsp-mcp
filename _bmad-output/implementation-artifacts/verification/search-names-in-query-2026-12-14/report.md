# Search: code names inside a query (2026-12-14)

Branch `search-names-in-query`. Owner request after the [Observer sites re-run](../rerun-2026-12-14b/report.md):
the query "Lucy add a new model to the map as a layer: Lucy format with ALcyLspFormat and layer factory,
ILcyModelContentType, adding layer to the map view" did not return the `ALcyLspFormat` or `ILcyModelContentType`
records. The agent searched again two calls later for `ALcyLspFormatAddOn`.

## Cause

Search looked up an exact name only when the whole query is one name
(`CitedRetrieval.search`). A name inside a sentence became an ordinary keyword with a small (×2) prefix boost,
which also matches every member of the type and every type whose name starts with it. In the re-run, only 5 of 24
type names in sentence queries came back as their own record.

## Change

A query that is not itself a name is scanned for code names: a package, a `#member`, or a capital after a
lower-case letter or digit (`ALcyLspFormat`, `ILspView`; not `Lucy`, `Lightspeed`, `JPanel`). Each name is looked
up as `resolve_symbol` would; if it is not exact, the name without `#member` and then without trailing `.names`
(`ILcyActiveSettable.SMALL_ICON`, then `ILcyActiveSettable`). The first exact form counts. Up to 8 lookups and
3 records; these go first with `matchedBy: COORDINATE`, like the record of a one-name query. Ambiguous and
unknown names count for nothing. The response `proof` is unchanged. Continuation tokens of earlier servers are
refused (`backend/2`), since the order changed. This is the same idea as symbol search in code search tools
(identifiers in a query are looked up as symbols); prior art, not new.

## Checks

Old: live server (image `eb9717b`, GPU reranking). New: this branch on port 8767 (CPU reranking), same build
b-032ba5ca, same index copy. Hybrid, 10 hits. Data: [results.json](results.json).

- **20 committed search tasks:** same hits in the same order on both servers (they contain no code names that
  resolve). This also shows that GPU and CPU reranking order these the same.
- **130 exact names** (`tools/compare-search/exact-symbols.json`), one name per query: all 130 still first.
- **42 real agent queries with code names** (every such `search_knowledge` query in the local Claude Code
  transcripts): 35 now put 1–3 named records first (20 one, 13 two, 2 three); in 14 cases the record was
  already in the top 10 and moved up, in the others it was new. Each new record pushes the old 10th hit out
  (38 hits: 23 API, 9 guide, 6 example).
- **Records the agents opened afterwards** (get_record / get_relationships in the same transcripts): 11 of the
  records that are now in the top 10 were opened by the agent with a separate call; 1 record that dropped out
  was opened (the editable-format tutorial section, old rank 9, in the query above).
- **Unit tests:** names in a sentence, member and field forms falling back to the type, ambiguous and unknown
  names, plain words, hybrid fusion order after the named record. Full test suite passes (603).
- **Cost:** keyword search of the query above, 49.5 ms with the two lookups against 33.9 ms with the names
  written in lower case (median of 6).

The 7 queries that pin nothing name a type that does not exist (`TLcyAddOn`, `TLcyApplicationPaneTool`), a
sample class, or no SDK name (`GeoTIFF`, `LuciadFusion`, `WCSCommandDispatcherFactory`).

Live 2026-12-14: image `luciad-mcp-gpu:41438fe` (tagged `live`). On the live server all 42 queries return the same
hits as the check server, and all 130 exact names are first. Image rollback: retag `luciad-mcp-gpu:eb9717b` as
`live` and `docker compose -f deploy/gpu/compose.yaml up -d`.

Not checked: an agent run with the change.
