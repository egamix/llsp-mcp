# Story 3.7 implementation verification — 2026-11-02

Implementation and independent workflow code review are complete; host Gradle verification
passed on 2026-11-03 (see below); the owner ratified the new formats on 2026-11-03. No provider,
active build, runtime schema, read tool or SDK proof rule was changed.

## Executed checks

* All current production Java sources compiled successfully with Java 21.0.5, followed by all
  domain, ingest-examples and CLI test sources, using the already installed CLI dependency jars
  and cached JUnit dependencies. Compiler emitted existing deprecation/unchecked notices.
* Parent final focused JUnit rerun after review fixes: **14 found, 14 started, 14 successful,
  zero skipped/aborted/failed**. The earlier implementation run had 11 tests before the three
  new review regressions.
* `python tools/contracts/verify_contracts.py`: **136 checks passed**.
* `python -m unittest discover -s tools/contracts -p test_contextual_preparation.py`:
  **4 tests passed**, including independent framed hashes and schema/adverse fixtures.
* `graft build`: successful (228 files, 2,046 nodes at the recorded run).
* Real installed-layout preparation: successful against
  `D:/LuciadFusion/LuciadFusion_2024.1.10/samples`, with SDK `2024.1.10`.
  Final context digest `d2cabbfc1d4a1bc38a82ef88be1ab4b264e619cc600d9f8470dfa66094a63bab`.
  1,162 units, 1,141 Java, 142 application IDs, 665 application members, 181 shared,
  316 unassigned. 341 issues: 46 missing launch sources and 295 unassigned Java sources.
  This is real-layout profile evidence, not complete application or guide coverage.

## Matrix audit

| Required row | Executed covering tests |
|---|---|
| Two applications, nested packages, common helper | `launchProfileRetainsTwoRootsNestedPackagesAndSharedHelpers` (also compares canonical existing example record IDs) |
| Unknown layout/package mismatch/override | `unknownLayoutAndPackageMismatchAreExplicitAndOverridesDoNotMerge` |
| Relocated/reopened frozen evidence | `serviceCliEquivalentReopenWithoutOriginalsRelocateAndDeduplicate` (also imports retained content, moves the old store, verifies independence) |
| Missing/altered blobs, foreign refs, invalid ranges | `absentAlteredForeignAndInvalidRangesRejectAtOpenAndAtRead`, `deduplicatedUnitsEachValidateTheirMetadataBeforeWriteAndAtOpen` |
| Embedded/stale/forged-shaped approval | `multiSourceAnalysisAndCopiedApprovalRemainCandidatesAndStaleRejects`, `approvalBindingDoesNotOfferAuthorization`, `independentPythonFixtureRetainsGuideNotesAndKnownDigests` |
| Oversize/depth/unit limits, escaping links, stale cursor | `admissionBoundsUnknownVersionsAndOutputContainmentBeforeWriting`, `escapingLinkRejected` (Windows junction fallback), `serviceCliEquivalentReopenWithoutOriginalsRelocateAndDeduplicate` |
| Guide descriptor, independent source/context/output hashes | `framedIdentityAndGuideDescriptorRemainSeparateFromRuntime`, `independentPythonFixtureRetainsGuideNotesAndKnownDigests`, Python known-answer tests |
| Review regressions: package boundary and strict JSON types | `packagePathSuffixMustStartAtDirectoryBoundary`, `numericClassificationRejectsThroughAnalysisReader`, `stringScalarCoercionsRejectThroughAnalysisReader` |

All named story tests above ran and passed. Missing/altered evidence cannot produce a usable
read; syntactically valid copied approval only validates a binding and has no authorization API.

## Host Gradle verification (2026-11-03)

Run on master at `3bdae5f` from `app`, with the loopback workaround and forced test re-execution:

```powershell
$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk'
./gradlew.bat :domain:cleanTest :domain:test :ingest-examples:cleanTest :ingest-examples:test :cli:cleanTest :cli:test checkDependencyDirection --console=plain
```

`BUILD SUCCESSFUL`. Results: domain 33, ingest-examples 8, cli 137 tests; **zero failures or
errors**. One skip: `IngestArgumentContractTest.outputSymlinkedIntoInputDirectoryIsRejected`
(Windows symlink privilege, the same abort as the direct run). `checkDependencyDirection` passed
in all 12 modules. `MvpConnectionTest.publishedImportSurvivesDeletionAndRealSdkConnection`
passed under Gradle, so the earlier `HTTP_START_FAILED` came from the direct-run harness, not
production code. This supersedes the limitation below.

## Required Gradle limitation (2026-11-02, superseded)

From `app`, attempted:

```powershell
$env:GRADLE_USER_HOME="C:/Users/UserAdmin/.gradle"
./gradlew.bat --no-daemon :domain:test :ingest-examples:test :cli:test checkDependencyDirection --offline
```

Gradle could not establish its daemon loopback connection. The stack trace ended at
`java.net.SocketException: Invalid argument: connect`, `UnixDomainSockets.connect0`,
`PipeImpl$Initializer$LoopbackConnector`, `WEPollSelectorImpl`, and Gradle `SocketConnection`.
IPv4 and `-Djava.nio.channels.spi.SelectorProvider=sun.nio.ch.WindowsSelectorProvider` did not
resolve it. The default cache `C:/.gradle` also lacked write access; the explicit user cache
needed sandbox escalation. **The required Gradle tasks and checkDependencyDirection have not
passed and are not claimed as passed.** No dependency declarations were changed.

