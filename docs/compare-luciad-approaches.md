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
