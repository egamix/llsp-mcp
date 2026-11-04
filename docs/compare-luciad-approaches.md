# Compare Luciad retrieval approaches

The installed `luciad-local` skill is a locally authored direct-file baseline based on
Luciad's published documentation-navigation approach. It is not the official 2026 skill.
It reads the installed 2024.0.07 release; the existing `luciad` skill uses the MCP.

Use two fresh chats in the same target Java project, with the same model, reasoning setting,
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

This Javadoc-only baseline avoids a current corpus difference: the served MCP build
contains Javadoc and converted decks but no Java samples or written guide articles. Inspect
the returned recordType in MCP searches; an API-style query can still return deck hits.
For a retrieval-only comparison, add samples, written guides or decks only after both
approaches have the same inputs. A separate practical-workflow trial can allow each approach
all its available sources, but record the corpus difference instead of attributing every
difference to retrieval. Record the served build ID for reproducibility.

Compare time to a working solution, compile/test results, corrections needed, and tool calls
or token usage if the client exposes them. Separate server startup/index preparation from
ordinary requests against an already running MCP. Do not claim timing that was not measured.

To check the local-file skill itself, use it on a known API lookup and confirm that it
searches local files and cites the selected release. No SDK reingestion or server restart
is needed to select either skill.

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
