# Literal-reflection grouping verification — 2026-11-04

The approved first residual-grouping extension is implemented and independently reviewed. It
does not implement configuration/framework entry points, other reflection APIs or Story 3.9's
grounded-analysis pilot. No provider, live index or running service was changed.

## Supported behavior

Automatic profile `luciad-import-reachability/2` retains import/same-package traversal and adds
AST-evidenced `Class.forName` and `java.lang.Class.forName` calls. One-argument and three-argument
forms require a literal class name. Binary member names (`Outer$Inner`) and object-array names
are supported; invalid dotted member names, malformed sample descriptors, computed arguments,
missing sources and colliding binary names remain explicit unresolved issues.

Every actual top-level/member declaration is indexed through its existing example identity,
including secondary top-level types in another-named source file. Local/anonymous compiler-assigned
binary names are not guessed. Receiver checks consider call-local declarations, parameters,
locals, named/anonymous/enum/record fields, try resources, imports, common Java 21 pattern flow
and switch entries. Unrelated scopes and constructor arguments keep their proper binding behavior.
This is syntax evidence, not full inherited/classpath-based Java binding or runtime compatibility.

The collector never loads classes or evaluates source expressions. Comments, strings and unrelated
receivers create no edges. Both recognized references and declared types are capped at 10,000 per
file and participate in global work limits; reflection edges and shared hints use the existing edge
budgets. Manual override and unknown-layout profiles remain unchanged. New automatic profile/recipe
identity requires repreparation; context/1 and analysis-package/1 formats are unchanged.

## Executed verification

From `app/`, using cached dependencies and the existing Windows loopback workaround:

```powershell
$env:GRADLE_USER_HOME='C:/Users/UserAdmin/.gradle'
$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk'
./gradlew.bat --offline :ingest-examples:test :cli:test checkDependencyDirection :cli:installDist --console=plain
```

Final result: BUILD SUCCESSFUL in 33 seconds. **32 ingest-example tests**, zero failures/errors/skips;
**150 CLI tests**, zero failures/errors and one preexisting unrelated symlink skip. Dependency
direction and distribution build passed. Contextual Python checks: **5 passed**. Existing synthetic
contract verification: **136 passed**. No model call or dependency download was needed.

Coverage includes literals/overloads, binary nested/object-array names, transitive/shared targets,
malformed/missing/ambiguous targets, secondary top-level types, reference bounds, comments/strings,
binding scopes/patterns, resources, anonymous/enum/record fields, deterministic source ordering,
source/example identities, and preserved manual overrides. Existing budget and offline CLI tests
also ran. Seven review findings were patched with regressions; focused follow-ups verified the
dispositions without a remaining concrete defect.

Implementation/test commit: `0badced024531a2b15b8063f6dc44adc5e2b534e`.

## Real installed samples

Source: `D:/LuciadFusion/LuciadFusion_2024.1.10/samples`, SDK `2024.1.10`. Only source preparation
ran; no SDK sample was compiled/executed. Private bundles, test logs and measurements remain in
ignored `app/build/reflection-grouping-verification/`; no proprietary source is committed.

| Java classification | Imports only (/1) | With literal reflection (/2) |
|---|---:|---:|
| Unique application member | 485 | 485 |
| Shared | 539 | 544 |
| Unassigned | 117 | 112 |
| Total Java sources | 1,141 | 1,141 |

All 1,162 retained units preserve their raw source hashes and existing example record IDs.
The five newly shared sources are the advanced time-toolbar package's `AdvancedTimeToolbar`,
`AdvancedTimeToolbarOptionsPanel`, `AdvancedTimeToolbarSimulatorModel`, `IntervalSimulatorModel`
and `AdvancedTimeSlider`. The retained `TimeToolbarFactory` literal reflective call supplies the
previously missing edge. Shared-source hints increased from 6,486 to 6,507.

New context digest: `f048bd30f627fb8bd2d34077afcf56d0430cdcf1f1a0b1325ad64f7b80878d3a`.
Issues remain explicit: 46 missing indexed main sources, 112 unassigned Java sources, and one
computed reflective name at `src/samples/earth/preprocessor/AssetFactory.java:106`.
The 112 sources are retained evidence; none is declared unnecessary.

The first preparation observed 24.085 seconds and replay 8.741 seconds. After review fixes,
the full procedure observed 8.629 and 8.786 seconds with the same digest/classifications and
unchanged manifest bytes/timestamp. A final post-fix replay took 8.529 seconds and again preserved
the manifest. These include JVM startup and cache variation, not performance targets.

## Reproduce grouping, aggregation and replay

After building the CLI, run this source-free procedure from the repository root. Adjust the SDK
path/version for another authorized installation. It prepares twice, aggregates counts and checks
replay without printing source text. The optional baseline comparison uses the retained /1 bundle
when available; current counts/replay do not depend on keeping old build artifacts.

```powershell
@'
import collections, json, subprocess, time
from pathlib import Path
out = Path('app/build/reflection-grouping-verification').resolve()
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
java = [u for u in data['units'] if u['kind'] == 'JAVA']
baseline = Path('app/build/grouping-verification/contexts/753015c9b116f17dc41cecfeba82cb6034dc70369c12d842aaf494a2e5310014/manifest.json')
if baseline.exists():
    old = {u['id']: u for u in json.loads(baseline.read_text(encoding="utf-8"))['units']}
    assert all(u['sourceHash'] == old[u['id']]['sourceHash'] and
               u['recordIds'] == old[u['id']]['recordIds'] for u in data['units'])
start = time.monotonic()
second = subprocess.run(command, capture_output=True, text=True, check=True)
replay_seconds = time.monotonic() - start
assert Path(second.stdout.strip()) == bundle
assert manifest.read_bytes() == frozen and manifest.stat().st_mtime_ns == stamp
summary = dict(profile=data['profile'], digest=data['digest'], units=len(data['units']), java=len(java),
               membership=dict(collections.Counter(u['membership'] for u in java)),
               issues=dict(collections.Counter(i.split(':', 1)[0] for i in data['issues'])),
               sharedLinks=sum(len(u['sharedSourceIds']) for u in java),
               seconds=round(seconds, 3), replaySeconds=round(replay_seconds, 3),
               baselineCompared=baseline.exists(), replayUnchanged=True)
(out / 'reproduced-summary.json').write_text(json.dumps(summary, indent=2), encoding='utf-8')
print(json.dumps(summary, indent=2))
'@ | python -
```

Further entry-point/configuration evidence and computed/other reflection APIs remain separate
work. These results establish five additional structural source associations, not complete
application context, semantic correctness, approved analysis or improved agent outcomes.
