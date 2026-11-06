# Pre-3.9 import-based grouping verification — 2026-11-04

The grouping prerequisite is implemented. Story 3.9's grounded analysis and its real-sample/guide
pilot remain unimplemented; this change neither generates explanations nor publishes knowledge.
Independent review and its follow-up are complete; all eight findings were addressed and no concrete regression remained.

## Behavior

`luciad-import-reachability/1` replaces the launch-index folder heuristic. Indexed main classes
seed their existing launch package/root application. Multiple entry classes in one root remain
one application. Non-static sample imports, exact-package wildcards, nested-type owner imports
and implicit same-package peers are followed transitively. Cycles terminate. Reachability from
one root gives application membership, from multiple roots gives shared classification, and
from none leaves the source unassigned. `common` folders have no special status.

Explicit root/shared overrides and unknown-layout handling retain their profiles and recipe.
Source/application identities, retained bytes and example record associations remain intact.
The changed automatic profile/recipe and memberships produce a new context digest, requiring
repreparation before new analysis. Existing context/1 and analysis-package/1 files stay readable;
no runtime index, schema, MCP tool or publication path changes.

Bounds: 100,000 explicit import edges, 1,000,000 traversal work steps and 100,000 retained shared
references. Over-budget grouping rejects rather than returning a misleading partial membership.
Invalid or ambiguous source types cannot acquire membership through the graph.

## Executed checks

From `app/`, using the installed cache and existing Windows loopback workaround:

```powershell
$env:GRADLE_USER_HOME='C:/Users/UserAdmin/.gradle'
$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk'
./gradlew.bat --offline :ingest-examples:test :cli:test checkDependencyDirection :cli:installDist --console=plain
```

Initial run: BUILD SUCCESSFUL in 32 seconds. Ingest examples: 13 tests, zero failures/errors/skips.
CLI: 150 tests, zero failures/errors, one existing unrelated symlink skip. Dependency-direction
checks and distribution build passed. The grouping tests exercise transitive helpers, a shared
cycle, single-application helpers, same-package peers, wildcard package boundaries, imported
nested types, multiple entry classes in one root, unimported nested files, missing/invalid and
ambiguous sources, deterministic input ordering, preserved manual overrides and edge exhaustion.

Implementation/test commit: `e3a5346ea4aea60bdb7da49d6c60cb9cf84b40ff`.

## Real installed samples

Read-only source: `D:/LuciadFusion/LuciadFusion_2024.1.10/samples`, SDK `2024.1.10`.
Only source preparation ran; no sample compilation/execution, model invocation or network access.
No proprietary source is committed. Private bundles and measurements remain under the ignored
`app/build/grouping-verification/` directory.

```powershell
java -Xmx1g -cp "app/cli/build/install/cli/lib/*" com.luciadmcp.knowledge.cli.CliMain prepare-context --samples D:/LuciadFusion/LuciadFusion_2024.1.10/samples --out app/build/grouping-verification/contexts --sdk-version 2024.1.10
```

| Java classification | Historical folder profile (3.7 report) | Import profile rerun |
|---|---:|---:|
| Unique application member | 665 | 485 |
| Shared | 181 | 539 |
| Unassigned | 295 | 117 |
| Total Java sources | 1,141 | 1,141 |

Both retain 1,162 total units, including 21 metadata units. The automatic graph has 142 seeded
launch roots. There are 117 distinct application IDs among uniquely owned Java units; other
roots have entirely shared files, not absent seeds. The remaining 46 indexed main classes with
missing source stay explicit. There were no parse/path/ambiguous/unresolved-import issues on this
installation; the new report has 117 UNASSIGNED_SOURCE and 46 MISSING_ENTRY_SOURCE issues.

New context digest: `753015c9b116f17dc41cecfeba82cb6034dc70369c12d842aaf494a2e5310014`.
The manifest is 2,358,739 bytes and contains 6,486 shared-source hints. First process elapsed
22.905 seconds; identical replay elapsed 6.957 seconds and returned the same bundle without
changing manifest bytes or modification time. These are two local observations including JVM
startup, not performance targets. The writer reopens/validates each bundle against retained bytes.

## Remaining gaps

The 117 unassigned Java files remain available as evidence and are not claimed unnecessary.
They include server/configuration examples, format/layer factories and utilities outside the
supported launch/import closure. Their exact list is retained privately in `summary.json`.
Fully-qualified-only usages, static-only imports, extra top-level types whose name differs from
the file, reflection, plugin configuration and resource loading are outside this approximation;
absence from the import closure is not proof of runtime independence. Explicit overrides can
represent exceptional layouts. Same-package/wildcard expansion is conservative, not semantic
Java symbol solving. No compatibility, full-application coverage or outcome improvement is claimed.

