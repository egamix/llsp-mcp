# Compare Luciad retrieval approaches

The installed `luciad-local` skill is a locally authored direct-file baseline based on
Luciad's published documentation-navigation approach. It is not the official 2026 skill.
It reads the installed 2024.0.07 release; the existing `luciad` skill uses the MCP.

Use two fresh chats (three with the Grounded Docs arm) in the same target Java project, with the same model, reasoning setting,
starting code and task. Run them sequentially and restore the same starting code before the
second run. Keep answers and retrieved context from one run out of the other.

Start the local-file chat with:

> Use $luciad-local for this task. Use only the installed Luciad 2024.0.07 Javadoc.
> Do not use MCP, online sources, articles, sample code or training decks. Complete the
> coding task below and compile/test using the project's existing setup. Report elapsed
> time and verification performed.

Start the MCP chat with:

> Use $luciad for this task. Use the Luciad MCP with sourceSdkVersion 2024.0 for Luciad
> evidence. For this comparison use only API and narrative documentation, not GUIDE or
> EXAMPLE records. Do not search the installed SDK documentation or samples directly or
> browse online. Complete the coding task below and compile/test using the project's
> existing setup. Report elapsed time and verification performed.

Append the identical actual coding task to each prompt. Access to project code and SDK
libraries for compilation is allowed in both runs. The instructions restrict retrieval,
not ordinary coding patterns.

The two prompts above are a Javadoc-only comparison. When they were written, the served build held
only Javadoc and converted decks; it now also holds samples, guide articles, approved explanations, idea
groups and picture descriptions. Inspect the returned recordType in MCP searches. A practical-workflow
trial can allow each approach all its sources, but record the corpus difference instead of attributing
every difference to retrieval. Record the served build ID for reproducibility.

Compare time to a working solution, compile/test results, corrections needed, and tool calls
or token usage if the client exposes them. Separate server startup/index preparation from
ordinary requests against an already running MCP. Do not claim timing that was not measured.

To check the local-file skill itself, use it on a known API lookup and confirm that it
searches local files and cites the selected release. No SDK reingestion or server restart
is needed to select either skill.

### Third arm: Grounded Docs (added 2026-12-12)

