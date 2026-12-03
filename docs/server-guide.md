# Run the luciad server

See the [roadmap](roadmap.md) for supported inputs, corpus coverage and open work.

For offline sample-context preparation, run
`cli prepare-context --samples <install>/samples --out <preparation-dir> --sdk-version <version>`
after building the CLI. Add `--layout layout.json` for explicit application/shared roots.
The output is a digest-named, self-contained manifest/source bundle; it does not activate a
runtime build. The launch-index profile uses the enclosing `samples` directory so it can inspect
`index.xml`; normal example ingest below still uses `samples/src`. See
[contextual preparation](contracts/contextual-preparation.md) for bounds, reopening, partial
grouping and the owner-ratified preparation formats. Story 3.8 supplies an offline current-agent
handoff: write a draft with [these agent instructions](agent-analysis-instructions.md), then run
`cli accept-analysis --context <bundle> --draft draft.json --sources selection.json --provider <name-or-unknown> --model <name-or-unknown> --recipe recipe.txt --out <candidates>`.
The command validates selected frozen evidence and saves a candidate offline. See the contract
guide for an executable synthetic example.

Story 3.9 adds guides and grading. `--guides <dir>` (allowlisted `.md` decks and `.html` articles)
adds guide units to the same bundle, with or without `--samples`. After acceptance,
`cli check-analysis --context <bundle> --analysis <candidates>/<digest>.json --catalog <index-root>`
grades each claim offline against the bundle and a published catalog build and writes
`<digest>.grounding.json` beside the package: claims are `GROUNDED`, `WITHHELD` or `INCOMPLETE`,
API mentions `EXACT`, `AMBIGUOUS`, `UNRESOLVED`, `INCOMPLETE` or `UNSUPPORTED`. Opening a full build
takes a few minutes. `cli analysis-status --context <bundle> --candidates <candidates> --recipe recipe.txt --provider <name> --model <name> [--format json]`
lists each application and guide section as `COVERED`, `STALE` or `MISSING` so only changed or
missing units are reanalyzed. An application counts as covered through a grounded `application:`
claim citing all its member files, or all its usable indexed launch files when the application has
only shared sources. Editing a member, a reachable shared source or a cited guide makes it stale.
See [the agent instructions](agent-analysis-instructions.md).

Automatic sample preparation uses `luciad-configuration-reachability/4`. It freezes XML,
CFG and properties below `samples/resources/samples` as hashed `METADATA`, alongside Java and
existing launch metadata. Classpath resource names resolve from the admitted `resources`
directory. It never searches the SDK sibling resource tree, JARs, schemas or external entities.
Missing SDK-level includes remain explicit partial issues. Reprepare older indexed bundles to
include shared configuration dependencies in `analysis-status`.

The grouper follows literal Lucy launcher options, supported frontend constructor/default
fields, exact retained Java type references, addon XML includes, and CFG `includeConfig`.
XML local entries replace included entries for the same class; `<exclude/>` removes their
configuration edges. CFG local keys replace included values. Exact class values in class/factory
properties and source-proven addon inheritance contribute structural evidence. Entry defaults
stay scoped to each application; reused components and resources can become shared. Java
references can independently retain an excluded source. `CONFIGURATION_DEFAULT` and
`CONFIGURATION_SOURCE` diagnostics cite application IDs and retained file/line evidence;
these describe defaults and never claim runtime activation or verified API use.

Duplicate entries, conflicting includes/replacements, unknown inheritance, computed references,
cycles and unsupported branches remain partial. DTDs/entities, XML namespace collisions,
resource escapes and exhausted work/depth bounds reject before saving. Configuration recursion
and source-inheritance traversal are bounded to 64 levels, with 100,000 resolver work steps and
the existing aggregate grouping/admission limits. Explicit `--layout` assignment behavior is
preserved. See the [Lightspeed 2024.0.07 verification](../_bmad-output/implementation-artifacts/verification/PRE-3-9-LUCY-CONFIGURATION.md)
for exact counts, every changed membership and remaining limits.

