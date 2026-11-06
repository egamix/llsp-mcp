# Lucy configuration grouping verification — 2026-11-06

The accepted input is **D:/Luciad Training/1. Installation/LuciadLightspeed_2024.0.07/samples**,
using the existing prepare-context CLI. Fusion is not used. This completes the existing
sample-grouping bug fix; semantic analysis, publication, provider/servlet/example context
models and Story 3.9 remain separate.

## Measured outcome

| Java membership | Correct baseline | Configuration-aware |
|---|---:|---:|
| Application | 911 | 992 |
| Shared | 831 | 871 |
| Unassigned | 296 | 175 |
| **Total** | **2,038** | **2,038** |

All 2,038 Java paths, bytes/SHA-256, source IDs, example record IDs and entry hints match
the fixed baseline bundle. All retained bytes also match the confirmed live installation.
The baseline digest is d0f32bb4b80c916ce3548b489e925a22c3a8d1667c3bc37c1363f98588e26f33.
The new profile is luciad-configuration-reachability/3; context digest:
87d9ad1dd23ec4cce473233998c312275b2463b8b4156da4a08d8c71b625a6e5.

The change recovers 121 formerly unassigned Lucy sources: 106 become application members,
and 15 become shared. Another 25 former application members become shared, so **146 Java
memberships change**. The remaining 175 consist of 79 Lucy sources and the unchanged 96
other residuals. These counts do not force package metadata or unrelated components into
applications.

Metadata grows from 26 to 221 units by freezing **195** resources already under the admitted
samples/resources/samples tree: 34 XML, 156 CFG and 5 properties files. No additional root
or implicit sibling reads are introduced. Each metadata unit has its own stable source ID,
SHA-256 and line locator and remains reopenable from retained blobs.

The [complete membership inventory](PRE-3-9-LUCY-CONFIGURATION-MEMBERSHIP.csv) records all
146 changed Java units and all 195 added metadata units, including before/after application
IDs and direct configuration evidence where present. Empty direct-evidence cells mean the
unit is reached through retained Java references/imports/same-package traversal, or is an
admitted resource; they are not assertions of direct configuration activation. The
[machine-readable measurement](PRE-3-9-LUCY-CONFIGURATION.json) pins counts, digests and the
inventory SHA-256. No SDK source snippets or bytecode are copied into these artifacts.

## Association and exclusion checks

- COP's retained src/samples/lucy/cop/Main.java:33 names samples/cop/addons_cop_sample.xml.
  Its application keeps its identity and acquires CopAddOn, DefaultThemeAddOn,
  AirPictureThemeAddOn and MissionControlThemeAddOn through XML class entries at
  lines 63, 68, 73 and 78 respectively.
- COP's resources/samples/cop/cop_map_addon.cfg:8 resolves the exact retained
  ClassificationMapComponentFactory source. CFG inclusion does not substitute an
  including file's parent for the classpath resource root.
- Showcase defaults at src/samples/lucy/showcase/Main.java:32–33 retain the addon XML and CFG.
  resources/samples/showcase/showcase_addons.xml:55 reaches GraphAddOn and its supported
  Java dependencies; the XML's configuration resource is retained.
- Showcase's OnBoardingHelpAddOn exclusion produces **no showcase configuration-source
  edge**. Other applications may retain that source independently. The frontend's default
  XML is not separately re-applied to undo the showcase override/exclusion.
- Synthetic fixtures verify local-over-included XML entries, exclusions, CFG local values,
  source-proven subclass replacement, conflicting replacement siblings of a configured base,
  duplicate/include conflicts and two applications sharing components/resources. Addons may
  independently share an unconfigured abstract superclass.
- Comments, Exception constructor message strings, unrelated calls, shadowed launcher/name
  receivers and unrelated default fields add no configuration edge. Exact non-file-stem
  declarations are resolved from retained Java AST declarations.

CONFIGURATION_DEFAULT and CONFIGURATION_SOURCE diagnostics carry application IDs and
source/resource line evidence. The unchanged context/1 format stores hashes, metadata
membership and shared membership without a new public relationship schema. These are
structural default associations, never runtime-activation or exact SDK API claims.

## Supported interpretation and remaining limits

Literal TLcyMain.main options and the inspected COP array-option shape are recognized only
with supported Lucy launcher receivers. Frontend constructor/default fields are recognized
for the inspected Lucy frontend types and source-proven descendants. Computed supported
defaults stay explicit partial references; arbitrary expressions are not evaluated.

