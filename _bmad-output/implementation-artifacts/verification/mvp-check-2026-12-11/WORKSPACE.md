# Rebuilding the MVP check workspace

The workspace is Luciad's map-centric Lucy sample base, copied unchanged from LuciadLightspeed 2024.0.07
(the SDK is not in this repo). `<SDK>` below is the installed `LuciadLightspeed_2024.0.07` folder (path in
`TASK.md`). To rebuild it:

1. Compile `samples/lucy/frontend/mapcentric/**/*.java` from the SDK with
   `javac -proc:none -verbose -implicit:class -sourcepath <SDK>/samples/src -cp "<SDK>/lib/*"` and collect
   every file in the `parsing started` lines: 65 sample sources.
2. Copy them under `src/` keeping their package folders, and copy
   `<SDK>/samples/resources/samples/frontend/mapcentric/` to `resources/samples/frontend/mapcentric/`.
3. Add the README (compile command, main class `samples.lucy.frontend.mapcentric.Main`), `git init` and commit
   the untouched base, so a run's `git diff` shows only what the agent changed.
4. Each run gets its own `git clone` of the base.

The 2026-12-11 copy is at `D:/tmp/mvp-check/workspace` (base) and `D:/tmp/mvp-check/run-mcp` (MCP run,
commit 553d8c6), outside the repo. `TASK.md` here is the task text; `result-mcp.md` is the MCP run's report and `run-mcp.diff` its diff
(`git diff 2bbd520 553d8c6`). `task-clustering.md` and `task-expression-styling.md` are the two other re-run
tasks, copied from `D:/tmp/clustering-compare/`.
