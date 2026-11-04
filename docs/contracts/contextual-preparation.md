# Offline contextual preparation

`context/1` and `analysis-package/1` are preparation formats. **Technical format owner-ratified 2026-11-03** (Story 3.7).
The existing identity/1, schema/3 and read-tools/2 sign-offs do not ratify these formats.
They add no runtime database, MCP tool, active-build mutation, or publication permission.

## Prepare and reopen

```powershell
cli prepare-context --samples <install>/samples --out <preparation-dir> --sdk-version 2024.1.10
cli prepare-context --samples <project> --out <preparation-dir> --sdk-version 2024.1.10 --layout layout.json
```

The command prints `<preparation-dir>/<context-digest>`. The reusable operation is
`ContextPreparationService.prepare(samples, sdk, layout, BundleWriter)`; the command is only an
argument adapter. `ContextSnapshotStore.writer(out, samples)` implements its storage port.
Future workflow coordination can call this operation directly. Current-agent draft acceptance is 3.8,
contextual publication through existing stores is 3.10, and workflow integration is 3.11.

A bundle contains `manifest.json` and `sources/<raw-sha256>` files, deduplicated **within that
bundle**. No source blob is a pointer into another installation or store. `open(directory)`
verifies identity, every referenced blob, and each unit's byte/line metadata, including
deduplicated units. `importBundle(source, out)` copies verified retained bytes into an independent
bundle with the same identity. Originals may then be removed. A missing or altered blob fails
admission and later content reads. Unreferenced files confer no evidence or authority.

Bundles are staged under a unique sibling directory and atomically renamed to the digest.
Replay verifies an existing bundle rather than replacing it. A corrupt/conflicting existing
target rejects. Atomic-move failure rejects; there is no non-atomic fallback. Output inside the
sample tree, escaping file/directory links, and layout input inside the output are rejected.
Source traversal reuses `SourceAdmission` (100,000 files, 200,001 entries, depth 128, individual
paths up to 4,096 UTF-8 bytes and aggregate paths 16 MiB). Preparation retains Java plus root
`index.xml`, shell/batch launch metadata and `readme.txt`; binary libraries/resources are outside
this operation. Each source is at most 8 MiB; admitted source bytes total at most 256 MiB.

## Grouping profiles and partial coverage

`luciad-launch-index/1` was established by inspecting the installed LuciadFusion 2024.1.10 sample
tree, its `index.xml`, `encoder.geojson.bat`, and `src/samples` folders on 2026-11-02. An index
entry such as `<sample main="samples.encoder.geojson.Main"/>` identifies the existing
`src/samples/encoder/geojson/Main.java`. Its package directory is an application root. The
longest matching declared root owns nested packages. Different roots stay distinct even when
they import the same helper. `src/samples/common` is shared **only in this inspected profile**;
there is no general rule that arbitrary folders named `common` are shared. Entry classes are
hints, not a claim that a sample builds or runs. XML is scanned for this exact bounded form;
no XML entities, DTDs or external resources are resolved. Missing entry source is reported.

For this enclosing `samples` root, retained source paths include `src/`, while `recordIds` use
the canonical paths relative to `samples/src`, matching the existing documented example ingest
root. A snapshot rooted directly at `samples/src` uses its paths unchanged, has no launch-index
grouping, and needs explicit roots for membership. No record association claims catalog/API proof.

`explicit-roots/1` accepts this strict JSON override (paths relative to `--samples`):

```json
{"version":"sample-layout/1","roots":["apps/first","apps/second"],"shared":["helpers"]}
```

Nested declared application roots use the longest match; roots and shared directories cannot
overlap. Unmatched sources remain `UNASSIGNED`. Missing roots, parse issues, source/package
mismatches and missing launch sources remain visible in `issues`. With no recognized index or
override the profile is `unassigned/1`; preparation still freezes evidence and reports the
unrecognized layout. A package declaration must agree with its source path suffix; the
default package does not assert package hierarchy. Structural membership and non-static shared
import hints never merge applications or establish exact API identity.

The real installation smoke retained 1,162 units (1,141 Java), found 142 application groups,
665 application members and 181 shared units, and left 316 units unassigned (including launch
metadata). Its 341 issues comprised 46 missing launch sources and 295 unassigned Java sources.
This verifies that profile against this installation, **not complete application coverage**,
guide extraction, semantic correctness, compilation, runtime compatibility of samples, or
held-out evaluation. Tests also use wholly synthetic layouts; no proprietary source is checked in.

## Context and evidence contract

[context.schema.json](context.schema.json) defines the exact manifest fields. Units preserve
relative paths, source hash, byte and line count, kind, package/imports, example record IDs,
membership/application identity, shared source IDs, and entry hints. `GUIDE` descriptors preserve
ordered hierarchy, nullable 1-based page/slide, section, and the separate `notes` flag. They
support retained guide inputs; extraction remains 3.5/9.2. No directory inference changes a guide
note into slide content. All arrays are bounded to 10,000 elements; manifests and analysis inputs
are limited to 16 MiB and JSON depth 32 **before object materialization**. Unknown fields,
duplicate keys, trailing JSON, missing creator fields and unknown versions reject.