[Grounded Docs](https://github.com/arabold/docs-mcp-server) (`@arabold/docs-mcp-server`) is the
closest generic product: a local documentation MCP server with keyword and vector search, combined by
reciprocal rank fusion, and support for several library versions, but no API parsing, name checks or
sample-to-API links.

This arm compares whole products over the same source files, not single parts. The luciad-mcp arm also
has the `luciad-sdk` skill, the `.java` edit hook, its server instructions, cross-encoder reranking,
approved explanations, idea groups and picture descriptions. A difference in results therefore cannot
be credited to API parsing, name checks or sample links alone; record which of these the luciad-mcp
agent actually used.

Setup, before the timed run:
- Install a pinned version and record it. Turn off its usage telemetry as its docs describe.
- Index the same source files the served luciad-mcp build used, as local `file://` folders: the
  Javadoc tree, the samples, and the converted guide markdown (not the original PDF/PPTX), under
  library `luciad` and version `2024.0`. Record any input it cannot read.
- Embeddings: luciad-mcp embeds queries with the EmbeddingGemma model file mounted in its container
  (q8). Give Grounded Docs the same model and quantization through Ollama, and record the model file,
  Ollama version and any query prefix each side uses.
- Register it as the only documentation MCP server in that chat. Record indexing time separately.

Start the Grounded Docs chat with:

> Use the Grounded Docs MCP, library `luciad` version 2024.0, for Luciad evidence. Do not use
> the luciad MCP or skill, search the installed SDK documentation or samples directly, or browse
> online. Complete the coding task below and compile/test using the project's existing setup.
> Report elapsed time and verification performed.

In a run with this arm, start the luciad-mcp chat with this prompt instead of the Javadoc-only one:

> Use $luciad for this task. Use the Luciad MCP with sourceSdkVersion 2024.0 for Luciad
> evidence; all record types are allowed. Do not search the installed SDK documentation or samples
> directly or browse online. Complete the coding task below and compile/test using the project's
> existing setup. Report elapsed time and verification performed.

## First pilot result — 2026-11-04

Two context-isolated subagents used the same inherited model/settings and SDK 2024.0.07.
They ran concurrently at the user's request. Neither could inspect the other run. The
task was to write a reusable factory for a selectable Lightspeed shape layer using an
existing model, blue 2-pixel polygon outlines and semi-transparent yellow fill, then compile
it against the installed SDK. Both were restricted to Javadoc evidence.

| Measure | Direct local files | MCP |
|---|---|---|
| Agent elapsed time | 100 seconds | 143 seconds |
| Luciad evidence retrieval calls | 4 shell calls | 35 MCP calls |
| Skill/reference reads | 2 shell calls | 2 shell calls |
| Compilation attempts | 1, passed | 1, passed |
| Source corrections | None | None |
| Parent compilation with identical flags | Passed | Passed |

Both produced the requested normal style. The local solution explicitly enabled selection
and applied the same styles to selected objects; the MCP solution used the retrieved
documented selection defaults. Rendering and interaction were not run, so compilation and
code inspection do not establish visual/runtime equivalence.

The MCP run used 1 status, 2 search, 26 resolve, 4 fetch and 2 symbol-check calls. It recovered
from a broad-query deadline, concurrency WORK_LIMIT responses, and an incomplete final pair
of symbol checks. All emitted Luciad symbols ultimately checked EXACT. A proposed member
name returned UNKNOWN_IN_SCOPE and was not emitted. The local run located pages and read
multiple signatures per file-reading call; retrieval call counts are therefore useful
workflow measurements, not equivalent units of work.

For this small task, local-file retrieval finished 43 seconds earlier with no observed
compilation-quality disadvantage. The MCP workflow was substantially more call-heavy.
This is one concurrent pilot, not a general performance ranking: model variability,
filesystem/server caches, skill differences and shared machine resources were not controlled.
Server startup/indexing was excluded; token usage was unavailable and was not estimated.

Detailed results and generated source remain under `app/build/comparison-2026-11-04/local/`
and `app/build/comparison-2026-11-04/mcp/` (build output, not committed). The served build was
`b-33844215c3cd503c1554b33c82c051d3e330b6d0f9ceaa451da3d7c23f15a1de`.

## Animated-style pilot — 2026-11-04

Two fresh, isolated subagents used the same inherited model/settings concurrently. The
task expanded the Lightspeed Animated style sample description into a runnable Swing map:
decode the supplied world-country shapefile, select a country, automatically animate its
fill/outline through an `ILcdAnimation`, emit style-change events from a custom styler,
and clean up the animation on shutdown. An eight-second smoke mode was requested to log
actual animation callbacks, events and changing values. Neither agent could read the
shipped sample implementation or the other agent's output.

Both used SDK 2024.0.07 and Javadoc-only evidence. The local baseline is our locally authored
skill following Luciad's documented file-based approach, not Luciad's official skill bundle.
The MCP used the same served build as the first pilot, with the request-reliability fixes
deployed; server startup and indexing were excluded.

| Measure | Direct local files | MCP |
|---|---|---|
| Total agent elapsed time | 240 seconds | 271 seconds |
| Evidence retrieval calls | 6 shell calls | 47 MCP calls |
| First compilation | Passed | Passed |
| Functional/API source corrections | 0 | 0 |
| Agent compilation attempts | 2, both passed | 1, passed |
| Parent compilation with identical flags | Passed | Passed |
| Runtime attempts | 1 | 1 |
| Runtime animation verification | Blocked by license | Blocked by license |

The local run read 30 Javadoc pages (26 unique) across one discovery and five reading
calls. Its second compilation followed a logging safeguard to suppress an SDK license
payload; that final revision was not rerun. The MCP made 1 status, 17 search, 18 resolve,
6 record-fetch and 5 symbol-check calls. It retained 71 API records and checked all 65
used Luciad symbols as EXACT, with no observed tool errors or retries. These call counts
measure different units of work. Total time includes reporting and log sanitization.

Both programs decoded the supplied country data, then failed while creating the view:
the bundled `licenses/development.jar` used for this test reported expiry on 2024-11-17.
Neither reached animation execution, so callback counts, style-change events, changing
style values and visible behavior remain unverified. This says nothing about any other
company license. Saved runtime logs were sanitized; no license bypass was attempted.

Local files finished 31 seconds earlier in this pilot. Both produced compiling code;
the fixed MCP avoided the request errors seen in the first pilot. Runtime correctness
cannot be compared until the programs run with a valid SDK license. One concurrent run
does not establish a general speed ranking: model variation, caches and shared resources
remain uncontrolled, and token usage was unavailable.

Generated sources, commands, evidence and results remain in
`app/build/comparison-animated-style-2026-11-04/local/` and
`app/build/comparison-animated-style-2026-11-04/mcp/` (uncommitted build output).

Basic code review found no clear defect in the core animation logic. Both use immutable
style snapshots published through a volatile field. The shared verification gap is that
smoke shutdown returns success without asserting callbacks, observed events or distinct
style values; strengthen that check before treating a future smoke exit as animation
verification. The local styler guards duplicate starts and starting after close. The MCP
demo fits directly to its chosen country, making the animation easier to see; the local
demo fits the whole world. Prefer the MCP demo's framing with the local lifecycle guards
if combining them later. No generated source was changed during review.

Handoff: request-reliability work is complete and deployed, with no index rebuild required.
Both comparison implementations and their evidence are retained in the build directories
above. Repeating their visual/runtime checks requires a valid SDK license; it is separate
from continuing repository development. No further implementation is pending for this
comparison.
