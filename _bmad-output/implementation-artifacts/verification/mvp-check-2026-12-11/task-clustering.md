# Coding task (identical for both runs)

Build a runnable Swing + LuciadLightspeed (2024.0.07) map program.

- Show the African humanitarian events shapefile
  `D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07/samples/resources/Data/Shp/accled/AfricaEvents.shp`
  on top of a countries layer from
  `D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07/samples/resources/Data/Shp/NaturalEarth/50m_cultural/ne_50m_admin_0_countries_lakes.shp`.
- Cluster the events.
  - Zoomed in: never put events from different countries in the same cluster.
  - Zoomed out beyond 1:25,000,000: cluster across countries.
- Draw each cluster as an icon that shows how many events it contains.
- Clusters must not be editable; individual (unclustered) events must stay editable.
- Do not paint event labels for events that are inside a cluster.
- Compile it against the installed SDK:
  `javac -proc:none -cp "D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07/lib/*" -d classes *.java`
  (run from your output folder). Runtime cannot be tested: the bundled development license
  expired on 2024-11-17. Do not try to run it or bypass the license.

## Report (write `result.md` in your output folder)

- Wall-clock start and end time (`date` at start and end) and elapsed seconds.
- Number of Luciad evidence retrieval calls (shell reads/searches of SDK docs, or MCP calls), by kind.
- Number of compile attempts and every compile error you hit and how you fixed it.
- Every Luciad class/member you used, and where you verified it.
- Anything you could not verify.