An evidence reference is `(sourceId, sourceHash, first, last, descriptor)` with inclusive 1-based
lines and an exact descriptor match. Context/content reads validate ownership, hash, range and
blob integrity; they never synthesize usable references to missing content. `ContextStore.units`
uses stable source-ID keysets, maximum 50 units and 1 MiB including the page envelope. Its cursor
is `(inventoryDigest, afterId)`, bound to the context digest; stale/foreign keys reject.
`content(reference, maxBytes)` returns UTF-8 text for the cited range, normalizing CRLF separators
to LF. Response budgets are 1..1 MiB; an oversized range rejects without truncating evidence.
Hash verification reads at most the admitted 8 MiB source, never an unbounded file.

## Digest framing and replay

All digests are lowercase SHA-256. Source hashes are SHA-256 of the **exact bytes**. Other
digests frame the domain and each field as ASCII UTF-8-byte-length, `:`, and UTF-8 bytes. There
are no delimiter joins. Arrays frame their label, decimal count, then elements. Booleans are
`true`/`false`; nullable page/slide fields frame `null`. Digests never include machine roots,
timestamps, credentials, or an active build ID.

* `s-<digest>`: domain `context-source/1`, SDK, source path.
* `a-<digest>`: domain `context-application/1`, SDK, declared application root.
* Layout: domain `sample-layout/1`, array `roots`, array `shared`, sorted and deduplicated.
* Input: domain `context-input/1`, units sorted by ID; each contributes ID, path, source hash,
  decimal bytes.
* Context: domain `context/1`, SDK, profile, layout digest, preparation recipe digest, input
  digest, unit count; then array `unit` for each unit and array `issues` (sorted/deduplicated).
  Unit fields are ID, path, source hash, decimal bytes, decimal lines, kind, package, membership,
  application; arrays `imports`, `records`, `shared`, `entries`; then descriptor array `hierarchy`,
  page, slide, section, notes. The recipe digest uses `context-recipe/1` with `java-parser/21`,
  `launch-index/1`, `no-exact-proof`.
* Analysis: domain `analysis-package/1`, context digest, provider name, model, configuration
  digest, analysis recipe digest, claim count. Each claim contributes ID, classification,
  concept, explanation, evidence count and references, then API-mention count; each mention
  contributes token, evidence count and references. Then association count; each association
  contributes type, from-claim ID, target-source ID, evidence count and references. Finish with
  array `issues`. Reference fields are source ID, hash, first, last, descriptor fields above.
* Approval evidence: domain `analysis-evidence/1`, each claim's references followed by its
  API-mention references, then all association references, in output order. Output digest binds interpretations, provider/recipe, context,
  links and partial-coverage issues. Different providers may consume identical frozen context.

The synthetic fixtures under [fixtures/contextual](fixtures/contextual) include Java and a
guide note, an independent context known answer
`ab095fc52f9767a86ed7910107734119510768e3984cad6aa568ead5e40473c1`, and analysis known answer
`4d7c5f20f536c4da49265fbfc77a61fd1cc2ae2844ad146514bd1fa18b8524dc`.
Python computes these expectations independently; Java reopens and validates the same bundle.

## Candidates and approvals

[analysis-package.schema.json](analysis-package.schema.json) retains concepts, explanations,
provider/model/configuration digest, analysis recipe digest, issues and multiple evidence
references per claim/association. Classifications are `CONCEPT_CANDIDATE` or
`EXPLANATION_CANDIDATE`. Contextual associations are `EXPLAINS`, `APPLICATION_MEMBER`,
`SHARED_IMPORT`, and `USES_API_CANDIDATE`; they are separate from runtime SDK relationship
types. Structural validation cannot certify a concept's truth, prove an SDK overload, supply
governance, assign best-practice quality, or imply full analysis coverage.

Each claim carries `apiMentions`: the Luciad type or member names it relies on, each as written
in the source (`token`, at most 1,024 characters) with one or more evidence references. The model
never selects a catalog record. Compilation (3.10) resolves each token through the same
deterministic catalog path as guide and sample names: an exact match links the claim and the
API record in both directions, so `get_relationships` from a type or member reaches the
explanations about it; ambiguous and unresolved mentions are stored explicitly, never guessed. A
claim also inherits the exact API links of the sample records whose lines it cites.

`writeAnalysis` validates and writes a separate immutable digest-named JSON artifact; no
analysis is embedded in a context manifest. `readAnalysis` validates context binding and actual
blob-backed evidence. An approval is a separate `analysis-approval/1` object (schema `$defs.approval`)
containing owner, output digest, context digest and evidence digest. Approval fields inside
generated output reject. Stale bindings reject. **A copied or forged but well-formed approval
passes structural binding only and confers no publication authority.** This API has no
approval-authorizing or publication method. The trusted operator transition belongs to 3.3/3.11.

Unknown format versions reject rather than being guessed or silently upgraded. Changed
source/layout/recipe/interpretations change the relevant digest and invalidate affected output
and approval. Reprepare or explicitly migrate and review; runtime builds need no rebuild merely
because these offline formats were added.

