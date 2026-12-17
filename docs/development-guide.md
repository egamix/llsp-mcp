# Development Guide — LuciadLightspeed Knowledge MCP

How to build and contribute. To run the server and ingest an SDK, see the [server guide](server-guide.md).

## Prerequisites

- **JDK 25** (LTS). The build compiles and tests with an installed JDK 25 through a Gradle toolchain and will
  **not** auto-download one (`org.gradle.java.installations.auto-download=false` in
  [app/gradle.properties](../app/gradle.properties)). Gradle itself may run on JDK 21 or newer. To run the
  installed `cli` script, point `JAVA_HOME` at JDK 25. In IntelliJ, set the project SDK to 25.
- **Gradle wrapper 8.10** — no system Gradle needed; use `./gradlew` (or `gradlew.bat`).
- Git.

## Important: run from `app/`

The Gradle build root is [`app/`](../app/), not the repository root. Run all Gradle commands
from inside `app/`:

```bash
cd app
./gradlew <task>          # Linux/macOS/Git Bash
gradlew.bat <task>        # Windows cmd/PowerShell
```

## Common commands

| Task | Command (from `app/`) | Notes |
|---|---|---|
| Compile everything | `./gradlew build` | |
| Run all checks | `./gradlew check` | Includes `:checkDependencyDirection` (AD-1) on every module |
| Run tests | `./gradlew test` | JUnit 5 |
| Test one module | `./gradlew :cli:test` | |
| Verify AD-1 only | `./gradlew checkDependencyDirection` | Fails on any forbidden module edge |
| List projects | `./gradlew projects` | Shows the 12 subprojects |

The contract schemas and examples in [contracts/](contracts/README.md) are checked separately
with the Python verifiers listed there.

`AnalysisAcceptanceService.accept` validates and saves immutable offline candidates.
`AcceptAnalysisCommand` adapts the CLI options. See the [server guide](server-guide.md#prepare-and-check-an-explanation-batch)
for the workflow and the [preparation contract](contracts/contextual-preparation.md#accept-an-agent-draft-story-38)
for an executable synthetic example.

Verify changes with `./gradlew --offline :domain:test :cli:test checkDependencyDirection` from
`app/`, then `python -m unittest discover -s tools/contracts -p test_contextual_preparation.py`
and `python tools/contracts/verify_contracts.py` from the root. On this Windows host, the existing
loopback workaround is `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`; use the
installed Gradle cache (`GRADLE_USER_HOME=C:/Users/UserAdmin/.gradle`). Acceptance tests arm the
egress guard, use synthetic Java/guide evidence, and independently check digest framing.

## Corporate-proxy / TLS workaround

First dependency resolution from Maven Central can fail PKIX behind a corporate proxy. If you
hit a PKIX / certificate error, trust the Windows cert store for the build:

```bash
GRADLE_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./gradlew check
```

## Conventions and constraints (for contributors)

The [architecture diagram](design/architecture.html) traces ingestion and serving across the
system. `domain` owns shared data and ports, `cli` coordinates the workflow, and `config`
supplies settings. Ingest modules produce records, and the catalog, search, retrieval, and MCP
modules store and serve them. `embeddings-onnx` and `ingest-trainings` remain module shells.

- **Package names never contain the segment `luciad`** — the root group is
  `com.luciadmcp.knowledge.*`. (Directory names, Gradle project names, and filenames are
  unaffected — only Java packages.)
- **Respect the inward-only dependency direction (AD-1).** New module edges must be added to
  the `allowedProjectDeps` allow-list in [app/build.gradle.kts](../app/build.gradle.kts);
  otherwise `:checkDependencyDirection` fails the build. Reach engines/parsers (Lucene, ONNX,
  SQLite, JSoup, JavaParser) only through `domain` ports — never as direct deps of `domain`,
  `retrieval`, or `mcp`.
- **Zero egress at serve/offline-ingest time (AD-9).** No HTTP/DNS/socket calls, no crawlers,
  no model downloaders on the serving classpath. The `cli` egress-guard tests enforce this.
  There is no network exception. PDF and PPTX files are converted to markdown by a separate
  docling worker before ingest (AD-28); ingest only reads the markdown.
- **Version pins live in the catalog** ([libs.versions.toml](../app/gradle/libs.versions.toml)),
  not scattered in module build files.
- **Tests are JUnit 5.** `useJUnitPlatform()` is wired globally; a module opts in by declaring
  `testImplementation(libs.junit.jupiter)` and `testRuntimeOnly(libs.junit.platform.launcher)`.

## Project tracking (BMad)

Work is planned and tracked under `_bmad-output/`; see the [roadmap](roadmap.md) for status and links to
the PRD, architecture spine, epics and sprint tracker.