## Reproduce aggregation and replay

From the repository root, after rebuilding the CLI, the following source-free procedure runs
preparation twice, aggregates all counts, and verifies unchanged replay. Adjust only the SDK
source path/version for a different authorized installation. It writes private measurements under
ignored build output; it does not print or commit source text.

```powershell
@'
import collections, json, re, subprocess, time
from pathlib import Path
out = Path('app/build/grouping-verification').resolve()
out.mkdir(parents=True, exist_ok=True)
command = ['java', '-Xmx1g', '-cp', str(Path('app/cli/build/install/cli/lib/*').resolve()),
           'com.luciadmcp.knowledge.cli.CliMain', 'prepare-context',
           '--samples', 'D:/LuciadFusion/LuciadFusion_2024.1.10/samples',
           '--out', str(out / 'contexts'), '--sdk-version', '2024.1.10']
start = time.monotonic()
first = subprocess.run(command, capture_output=True, text=True, check=True)
seconds = time.monotonic() - start
bundle = Path(first.stdout.strip())
manifest = bundle / 'manifest.json'
frozen, stamp = manifest.read_bytes(), manifest.stat().st_mtime_ns
data = json.loads(frozen)
units = data['units']
java = [u for u in units if u['kind'] == 'JAVA']
index = next(u for u in units if u['path'] == 'index.xml')
index_text = (bundle / 'sources' / index['sourceHash']).read_text(encoding='utf-8')
mains = re.findall(r'<sample\s+main="([A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)+)"\s*/>', index_text)
paths = {u['path'] for u in units}
unusable = {i.split(': ', 1)[1] for i in data['issues'] if i.startswith('UNUSABLE_ENTRY_SOURCE: ')}
roots = {('src/' + m.replace('.', '/') + '.java').rsplit('/', 1)[0]
         for m in mains if m not in unusable and 'src/' + m.replace('.', '/') + '.java' in paths}
start = time.monotonic()
second = subprocess.run(command, capture_output=True, text=True, check=True)
replay_seconds = time.monotonic() - start
assert Path(second.stdout.strip()) == bundle
assert manifest.read_bytes() == frozen and manifest.stat().st_mtime_ns == stamp
summary = dict(profile=data['profile'], digest=data['digest'], units=len(units), java=len(java),
               seededApplicationRoots=len(roots),
               applications=len({u['application'] for u in java if u['application']}),
               membership=dict(collections.Counter(u['membership'] for u in java)),
               issues=dict(collections.Counter(i.split(':', 1)[0] for i in data['issues'])),
               sharedLinks=sum(len(u['sharedSourceIds']) for u in java), manifestBytes=len(frozen),
               seconds=round(seconds, 3), replaySeconds=round(replay_seconds, 3), replayUnchanged=True)
(out / 'summary.json').write_text(json.dumps(summary, indent=2), encoding='utf-8')
print(json.dumps(summary, indent=2))
'@ | python -
```

The `applications` count intentionally includes only uniquely owned membership IDs. Enumerate all
seeded roots from the retained index/entry hints, not from that field alone. This preserves honest
shared classification without adding or changing a preparation format.


## Review fixes and final verification

The independent review's eight findings were addressed: locally declared seed/nested-type checks,
package-indexed/budgeted shared hints, preserved explicit-override admission, distinct traversal and
retained-hint budget tests, documented all-shared-root identity enumeration, corrected planning
statements and the reproducible procedure above. Final Gradle run passed in 32 seconds: **17 ingest
example tests**, including **12 grouping cases**, and **150 CLI tests**, zero failures/errors and one
unrelated preexisting CLI skip. Dependency-direction checks and distribution build passed.
Contextual Python: **5 passed**. Existing synthetic contract checks: **136 passed**.

The documented aggregation/replay procedure ran against the final implementation and returned the
same context digest, classifications, 142 seeded roots and 6,486 hints. Final observations were
6.920 seconds then 6.931 seconds with identical manifest bytes/timestamp. Initial timing above is
retained as the first-build observation. No private source or retained evidence was modified.

Review-fix commit: `65266d48506673de6b5f8a6d79c217380f13fc11`. Independent follow-up verified the original eight dispositions against final files and passing XML results; no further defect was found. Story 3.9 semantic analysis remains backlog.
