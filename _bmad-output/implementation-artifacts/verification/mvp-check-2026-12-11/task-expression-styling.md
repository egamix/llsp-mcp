# Coding task 2 (identical for both runs)

Build a runnable Swing + LuciadLightspeed (2024.0.07) map program with two layers.

1. Countries from
   `D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07/samples/resources/Data/Shp/NaturalEarth/50m_cultural/ne_50m_admin_0_countries_lakes.shp`.
   Fill each country with a color chosen from its estimated population (attribute `POP_EST`),
   using six color bands with breaks at 0, 10M, 20M, 30M, 40M and 50M. Draw a thin outline.
2. Cities from
   `D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07/samples/resources/Data/Shp/World/cities.shp`
   (attribute `Population`). Draw each city as a circle icon whose size grows with population.
   Cities within 100 pixels of the mouse cursor must be drawn larger, the closer the larger.

Constraint: the styling must be data-driven and evaluated by Lightspeed per object. Moving the
mouse must NOT re-run a styler, rebuild styles, or invalidate/repaint-request the layer from
your own code; only update a value that the styling reads.

Compile it against the installed SDK:
`javac -proc:none -cp "D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07/lib/*" -d classes *.java`
(run from your output folder). Runtime cannot be tested: the bundled development license
expired on 2024-11-17. Do not try to run it or bypass the license.

## Report (write `result.md` in your output folder)

- Wall-clock start and end time (`date` at start and end) and elapsed seconds.
- Number of Luciad evidence retrieval calls (shell reads/searches of SDK docs, or MCP calls), by kind.
- Number of compile attempts and every compile error you hit and how you fixed it.
- Every Luciad class/member you used, and where you verified it.
- Anything you could not verify.
