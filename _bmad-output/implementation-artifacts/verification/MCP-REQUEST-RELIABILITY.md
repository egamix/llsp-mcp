# MCP request reliability verification

Executed 2026-11-04 on Windows, Microsoft JDK 21.0.5.11. The running MCP server and installed
distribution were preserved. Candidate code came from `:cli:distZip`, extracted under
`app/build/request-reliability/candidate`; both replay processes were temporary, sequential
JVMs on port 18766. No publication, activation, ingestion, conversion or catalog migration ran.

Source SDK: **2024.0**. Build:
`b-33844215c3cd503c1554b33c82c051d3e330b6d0f9ceaa451da3d7c23f15a1de`.
Index: `app/build/story-9-2-index`. Both processes admitted the existing sealed bundle through
`BundleRepository.validate`; all asset SHA-256 values before and after each replay matched.
No schema, runtime, recipe, identity, lexical-index or contract-version change was made.

The reproducible [replay harness](RequestReliabilityReplay.java) records full requests and
responses in `app/build/request-reliability/{baseline-isolated,candidate}.json`. Its compact,
retained [results](mcp-request-reliability-results.json) include timings, errors, memory and
the unchanged asset fingerprints. Baseline used the existing installed distribution; candidate
used the archive built from this branch. Timings include the local HTTP client round trip and
response validation. Cold means the first tool query in a fresh JVM; OS file caches were warm.

| Probe | Isolated baseline | Candidate |
|---|---|---|
| Original broad query, first/warm | 587.09 / 144.41 ms, 15 hits | 522.51 / 71.06 ms, 15 hits |
| Original 21-symbol batch, two runs | 1057.92 / 1040.07 ms, incomplete | 44.58 / 18.47 ms, 21 EXACT verdicts |
| 50 known types in record-ID order | 12.16 ms, 50 EXACT | 16.66 ms, 50 EXACT |
| Three six-call bursts | 12 EXACT, 6 WORK_LIMIT | 18 EXACT, 7.86–17.79 ms/call |
| Batch explicit work=1 / executionMillis=1 | Incomplete evidence | 21 visible incomplete verdicts each |
| Broad search explicit executionMillis=1 | DEADLINE | DEADLINE |

The original broad request was:

```json
{"contractVersion":"read-tools/2","sourceSdkVersion":"2024.0","query":"create selectable Lightspeed shape layer model polygon outline fill style","pageSize":15}
```

The original comparison recorded a DEADLINE, but this was not reproduced in these later
baseline replays: the existing warm server also answered it in 157 ms. Thus the evidence
establishes useful default-budget search results, not that every baseline broad search failed.
Both broad-query responses retain honest LOWER_BOUND/truncated search windows; this is not
batch incompleteness. The harness validates response schemas and the actual SDK/build and
nonempty source locators on returned search citations. Candidate batches require EXACT for
every input; the original ordered names are loaded from the parent's captured baseline file.

Startup was 54.60 s baseline versus 55.04 s candidate, an observed increase of 0.44 s. Used Java
heap immediately after admission/startup was 209,993,088 B versus 278,284,960 B (increase
68,291,872 B); after replay it was 197,699,840 B versus 328,865,248 B. These are single-run,
uncollected heap observations with normal GC and filesystem-cache variability, not a retained
map-size estimate or peak-memory guarantee. The immutable map retains validated catalog
records and remains bounded by the existing catalog record/text admission limits; it has
no per-query cache. Startup requires no new database or stored index.

Verification passed:

- `:catalog-sqlite:test :retrieval:test :mcp:test :cli:test checkDependencyDirection`: 212 tests,
  zero failures, one existing Windows symlink test skipped. Required matrix tests all ran.
- Catalog tests cover deterministic candidate parity, result limits, concurrent WAL deletion
  with the pinned alias snapshot, malformed/invalid build rejection, closed-source rejection,
  and unchanged database bytes.
- Admission tests cover four executing calls, two FIFO waiters, seventh-call rejection,
  expiry, interruption with flag preservation, shutdown wakeup, reservation recovery and
  dispatcher failure. HTTP Host/body/framing checks and optional stdio tests still pass.
- Boundary tests cover 50 ordered EXACT verdicts, work exhaustion with all verdicts preserved,
  omitted batch time beyond one second, and explicit short-time exhaustion. The latter caught
  a missing post-resolution deadline check, now fixed before an EXACT verdict is emitted.
- `tools/contracts/verify_contracts.py`: 136 synthetic schema/example/adverse checks passed.
- Skill frontmatter validation passed for repository and installed `luciad` guidance. Relative
  links resolve; body/tool reference equality verified. Installed frontmatter and connection
  metadata were preserved.
- `graft build` refreshed the local graph.

To rerun, compile the harness with the candidate archive's `lib/*` classpath, then run it with
`java -Djdk.net.unixdomain.tmpdir=D:/tmp/jdk -cp "<harness-classes>;<distribution>/lib/*"
RequestReliabilityReplay <indexRoot> <baseline.json> <output.json> candidate` (use `baseline`
for the old distribution). Quote the entire `-D...` argument in PowerShell. The harness
requires free port 18766 and never changes the active pointer. Use the existing Gradle cache
and Java socket-directory settings from the spec when rebuilding.

Independent review found no high-confidence defects. After review, the parent rebuilt the
installed distribution, replaced the old process and confirmed the live endpoint at
`http://127.0.0.1:8766/mcp` is ACTIVE on the same SDK/build. Live connector replay:

- Original 21-symbol batch: 53 / 30 ms, both complete with 21 EXACT verdicts.
- Six concurrent lookups: all six EXACT without errors, 109–114 ms including connector overhead.
- Original broad search: 306 ms, 15 hits, no error, honest LOWER_BOUND/truncation retained.
- All 30 published asset hashes still match the pre-change inventory after deployment.

Live measurements are in `app/build/request-reliability/live-results.json`; startup logs
are beside that file. The remaining operational limitation is startup validation cost;
this change does not remove it. Existing implementation commits were preserved; for
cherry-picking, admission commit `c8a6fb6` and budget commit `fb711b2` must be taken together
because the former's default-budget test references the helper introduced by the latter.
