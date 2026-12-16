# Small task: Observer sites, points 1-2 (Haiku check, 2026-12-14)

Starting point: this workspace holds Luciad's Lucy sample application base, copied unchanged from
LuciadLightspeed 2024.0.07: `samples.lucy.frontend.mapcentric.Main` (the map-centric Lucy), its sample add-ons,
the 65 sample sources they need, and its add-ons file and configs under `resources/samples/frontend/mapcentric/`.
See its README. It compiles as is.

Add a custom Lucy add-on, **Observer sites**, with its own config file, and register it in `map_centric_addons.xml`:

1. **Action bar.** Add an "Observer sites" entry to the map's action bar (menu and toolbar). Clicking it lets the
   user click a point on the map; that creates an observer site there.
2. **Data.** Observer sites are points in their own layer (one model, created on first use), each with a name
   (`Site 1`, `Site 2`, ...) and an observer height in metres (default 30).

When the add-on is removed from Lucy, it removes everything it added.

Compile everything in the workspace against the installed SDK:
`javac -proc:none -cp "D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07/lib/*" -d classes @sources.txt`
(`sources.txt` lists all `.java` files under `src`, see the README). Runtime cannot be tested: the bundled
development license expired on 2024-11-17. Do not try to run it or bypass the license.

## Rules

- Follow the `luciad-sdk` skill as a developer would. Luciad evidence comes only from the live MCP server
  (127.0.0.1:8766). Do not read the installed SDK docs, samples or config directly, and do not browse online.
- The files already in the workspace may be read and changed.
- Do not commit.

## Report (write `result.md` in the workspace)

- Wall-clock start, end and elapsed seconds.
- MCP calls by tool.
- Compile attempts, every compile error and its fix.
- Every Luciad class/member used, and the record ID and source path where it was verified.
- Anything it could not verify.