The luciad server loads your Luciad SDK's Javadoc and sample code and serves them to coding agents
over MCP (Streamable HTTP, optionally stdio) at `http://127.0.0.1:8766/mcp`. Agents connect to it
through the luciad plugin; see [Get started](../README.md#-get-started) for installing that.

Serving needs no embedding model and no access to the original documentation folders: everything
is read from the published index.

## 1. Build

Requires Java 21 or newer. From the repository root:

```powershell
./app/gradlew.bat -p app :cli:installDist     # Linux/macOS: ./app/gradlew -p app :cli:installDist
```

The command is then `app/cli/build/install/cli/bin/cli.bat` (Linux/macOS: `.../bin/cli`). The
examples below call it `cli`.

## 2. Configure

Copy `application.example.yaml` to `application.yaml` and edit it:

```yaml
indexRoot: ./luciad-index        # where published builds are kept; relative to this file
sourceDefault: "2024.0"          # label of the SDK source this server serves
port: 8766                       # HTTP port; agents connect to http://127.0.0.1:<port>/mcp
stdio: false                     # also serve MCP on stdin/stdout
```

Quote values that look like numbers (`"2024.0"`): unquoted, YAML reads them as numbers and the file
is rejected. Unknown keys, duplicate keys and malformed values are rejected too. Every command below
reads `application.yaml` from the working directory, or the file given with `--config <file>`
directly after the command name.

## 3. Ingest

```powershell
cli ingest --javadoc "<install>/docs/reference/LuciadLightspeed" --samples "<install>/samples/src" --guides <guides-dir> --out <staging-dir> --sdk-version 2024.0
```

- `--javadoc`: the SDK's Javadoc root (the folder with `index.html` and `com/`).
- `--samples`: the SDK's sample sources. Every `.java` file becomes searchable example records,
  one per class and one per method or constructor of three or more lines, linked to the SDK
  symbols they use. Point it at an empty folder to skip samples.
- `--guides`: a folder of guide articles (`.html`) and converted decks (`.md`). Only files matching a
  glob in `guides-allowlist.txt` at its root are read, one pattern per line, paths relative to the
  folder (for example `articles/tutorial/**/*.html`). Each article section or deck `## ` section
  becomes a searchable guide record citing its path, heading anchor and section; Javadoc links and
  Luciad names in it that resolve to one catalog record become `SEE_ALSO` links. Without the
  allowlist file no guide is read; the report says so. Pass an empty folder to skip guides.
  To include the official sample descriptions, copy the SDK's `docs/samples.html` to the same
  relative path under this folder and allowlist `docs/samples.html`. Each sample card becomes a
  searchable guide with its original file and line range.
- `--out`: a staging folder outside every input folder.
- `--sdk-version`: the version label stored with every record; agents see it in citations.

### Include an approved explanation batch

Review the proposed claims and their cited lines before publication. Record the authorized
owner's decision in an [analysis approval](contracts/analysis-approval.schema.json) with version
`analysis-approval/1` and the exact `owner`, `outputDigest`, `contextDigest` and `evidenceDigest`.
Supply the frozen context directory, package and approval together.

```powershell
cli ingest --javadoc "<install>/docs/reference/LuciadLightspeed" --samples "<install>/samples/src" --guides <guides-dir> --out <staging-dir> --sdk-version 2024.0.07 --analysis-context <frozen-context-dir> --analysis-package <package.json> --analysis-approval <approval.json>
```

Stage the SDK's HTML articles and converted Markdown decks under that one guide root, and
allowlist both sets. Preserve the decks' paths relative to the frozen guide root. The Java
citations use paths relative to `samples/src`. The compiler checks every cited range against
the frozen bytes and the staged documentation. It uses the staged Javadoc catalog for exact
API links. Ambiguous and unresolved mentions remain available as cited notes in `get_record`.
An invalid or ungrounded batch aborts staging before publication.

A full LuciadLightspeed SDK (about 17,600 pages and 2,000 sample files) takes 20–30 minutes.
Problems in individual pages or samples, such as members without a description or a sample that
doesn't parse, are recorded in the report and the run continues; add
`--failure-policy fail-fast` to stop at the first one instead. If a run is interrupted, run the
same command again: completed stages are skipped.

Progress goes to stderr. The build ID is the `b-...` folder created under `--out`;
`<out>/<buildId>/ingestion-report.json` lists what was stored, what was skipped and why.

## 4. Publish, activate and serve

```powershell
cli publish-staged <staging-dir> 2024.0 <buildId>
cli activate 2024.0 <buildId>
cli serve
```

- `publish-staged` checks the build and copies it into `indexRoot` as an immutable bundle. Run
  `cli validate 2024.0 <buildId>` to re-check a published bundle at any time.
- `activate` points the server at that bundle.
- Explanation builds use storage schema 5. Use the matching runtime for publishing, activation
  and serving. The active pointer changes only after bundle admission succeeds.
- `serve` prints `Luciad MCP listening at http://127.0.0.1:8766/mcp` when ready. On a full SDK,
  startup takes about a minute while it validates the bundle. Logs go to stderr.

To update, ingest and publish a new build, then `activate` it while the server runs. The server
notices within two seconds, validates the new build (about a minute for a full SDK) and then
switches to it. Requests already running finish on the old build, and a build that fails
validation is not switched to. Old bundles stay on disk until you delete them.

The server accepts connections from the same machine only (it binds to `127.0.0.1` and rejects
other `Host`/`Origin` headers). Run one server per port.

## Check it from the command line

`cli query <tool> '<json>'` runs one tool call against the active build, the same as an agent would:

```powershell
cli query index_status '{"contractVersion":"read-tools/3"}'
cli query search_knowledge '{"contractVersion":"read-tools/3","query":"custom styler","kinds":["DERIVED_EXPLANATION"]}'
cli query resolve_symbol '{"contractVersion":"read-tools/3","symbol":"TLspShapeLayerBuilder"}'
cli query get_relationships '{"contractVersion":"read-tools/3","seed":"TLspShapeLayerBuilder","family":"CONTEXTUAL","direction":"IN","types":["EXPLAINS_API"]}'
```

Fetch an explanation ID with `get_record` and `includeContent: true` to read the explanation,
the retained source excerpts and their citations. Follow section links for individual claim
and API-mention evidence. Converted deck citations include the original slide range and
whether the cited lines contain speaker notes. Use the explanation's ID with `direction: "OUT"`
and `family: "CONTEXTUAL"` to find exact API links and cited sample records.

From an official sample description, use `family: "CONTEXTUAL"` with `direction: "OUT"` to
follow `DESCRIBES_SAMPLE` to its Java entry point or `RELATED_EXPLANATION` to an approved AI
explanation that cites the sample. Use `direction: "IN"` from either target to find the
official description. Fetch the Java record to read its authored Javadoc and source.

Each `query` validates the bundle first, so on a full SDK it takes about a minute; use a connected
agent for interactive testing. In Windows PowerShell 5.1, passing JSON with double quotes to a
`.bat` file can lose the quotes; use PowerShell 7 or a `cmd` prompt if the request is rejected.

## What agents get

Six read-only tools: `search_knowledge`, `resolve_symbol`, `get_record`, `get_relationships`,
`check_symbols` and `index_status`. Every request field, response shape and limit is listed in the
skill's [tool reference](../plugins/luciad/skills/luciad-sdk/references/tools.md). The server also
sends agents usage instructions when they connect, so a client without the plugin's skill still gets
basic guidance.

HTTP and stdio share at most 4 executing tool calls and 2 FIFO waiters. Waiting is bounded to
2 seconds and precedes execution timing. A full or expired queue returns `WORK_LIMIT`;
interruption or shutdown returns `CANCELLED` without dispatch. Omitted `executionMillis` defaults
to 5000 ms for `search_knowledge`/`check_symbols`, and 1000 ms for other tools. Explicit shorter
budgets still apply; the maximum stays 5000 ms. Request bodies are limited to 8 MiB, responses to
1 MiB, and pages to 50 items. Paging
tokens (`continuation`) are tied to the request and build, and stop working when the server restarts.

## Known limitations

- Sample-code links cover names the code proves (imports, fully qualified names) and calls on
  receivers with a declared type. Chained calls such as `X.newBuilder().label(...)` link only the
  first call. Text search still finds the rest.
- Five members of `TLspSelectController` in LuciadLightspeed 2024.0 are not stored: their overloads
  differ only in the package of a parameter type (AWT vs JavaFX `MouseEvent`), which current record
  identities can't tell apart. The ingest report lists them.
- A stored link with an empty target can't be returned by `get_record`; that record comes back
  `INAPPLICABLE` with the reason "Stored content is not representable under the current wire schema".
- No rollback, cleanup or backup commands yet; old bundles are kept on disk.

## Converted PDF and slide-deck guides

Run the offline converter separately, then allowlist its frozen `.md` files under `--guides` using `guides-allowlist.txt`. Ingestion never opens the original PDF/PPTX or executes a provider. Converted headers must contain `source`, `sourceSha256`, `sourceKind` (`pdf` or `slide-deck`), `converter`, `worker`, and nonempty `models`; paired notes-baseline fields must appear together. Page markers for PDF and slide markers for PPTX must be positive and strictly increasing. Invalid provenance or markers fail that file recoverably. Ordinary HTML/Markdown guides use `guide`.

`search_knowledge` accepts optional `sourceKind` with values `guide`, `pdf`, or `slide-deck`, including browse mode. Search/fetch records and relationship summaries display the kind (null for non-guides). Citation locators keep Markdown `relativePath`/`lines`; `original` contains the original path, SHA-256, conversion metadata and inclusive page/slide `range`. Markdown source hashes remain in stored payloads. Informal `notes` blocks remain searchable with lower lexical weight and truthful excerpts. Reports retain Markdown paths and originalSource/sourceKind alongside the existing exact/ambiguous/unresolved name counts.

Schema/4, content/2 and new runtime/lexical fingerprints require rebuilding incompatible catalogs/indexes from retained frozen Markdown. Keep old build directories; no automatic migration or deletion occurs. Identity/1 and guide/1 are unchanged. The [format approvals](contracts/sign-offs.json) record the 9.2 approval.
