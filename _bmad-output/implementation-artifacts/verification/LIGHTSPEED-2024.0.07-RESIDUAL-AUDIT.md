# Lightspeed 2024.0.07 residual grouping audit — 2026-11-06

**Confirmed source directory:**
`D:/Luciad Training/1. Installation/LuciadLightspeed_2024.0.07/samples`.
The owner confirmed this directory in chat. Counts from the Fusion 2024.1.10
installation do not describe this corpus. The uncommitted wrong-directory audit
and its roadmap edit were removed before this audit was published.

## Correct baseline

A fresh `prepare-context` run using the existing CLI and
`luciad-import-reachability/2` produced context digest
`d0f32bb4b80c916ce3548b489e925a22c3a8d1667c3bc37c1363f98588e26f33`.

| Existing production classification | Java files |
|---|---:|
| Application member | 911 |
| Shared | 831 |
| Unassigned | 296 |
| **Total** | **2,038** |

All live Java files were checked byte-for-byte against their retained bundle
blobs, and their SHA-256 hashes were verified. This run reports no missing indexed
main sources. Two non-literal reflective names remain explicit issues, at
`samples/src/samples/earth/preprocessor/AssetFactory.java:106` and
`samples/src/samples/network/numeric/BoundaryUtil.java:61`.

## Per-file audit

The [296-row inventory](LIGHTSPEED-2024.0.07-RESIDUAL-AUDIT.csv) records every
residual source, hash, declared namespace, exact sample-module class entry,
classification, declaration locators, configuration mentions, source-reference
candidates and service registration entries. The
[measurement record](LIGHTSPEED-2024.0.07-RESIDUAL-AUDIT.json) fixes the source root,
input digest, counts, module hashes and inventory hash.

| Audit classification | Files | What is established |
|---|---:|---|
| Lucy framework components | 200 | Declared Lucy sample namespaces and corresponding class entries in six Lucy sample modules. Source and configuration evidence identifies addon-driven contexts beyond direct imports. Nine are package-documentation units. |
| Registered service providers | 40 | Each source has an exact provider registration in a sample JAR's `META-INF/services`. This establishes registration, not selection by any particular application. |
| Servlet roots | 4 | CSW, WCS, WFS and WMS sources declare `@WebServlet`. These are deployment roots, not necessarily sample-index launchers. |
| Server collaborators | 18 | Source/deployment component context for the server families, with namespace/module and reference locators retained. |
| XML example components | 16 | Two related XML example families; their `Main` classes expose `run` methods rather than conventional `main` entry points. |
| Library or optional components | 18 | Utilities, provider helpers, format filters, JDBC examples and WMTS helpers. Their component/module contexts are established; an owning launched application is not established for this entire category. |
| **Total** | **296** | All residuals occur exactly once. These audit labels are not production enum values. |

All 296 sources have a matching class entry in exactly one of the 65 inspected
sample JARs, spanning 35 modules. Archive containment is distribution evidence. It
does not prove that all classes in a module belong to one application, that a
particular launcher uses them, or that the compiled bytes match current source.
For `package-info.java`, the corresponding entry describes package metadata; it
is not evidence of a runnable class.

The 200 Lucy residuals are distributed as follows:

| Sample module | Residual files |
|---|---:|
| `lcd_lucy_samples.jar` | 99 |
| `lcd_lucy_cop_samples.jar` | 46 |
| `lcd_lucy_symbology_samples.jar` | 29 |
| `lcd_lucy_graph_samples.jar` | 23 |
| `lcd_lucy_tea_samples.jar` | 2 |
| `lcd_lucy_realtime_samples.jar` | 1 |

## A concrete missing connection: Lucy configuration

The COP launcher at `samples/src/samples/lucy/cop/Main.java:33` names
`samples/cop/addons_cop_sample.xml`. The next line invokes the map-centric
launcher by its fully qualified source name. The referenced resource is retained
on disk at `samples/resources/samples/cop/addons_cop_sample.xml`.

That XML explicitly names the following sample addons:

- Line 63: `samples.lucy.cop.addons.cop.CopAddOn`.
- Line 68: `samples.lucy.cop.addons.defaulttheme.DefaultThemeAddOn`.
- Line 73: `samples.lucy.cop.addons.airpicturetheme.AirPictureThemeAddOn`.
- Line 78: `samples.lucy.cop.addons.missioncontroltheme.MissionControlThemeAddOn`.

The source at `samples/src/samples/lucy/cop/addons/cop/CopAddOn.java:67` declares
its addon base class. This is a source/configuration connection that import-only
traversal from the launcher misses.

Similarly, `samples/src/samples/lucy/showcase/Main.java:32` names
`samples/showcase/showcase_addons.xml`, and line 33 names its `.cfg` file. The
addon XML names `samples.lucy.showcase.graph.GraphAddOn` at line 55 and gives its
configuration resource at line 56. The source at
`samples/src/samples/lucy/showcase/graph/GraphAddOn.java:51` declares its addon
base class. Other explicit configuration references cover clustering, printing,
editable tables, map-centric UI and showcase extensions.

The current frozen bundle contains all 2,038 Java sources and 26 metadata files.
Its only XML file is `index.xml`; it contains no `.cfg` files. The addon XML/CFG
resources therefore cannot participate in analysis of the current frozen bundle.
Collecting these bounded resources and recording their typed relationships is a
necessary part of completing application context.

The CSV contains configuration class mentions for 24 residual sources. These are
**mentions**, not 24 automatically enabled classes: XML include order, overrides
and `<exclude/>` must be interpreted. For example,
`samples/resources/samples/showcase/showcase_addons.xml:9` names an addon that is
explicitly excluded at line 10. Comments were masked during collection, but
configuration activation/override semantics were not implemented by this audit.

## What the implementation needs next

1. Admit and freeze the relevant addon XML/CFG resources with hashes and locators.
   Follow evidenced launcher/resource references and bounded configuration
   includes; retain exclusions and override order. Do not enable every class
   merely because it appears somewhere in configuration.
2. Follow declared addon/factory classes into their retained sources and dependency
   evidence. Account for fully qualified Java references as well as imports.
3. Represent registered providers, servlet roots, non-launcher examples and shared
   library components as valid contexts. Preserve the distinction between a
   component being available and a specific application using it.
4. Keep module associations separately, with their archive/metadata provenance;
   source-only installations must not require sample JARs to function.

This is a more specific next step than installing another code graph product.
The configuration resources expose connections already present in the correct
installation. A graph index could help query them after those relationship types
are extracted; it does not remove the need to model them.

## Verification and limits

- All 296 residual paths equal the fresh manifest's unassigned-Java set, with no
  omissions or duplicates. Classification counts sum to 296.
- All 2,038 source bytes/hashes match the live installation and retained bundle.
- All 296 exact archive-entry mappings were checked across all 65 sample JARs;
  all 40 provider registrations were checked against exact class names.
- Configuration/declaration/descriptor locators were checked locally. Source
  reference candidates come from explicit imports or same-package identifiers;
  they are not a Java symbol-resolution or runtime call graph.
- Neither source snippets nor bytecode are copied into these artifacts. No SDK
  classes were loaded, decompiled, compiled or executed. Preparation only read
  the confirmed sample tree and wrote a separate ignored output directory.
- Module/context classification is recorded for all residuals. Actual application
  reachability is still incomplete. No production grouper, live index, ratified
  format, recipe identity or story status was changed; production still reports
  296 unassigned Java sources on this installation.

Baseline reproduction, from the repository root in PowerShell:

```powershell
java -Xmx1g -cp 'D:/workspace/luciad-mcp/app/cli/build/install/cli/lib/*' `
  com.luciadmcp.knowledge.cli.CliMain prepare-context `
  --samples 'D:/Luciad Training/1. Installation/LuciadLightspeed_2024.0.07/samples' `
  --out 'D:/workspace/luciad-mcp/app/build/lightspeed-2024.0.07-grouping-audit/contexts' `
  --sdk-version 2024.0.07
```