## Retained converted guides (Story 9.2)

`GuideContextPreparationService.prepare(guides, sdk, out)` retains allowlisted frozen Markdown in an independent `ContextSnapshotStore`. It performs bounded offline extraction and never reads PDF/PPTX originals or executes a provider. The existing context/1 format and validation remain unchanged: one GUIDE unit per file, original raw Markdown SHA-256, canonical guide record IDs, and a file descriptor. Maximum retained Markdown file size is 1 MiB, aggregate source bytes 256 MiB, unit count 10,000, and manifest 16 MiB. Oversized inputs reject preparation.

`GuideContextExtractor.sections(store, sourceId, maxBytes)` selects verified retained evidence and returns ordered sections, original provenance/ranges, Markdown line ranges, and separate NOTE blocks labelled `notes`. Section metadata is separate from context/1 descriptors; notes are informal evidence. Raw Markdown hashes survive CRLF normalization during selection. Reopening and selection reject missing/altered blobs. Analysis-only changes reuse this retained bundle and require no reconversion. Extraction issues are preserved; extraction alone establishes no analysis, approval or enriched-workflow completion. Workflow/CLI orchestration remains Story 3.11.


## Accept an agent draft (Story 3.8)

The operator runs their current coding agent with the [copyable handoff instructions](../agent-analysis-instructions.md).
`analysis-draft/1` is an authoring input, not a replacement for the ratified `analysis-package/1`.
[analysis-draft.schema.json](analysis-draft.schema.json) requires exactly `version`, nonempty
`claims`, `associations` and `issues`; nested claim, API-mention, association and evidence fields
reuse the ratified package contract. The same file's `$defs.selection` describes the separate
`{"sourceIds":[...]}` input: nonempty, unique, valid IDs from the admitted context. Every claim,
API-mention and association reference and every association target must be within this selection.
Selected blobs must exist and verify. The backend opens the entire admitted bundle, so corrupt
unselected retained evidence also invalidates the bundle.

Draft/selection admission rejects unknown/missing/duplicate fields, trailing JSON, unsupported
versions, coercion (including numeric text and fractional integer fields), empty claims/selection,
invalid evidence and unselected targets. Arrays have at most 10,000 entries, JSON depth 32 and
input/output JSON at most 16 MiB. Text is at most 4,096 characters, API tokens 1,024; recipe bytes
are at most 1 MiB. Recipe bytes may be empty but must be the actual instruction recipe used.
Provider/model labels are required nonblank strings (4,096 characters maximum); explicitly use
`unknown` when unavailable. No provider/network is called; usage and cost remain unknown.

Acceptance hashes raw recipe bytes with SHA-256. The configuration digest uses the existing
UTF-8 length framing with domain `analysis-acceptance-configuration/1`, provider name, model,
decimal selected-source count, then selected source IDs sorted lexically. Paths and selection
file ordering are excluded. Java creates/validates the existing package and verifies actual
blob-backed evidence. It writes a separate digest-named artifact atomically and reopens it.
Replay checks the existing package and bytes; conflicting files reject without overwrite.
A create-new `.accept-analysis.lock` serializes cooperating writers in an output directory;
concurrent attempts fail `OUTPUT_BUSY`, and a crash may require operator removal of the stale
lock after checking that no writer remains. Atomic-move failure rejects without a fallback.
Output within the context, linked/junction paths (including input ancestors), and UNC/network
paths reject before candidate writes. Acceptance does not modify sources or active stores.

From the repository root, after `./app/gradlew.bat -p app --offline :cli:installDist`, this complete
synthetic example needs no model, download or proprietary input:

```powershell
$taskFixtures=(Resolve-Path docs/contracts/fixtures/contextual).Path
$taskContext=Join-Path $taskFixtures 'ab095fc52f9767a86ed7910107734119510768e3984cad6aa568ead5e40473c1'
$taskOutput=Join-Path (Get-Location) '.tmp/story38-candidates'
& ./app/cli/build/install/cli/bin/cli.bat accept-analysis `
  --context $taskContext --draft (Join-Path $taskFixtures 'analysis-draft.example.json') `
  --sources (Join-Path $taskFixtures 'analysis-selection.example.json') `
  --provider synthetic --model unknown --recipe (Join-Path $taskFixtures 'agent-analysis-recipe.txt') `
  --out $taskOutput
if ($LASTEXITCODE -ne 0) { throw 'Synthetic draft rejected' }
```

Run the same command again to validate immutable offline replay. The expected output filename
is `19ba12713c7b08d6cb319ff95bb79b8e1875645e86d75863bd1feb60ae3da1cb.json`.
`acceptance.expected.json` records independently calculated configuration/recipe/output digests;
`python -m unittest discover -s tools/contracts -p test_contextual_preparation.py` recomputes them.
The synthetic claim cites both Java and guide-note evidence. Acceptance checks structural grounding
and actual bytes, not semantic truth or an approval. Automated provider adapters are deferred;
3.9 owns semantic quality and import grouping, 3.10 publication, and 3.11 orchestration.
