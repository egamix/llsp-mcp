# Story 3.8 verification — 2026-11-04

Implementation is complete for the owner-approved current-agent handoff. Parent acceptance and matrix audits passed. Independent focused review found no high-confidence defects. Automated provider adapters remain deferred.

## Executed checks

From `app/`, with cached dependencies and the existing Windows loopback workaround:

```powershell
$env:GRADLE_USER_HOME='C:/Users/UserAdmin/.gradle'
$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk'
./gradlew.bat --offline :domain:test :cli:test checkDependencyDirection :cli:installDist --console=plain
```

- Final run: **BUILD SUCCESSFUL**, 29 seconds. Domain: 33 tests, no failures/errors/skips.
  CLI: 150 tests, no failures/errors, one preexisting unrelated symlink skip
  (`IngestArgumentContractTest.outputSymlinkedIntoInputDirectoryIsRejected`).
- New focused acceptance suite: **11 passed, zero skipped**. The link test used a Windows
  junction fallback. The successful multi-source test arms the existing egress guard after its
  deliberate-lookup self-test and observes no egress during service/CLI acceptance or replay.
- `python -m unittest discover -s tools/contracts -p test_contextual_preparation.py`:
  **5 passed**, independently recomputing source/context/existing-output and new acceptance
  metadata/output identities and checking draft/selection schemas.
- `python tools/contracts/verify_contracts.py`: **136 synthetic checks passed**.
- `git diff --check`: passed. `graft build`: passed (252 files, 2,314 nodes).

The first broad run exposed a Windows short-path/canonical-path mismatch in the new service;
the follow/no-follow real-path checks now accept ordinary Windows short paths while rejecting
links/junctions. Focused tests also exposed Jackson numeric-to-string coercion. Strict snapshot
admission now explicitly rejects it, as well as fractional integer fields. Final runs above
include both fixes. No dependency download, model execution or paid call was needed.

## Measured synthetic CLI demonstration

Executed the complete command documented in
`docs/contracts/contextual-preparation.md#accept-an-agent-draft-story-38`, using only checked-in
synthetic Java and guide-note evidence. Output:

```text
.tmp/story38-candidates/19ba12713c7b08d6cb319ff95bb79b8e1875645e86d75863bd1feb60ae3da1cb.json
```

Initial process: **8,576 ms**; identical replay: **504 ms**; artifact: **2,181 bytes**.
Replay reopened and validated the existing package, returned the same path and preserved its
last-write timestamp. These are one local wall-clock observation including JVM startup, not a
performance target. Acceptance itself reopens output with actual evidence; the Java test also
reads both cited source ranges. Fixture expected digests are independently calculated:

| Identity | Expected SHA-256 |
|---|---|
| Configuration | `c44cdf3a26c632d5f36f7991263b853bc3e3b04626133d6c9d2da5d38720f790` |
| Recipe bytes | `e6f3456fa842c3a6a7834d923c2a32c2efc73f4af73a7f2fd6b60ba9f02b96aa` |
| Output | `19ba12713c7b08d6cb319ff95bb79b8e1875645e86d75863bd1feb60ae3da1cb` |

The recipe fixture is marked `-text` in `.gitattributes` because its exact bytes determine the
known answer. Provider/model labels in this demonstration are `synthetic`/`unknown`.

## Acceptance matrix

All tests below are in `AcceptAnalysisCommandTest`.

| Required behavior | Executed coverage |
|---|---|
| Multi-source candidate; actual evidence; service/CLI equivalence; relocation; deterministic identity/replay | `multisourceServiceCliReplayRelocationAndIndependentIdentityOffline` |
| Invalid JSON/version/metadata/approval; missing/unknown/duplicate fields; strict nested types | `strictDraftTopLevelVersionsMissingUnknownDuplicatesAndTrailing`, `strictNestedTypesAndMissingFieldsRejectWithoutCoercion` |
| Empty/duplicate/invalid/foreign selection | `emptyDuplicateInvalidOrForeignSelectionsReject` |
| Empty/duplicate claims, invalid ranges/descriptors, stale/foreign evidence and targets | `invalidRangesDescriptorsStaleForeignAndUngroundedReferencesReject` |
| Every claim/API/association reference and target belongs to selection | `allReferenceKindsAndTargetsMustBeWithinSelection` |
| Corrupt/missing selected blobs; evidence remains unchanged | `missingOrCorruptSelectedSourcesRejectAndLeaveEvidenceUnchanged` |
| Array/depth/input-byte/recipe bounds | `depthArrayByteAndRecipeBoundsRejectBeforeSaving` |
| Output inside context, conflicting output, busy writer, missing input | `outputContainmentConflictsBusyAndMissingInputsReject` |
| Required provider/model labels; CLI options; bounded typed failures | `providerLabelsAndCliOptionsAreRequiredAndFailuresStayBounded` |
| Escaping output/input ancestor link/junction | `escapingLinksAreRejected` |

## Limits and remaining work

Acceptance validates structure, identity, selected scope and blob-backed evidence. It does not
verify semantic truth, authenticate operator-supplied provider labels, grant approval or publish.
The current agent is user-controlled; prompt restrictions are instructions, not a process
sandbox. Unknown usage/cost stays unknown. No proprietary source was used for the demonstration.
Formal evaluation remains incomplete despite the owner-satisfied pre-3.8 initial comparison check.

The create-new output lock rejects concurrent cooperating writers rather than waiting. A crash
can leave `.accept-analysis.lock`; remove it only after confirming no acceptance is running.
There is no non-atomic persistence fallback. Sources and runtime stores are never written.
Semantic quality/import-reachability grouping belong to 3.9, reviewed publication to 3.10 and
resumable orchestration to 3.11. The former automated-adapter requirements are preserved in
`deferred-work.md`; none is claimed complete by this handoff.

Implementation/test commit: `0fe14af0aa0d45c27b2044628c426aa2615b7c26`. Documentation/planning commit: `81fbfbc77ae536a09be0c0cf5eddf7e512798c00`. Parent verified the committed diff against the spec and actual JUnit XML results: 33 domain tests, 150 CLI tests, zero failures/errors, one preexisting unrelated skip; all 11 new acceptance tests ran and passed. Independent review traced parsing, evidence/scope, identity, paths, locking and replay and reported no high-confidence findings. No review patch was required.

Synthetic candidate, measurement JSON and command logs were retained under `app/build/story38-verification/` after completion; the `.tmp` locations above record the original demonstration commands. No proprietary source, active index or live service was changed.
