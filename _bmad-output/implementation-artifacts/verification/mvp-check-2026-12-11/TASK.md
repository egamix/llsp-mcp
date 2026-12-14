# MVP check task

Frozen 2026-12-14: re-runs use this text unchanged, so results stay comparable.

Starting point: the workspace `D:/tmp/mvp-check/workspace` (each run gets its own copy) holds Luciad's Lucy
sample application base, copied unchanged from LuciadLightspeed 2024.0.07: `samples.lucy.frontend.mapcentric.Main`
(the map-centric Lucy that `LucyMapCentric.bat` starts), its sample add-ons, the 65 sample sources they need, and
its add-ons file and configs under `resources/samples/frontend/mapcentric/`. See its README. It compiles as is.

Add a custom Lucy add-on, **Observer sites**, and register it in `map_centric_addons.xml`:

1. **Action bar.** Add an "Observer sites" entry to the map's action bar (menu and toolbar). Clicking it lets the
   user click a point on the map; that creates an observer site there.
2. **Data.** Observer sites are points in their own layer (one model, created on first use), each with a name
   (`Site 1`, `Site 2`, ...) and an observer height in metres (default 30).
3. **Line of sight.** For the selected site, show line-of-sight coverage on the terrain with Lucy's own terrain
   analysis support (do not write the visibility computation yourself), radius 10 km, at the site's height.
4. **Panel.** A dockable panel lists the sites; selecting a site in the list selects it on the map and the
   other way round. The panel can change the selected site's height; the coverage updates.
5. **Workspace.** Sites and their heights are saved in and restored from a Lucy workspace.

Compile everything in the workspace against the installed SDK:
`javac -proc:none -cp "D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07/lib/*" -d classes @sources.txt`
(`sources.txt` lists all `.java` files under `src`, see the README). Runtime cannot be tested: the bundled development license expired on
2024-11-17. Do not try to run it or bypass the license.

## Rules

- Follow the `luciad-sdk` skill as a developer would. Luciad evidence comes only from the live MCP server
  (127.0.0.1:8766). Do not read the installed SDK docs, samples or config directly, and do not browse online.
- The files already in the workspace may be read and changed.
- One run on Sonnet 5.5 per server version; the session transcript is kept.

## Report (write `result.md` in the workspace)

- Wall-clock start, end and elapsed seconds.
- MCP calls by tool.
- Compile attempts, every compile error and its fix.
- Every Luciad class/member used, and the record where it was verified.
- Which approved explanations (ideas) it found and used, if any.
- Anything it could not verify.

## How it is judged (by the owner, after the run)

- Compiles with the command above.
- Each of the 5 points done with the Lucy mechanism meant for it (add-on + config, action bar, model and layer
  through Lucy, the terrain analysis add-on's API for coverage, dockable panel through the application pane,
  workspace codec), checked against the shipped Lucy samples and Javadoc.
- Time, calls and compile attempts recorded.
- Unchecked names, guessed names and rule violations, counted as in
  [the fixes plan](../../../planning-artifacts/mvp-check-2026-12-11-fixes.md#re-run-how-to-tell-the-fixes-work).