Addon XML uses secure namespace-aware SAX parsing, without schema/entity/network resolution.
Local entries override included same-class entries regardless of include position; exclusions
remove the entire configuration edge and its config file. CFG includeConfig uses classpath
names, supports Java-properties continuations/escapes, and applies local-over-included values.
Exact retained sample types in class/factory property keys provide source evidence; unrelated
string values do not. Inheritance is resolved only from admitted source, without loading,
compiling or executing SDK classes or reading JARs.

The final context explicitly reports:

| Diagnostic | Distinct entries |
|---|---:|
| Configuration defaults with line evidence | 40 |
| Configuration/source associations with line evidence | 105 |
| Missing configuration | 75 |
| Unknown configuration inheritance | 79 |
| Ambiguous frontend defaults | 7 |
| Unsupported XML branches | 6 |
| Existing unresolved reflection | 2 |
| Unassigned Java sources | 175 |

Missing lucy/... includes belong to the unadmitted SDK resource tree and remain partial.
The seven ambiguous-default diagnostics describe unsupported multi-CFG frontend constructor
shapes; the six unsupported COP XML branches contain runtime map-option conditions. Those
branches are withheld instead of guessing runtime selection. Unknown SDK inheritance cannot
establish replacement behavior. Providers, servlet roots, non-launcher examples, package
metadata and other optional/library components are not globally assigned by distribution or
name alone. Java dependencies can independently retain an XML-excluded source.

Each resolver is limited to 100,000 work steps; configuration and inheritance traversal
reject at depth 64, and parser work contributes to the existing 1,000,000-step grouping
budget. XML declarations with DTD/entities, namespace collisions, root escapes and exhausted
bounds reject before writing a successful bundle. Malformed/unsupported branches, cycles,
duplicate entries and ambiguous references yield bounded partial issues with uncertain edges
withheld. Existing 8 MiB/file, 256 MiB admitted-source and context/unit bounds remain in force.

## Reproduction and checks

From app/, the established Windows offline environment:

    $env:GRADLE_USER_HOME='C:/Users/UserAdmin/.gradle'
    $env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk'
    ./gradlew.bat --offline :ingest-examples:test :cli:test checkDependencyDirection :cli:installDist --console=plain

The final distribution passed 51 ingest-example tests and 151 CLI tests, with zero
failures/errors and one pre-existing CLI skip. Synthetic checks cover overrides/exclusions,
source references and shadowing, missing/cyclic/malformed input, encoded DTDs (including
UTF-16LE without BOM), namespace collisions, root escape and finite resource/inheritance
bounds; the CLI/service fixture proves equivalence, changed-config digest invalidation,
output containment and reopen after original-source relocation. Existing import/reflection,
manual-layout and unknown-layout regressions pass.

From the repository root, run this unchanged CLI command on one line:

    java -Xmx1g -cp 'D:/workspace/luciad-mcp/app/cli/build/install/cli/lib/*' com.luciadmcp.knowledge.cli.CliMain prepare-context --samples 'D:/Luciad Training/1. Installation/LuciadLightspeed_2024.0.07/samples' --out 'D:/workspace/luciad-mcp/app/build/lucy-configuration/verified-contexts' --sdk-version 2024.0.07

A second unchanged-CLI run into the same output produced the identical manifest/context
digest. A relocated input reconstructed solely from retained bundle blobs is prepared through
the same CLI and checked for identical logical identity; the bundle is reopened separately
and all metadata/Java line evidence read. The local install itself is never modified.

The affected Python contract/audit suite passes 23 tests with one existing skip. The
verify_contracts.py screen passes 136 synthetic schema/example/adverse checks. The existing
schema/contract files, CLI/service signatures, application/source/example identities and
explicit layout overrides are unchanged. No model, network fetch, SDK execution, publication
or unrelated story/status advancement occurs.

## Independent review disposition

The focused independent review found three concrete association defects: argument-constant
shadowing, array binding/index recognition, and indirect replacement conflicts. All were
corrected with negative and positive regressions. Follow-up probes also closed cross-type,
initializer and anonymous-owner constant boundaries. The reviewer compiled current sources
and confirmed all reported cases resolved; no finding was deferred.

After the final implementation commit `42507f28e9075de9f8fc98ffb090ec6d02889b69`, the parent
reran the full required Gradle command successfully: 51 ingest-example tests, 151 CLI tests,
zero failures/errors and one existing CLI skip. The rebuilt unchanged CLI was rerun on the
confirmed Lightspeed directory and reproduced the same context digest and 992/871/175 Java
membership counts. The parent independently checked every inventory row and all Java
identities against the saved manifests and live source hashes. Existing unsupported/missing
configuration remains explicit partial scope; no public CLI or contract was added.