Exploratory direct discovery of all three modules ran 170 tests: initial fallback had 167
successes, one existing symlink-privilege abort, and two existing runtime failures. Correcting
schema precedence but accidentally omitting the egress-service resource produced 164 successes,
one abort, five failures (one deadline, three missing egress-guard resource, HTTP startup).
An isolated rerun with both current schemas and required egress resources ran eight existing
runtime tests: seven passed (including all prior schema/deadline/egress failures), and only
`MvpConnectionTest.publishedImportSurvivesDeletionAndRealSdkConnection` failed with
`HTTP_START_FAILED`. Thus a full clean runtime-regression pass is **not** claimed. The HTTP
startup failure and Gradle environment remain unresolved limitations; production runtime code
was left unchanged.

## Direct fallback reproduction

From the repository root, using cached dependencies (no downloads):

```powershell
New-Item -ItemType Directory -Force .tmp/story37-classes | Out-Null
$taskJars=@(Get-ChildItem app/cli/build/install/cli/lib/*.jar | ForEach-Object FullName)
$taskJars+=@(Get-ChildItem C:/Users/UserAdmin/.gradle/caches/modules-2/files-2.1/org.junit*,C:/Users/UserAdmin/.gradle/caches/modules-2/files-2.1/org.opentest4j,C:/Users/UserAdmin/.gradle/caches/modules-2/files-2.1/org.apiguardian -Filter *.jar -Recurse | Where-Object Name -NotLike "*sources*" | ForEach-Object FullName)
$taskCp="docs;app/cli/src/test/resources;app/ingest-examples/src/test/resources;app/domain/src/test/resources;.tmp/story37-classes;"+($taskJars -join ";")
$taskSources=@(Get-ChildItem app/*/src/main/java -Recurse -Filter *.java | ForEach-Object FullName)
javac -cp $taskCp -d .tmp/story37-classes $taskSources
$taskTests=@(Get-ChildItem app/domain/src/test/java,app/ingest-examples/src/test/java,app/cli/src/test/java -Recurse -Filter *.java | ForEach-Object FullName)
javac -cp $taskCp -d .tmp/story37-classes $taskTests
```

Use this temporary launcher as `.tmp/Story37Tests.java`:

```java
import org.junit.platform.launcher.core.*;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;
public class Story37Tests {
 public static void main(String[] args) {
  var request=LauncherDiscoveryRequestBuilder.request().selectors(
   DiscoverySelectors.selectClass("com.luciadmcp.knowledge.domain.PreparationContextTest"),
   DiscoverySelectors.selectClass("com.luciadmcp.knowledge.ingest.examples.SampleContextExtractorTest"),
   DiscoverySelectors.selectClass("com.luciadmcp.knowledge.cli.PrepareContextCommandTest")).build();
  var listener=new SummaryGeneratingListener();var launcher=LauncherFactory.create();
  launcher.registerTestExecutionListeners(listener);launcher.execute(request);
  listener.getSummary().printTo(new java.io.PrintWriter(System.out));
  listener.getSummary().printFailuresTo(new java.io.PrintWriter(System.out));
  if(listener.getSummary().getTestsFailedCount()>0||listener.getSummary().getTestsAbortedCount()>0)System.exit(1);
 }
}
```

```powershell
javac -cp $taskCp -d .tmp/story37-classes .tmp/Story37Tests.java
java "-Djava.io.tmpdir=D:/workspace/luciad-mcp/.tmp" -cp $taskCp Story37Tests
java "-Djava.io.tmpdir=D:/workspace/luciad-mcp/.tmp" -Xmx1g -cp $taskCp com.luciadmcp.knowledge.cli.CliMain prepare-context --samples D:/LuciadFusion/LuciadFusion_2024.1.10/samples --out D:/workspace/luciad-mcp/.tmp/story37-real-final --sdk-version 2024.1.10
```

For full discovery the exploratory launcher used
`DiscoverySelectors.selectClasspathRoots(Set.of(Path.of(".tmp/story37-classes").toAbsolutePath()))`.
The isolated rerun selected `MvpConnectionTest`, `ReadToolsBoundaryTest`, `IngestEgressTest`,
and `PipelineEgressTest` by their fully qualified names with current docs/test resources first.
Parent removed the failed-test junction before recursively cleaning verified workspace-local
Story 3.7 temporary directories, compiled classes, launchers, logs, probes and private real-source
bundles. Original SDK files and unrelated `.tmp/uv-cache` remain. Only synthetic frozen evidence
is committed. Reproduce the checks by creating the temporary launcher above.

## Independent review and parent verification

One context-free focused reviewer inspected the complete diff, traced execution and reproduced
two defects: package-suffix matching without a segment boundary, and numeric enum coercion.
Parent additionally reproduced string-to-boolean/integer coercion. Each finding was triaged
medium/patch; all were fixed and regression-tested in
`293ff2edc2be639393a85643399ef851151bcbc1`. Parent inspected the fixes and independently reran
all 14 story tests, four Python tests and 136 existing contract checks successfully. No review
finding was deferred. The required Gradle/HTTP limitations above were not concealed or waived.

## Cohesive implementation history

* `f81723f147983d40d33fd162ce5f3f993eeee21d`: domain contracts and domain tests.
* `511a340bf47da1266d14d540a5d88aa0ec67a41f`: extractor/service, local snapshot store, CLI and tests.
* Follow-up changes retain canonical example associations, validate every deduplicated unit,
  import independent bundles, add bounds/adverse fixtures and document pending technical review.
