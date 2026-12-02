# Offline contextual preparation

`context/1` and `analysis-package/1` are preparation formats. **Technical format owner-ratified 2026-11-03** (Story 3.7).
The existing identity/1, schema/3 and read-tools/2 sign-offs do not ratify these formats.
They add no runtime database, MCP tool, active-build mutation, or publication permission.

## Prepare and reopen

```powershell
cli prepare-context --samples <install>/samples --out <preparation-dir> --sdk-version 2024.1.10
cli prepare-context --samples <project> --out <preparation-dir> --sdk-version 2024.1.10 --layout layout.json
```

Add `--guides <dir>` (with a `guides-allowlist.txt`) to retain allowlisted converted Markdown decks
and HTML articles in the same bundle, or use `--guides` without `--samples` for a guide-only bundle
(`--layout` requires `--samples`). The command prints `<preparation-dir>/<context-digest>`. The reusable operation is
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

`luciad-import-reachability/2` extends the import-based `/1` profile with literal reflective
dependencies; both replace the original folder-based `luciad-launch-index/1` profile. An inspected launch entry such as `<sample main="samples.encoder.geojson.Main"/>`
identifies `src/samples/encoder/geojson/Main.java`. Each retained launch package/root keeps its
application identity; multiple indexed entry classes in that root are seeds of the same application.
From those seeds, preparation follows non-static `samples.*` imports transitively. Wildcards cover
an exact package, nested-type imports reach their retained outer source, and implicit same-package
references include peer files. A source reached by one application is `APPLICATION`, by multiple
applications is `SHARED`, and by none is `UNASSIGNED`. Folder names such as `common` confer no status.
Nested packages require reachable imports; being under an application folder alone is insufficient.

Cycles terminate through visited-source/package sets. At most 100,000 explicit dependency edges,
1,000,000 traversal steps and 100,000 direct shared-source references are allowed. Expanded launch
selections use the traversal and snapshot size limits. Budget exhaustion
rejects with `GROUPING_EDGE_LIMIT` or `GROUPING_WORK_LIMIT` instead of emitting partial membership.
Invalid/partially parsed sources and duplicate package/file type identities do not enter the graph.
Seeds and imported type names must match locally declared type records, including nested types; a
matching filename alone cannot establish a launch class or a nested member.
Missing main sources, unusable seeds, unresolved sample imports and ambiguous source types remain
explicit issues. Shared-source hints record structural dependencies. In
`luciad-configuration-reachability/4`, the first usable indexed launch source in each root
retains that application's complete reachable shared-source set, including configuration and
classes reached through it. `analysis-status` reads that set for the root. It follows retained
shared links transitively in earlier indexed bundles. Reprepare those bundles to track changes
to configuration dependencies that the earlier profiles omitted.

Literal `Class.forName("samples.pkg.Type")` and `java.lang.Class.forName` calls add source
edges, including the three-argument form, binary nested names (`Outer$Inner`) and object-array
names (`[Lsamples.pkg.Type;`). AST inspection excludes comments, plain strings and unrelated
receivers. Targets must match retained local declarations; no classes are loaded or executed.
Computed names, unsupported overloads and missing targets yield `UNRESOLVED_SAMPLE_REFLECTION`
with source/line and reason. At most 10,000 recognized references are retained per file; these
references and their edges share the existing grouping budgets.

Unqualified `Class` calls use syntax-based lexical binding checks for declarations, parameters,
local statements, named/anonymous/enum/record fields, try resources, common Java 21 pattern
branches/guards and switch entries. Known competing imports or same-package/wildcard Class
bindings suppress those receivers. An explicit `java.lang.Class` import wins over package/wildcard
bindings; qualified calls check the `java` root binding. These checks do not provide full inherited
or classpath-based Java binding/flow resolution. Only actual top-level/member declarations enter
an exact binary-name index, including additional top-level types in another-named source file;
colliding binary names remain ambiguous. Local/anonymous compiler-generated class names are not
guessed. Both per-file declared types and recognized references are limited to 10,000.

Static-only imports, fully-qualified-only ordinary type usages, extra top-level types in ordinary
import resolution, computed/other reflection APIs, configured plugins and resource loading
may require explicit layout overrides or later analysis. XML still matches only the inspected bounded launch-entry form; no XML entities, DTDs or
external resources are resolved. Source/application IDs remain stable; the new profile/recipe and
changed membership produce new context digests. Reprepare before analyzing; stale analysis bound to
an older context cannot be reused. Existing context/1 bundles remain readable, with no format migration.

For this enclosing `samples` root, retained source paths include `src/`, while `recordIds` use
the canonical paths relative to `samples/src`, matching the existing documented example ingest
root. A snapshot rooted directly at `samples/src` uses its paths unchanged, has no launch-index
grouping, and needs explicit roots for membership. No record association claims catalog/API proof.

`explicit-roots/1` accepts this strict JSON override (paths relative to `--samples`):

```json
{"version":"sample-layout/1","roots":["apps/first","apps/second"],"shared":["helpers"]}
```

The new automatic-profile work/edge budgets do not change explicit-override admission; existing
unit, per-unit reference and snapshot bounds still apply.

Nested declared application roots use the longest match; roots and shared directories cannot
overlap. Unmatched sources remain `UNASSIGNED`. Missing roots, parse issues, source/package
mismatches and missing launch sources remain visible in `issues`. With no recognized index or
override the profile is `unassigned/1`; preparation still freezes evidence and reports the
unrecognized layout. A package declaration must agree with its source path suffix; the
default package does not assert package hierarchy. Structural membership and non-static shared
import hints never merge applications or establish exact API identity.

The historical folder-profile smoke (2026-11-02) retained 1,162 units (1,141 Java), found 142 application groups,
665 application members and 181 shared units, and left 316 units unassigned (including launch
metadata). Its 341 issues comprised 46 missing launch sources and 295 unassigned Java sources.
This verifies that profile against this installation, **not complete application coverage**,
guide extraction, semantic correctness, compilation, runtime compatibility of samples, or
held-out evaluation. Tests also use wholly synthetic layouts; no proprietary source is checked in.

The initial import `/1` rerun (2026-11-04) retains the same 1,162 units and 1,141 Java sources.
Across 142 seeded roots, 485 Java sources belong uniquely to applications, 539 are shared and 117
remain unassigned (down from 295). There are 117 distinct application IDs among uniquely owned
Java units; roots whose files are entirely shared are still seeded, not missing. The `application` membership
field alone cannot enumerate such roots. Retained `index.xml` evidence and the main units'
`entryHints` preserve the root/entry association; application IDs can be derived with the existing
`PreparationContext.applicationId(sdk, root)` function. The 21 metadata
units remain unassigned. All 46 missing indexed main sources remain reported. Identical replay
preserved the context digest and manifest bytes/timestamp. See the
[grouping verification](../../_bmad-output/implementation-artifacts/verification/PRE-3-9-IMPORT-GROUPING.md).

The literal-reflection `/2` rerun retains the same sources and example identities, with 485
unique members, 544 shared and **112 unassigned Java files**. Five advanced time-toolbar sources
moved from unassigned to shared through the retained `TimeToolbarFactory` reflective call.
There are 6,507 shared-source hints; 46 missing main sources and one computed reflective name
remain explicit. Deterministic replay passed. See the [reflection verification](../../_bmad-output/implementation-artifacts/verification/PRE-3-9-LITERAL-REFLECTION.md).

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
  `luciad-import-reachability/2`, `no-exact-proof` for the automatic import/reflection profile; explicit
  overrides and unknown layouts retain the original `launch-index/1` recipe component.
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


## Guides beside samples (Story 3.9)

`GuideContextPreparationService.prepare(samples, layout, guides, sdk, out)` runs the unchanged
sample preparation and adds one `GUIDE` unit per allowlisted `.md` or `.html` file (at most
1 MiB each) with `UNASSIGNED` membership and a file descriptor. Sample units, IDs, hashes and
membership are identical to a samples-only bundle; a guide path equal to a sample path rejects
(`GUIDE_PATH_COLLISION`) and output inside either input rejects. The combined profile is
`<sample profile>+converted-guides/1`; the recipe digest frames domain
`context-recipe-combined/1`, the sample recipe digest, then the guide recipe digest. A guide
recipe adds the `html-article/1` component only when an HTML article is retained, so Markdown-only
guide bundles keep their 9.2 identity. A claim can therefore cite guide and sample lines together.
`GuideContextExtractor.sections()` serves HTML articles as well as decks.

## Grounding check (Story 3.9)

`check-analysis --context <bundle> --analysis <digest>.json --catalog <index-root|build-dir>`
(`GroundingCheckService.check`) reads the candidate structurally (its digest must match its file
name and its context digest the bundle), admits the published catalog build read-only through the
normal bundle validation (an index root resolves `active.json`), and writes the sidecar
`<digest>.grounding.json` atomically beside the package. The package, its digest and the bundle are
never changed. A catalog whose SDK version differs from the bundle rejects with
`WRONG_CATALOG:SDK_MISMATCH`; stale context, invalid packages and unavailable catalogs also exit 2
without a report. Regrading replaces only the sidecar; output is deterministic (no timestamps).

```json
{"version":"grounding-report/1","packageDigest":"...","contextDigest":"...","catalogBuildId":"b-...",
 "catalogSdkVersion":"...","recipeDigest":"...","provider":"...","model":"...",
 "claims":[{"id":"...","kind":"APPLICATION","concept":"...","verdict":"GROUNDED","reasons":[],
   "evidence":[{"sourceId":"s-...","path":"...","kind":"GUIDE","membership":"UNASSIGNED","application":null,
     "first":15,"last":16,"verified":true,"section":"Deck > Section","locator":{"unit":"slide","first":2,"last":2},"notes":"none"}],
   "mentions":[{"token":"...","status":"EXACT","recordKey":"com.luciad...","candidates":null}]}],
 "units":[{"unit":"a-...","kind":"APPLICATION","label":"apps/routes","first":null,"last":null,"covered":true,
   "claims":["..."],"memberSourceIds":["s-..."],"sharedSourceIds":["s-..."],"citedSourceIds":["s-..."],"sourcesDigest":"..."}],
 "summary":{"claims":1,"grounded":1,"withheld":0,"incomplete":0,"mentionsByStatus":{...},"claimsByKind":{...}}}
```

Claim kind comes from the instructed concept prefix (`application:`, `concept:`, `component:`,
`interaction:`, `procedure:`, `prerequisite:`, `caveat:`, `uncertainty:`; otherwise `OTHER`).
Rules, applied per claim:

* Every claim, mention and association reference must read as retained evidence with at least one
  nonblank line, and every association target must exist; otherwise `INVENTED_LOCATION`.
* A mention's identifier (last name segment; a constructor by its type) must occur as a whole word
  in its cited lines, and so must the simple name of the owner it names (before `#`, or before the
  last `.` when that segment starts upper case); else the mention is `UNSUPPORTED` and the claim gets
  `UNSUPPORTED_MENTION`. The agent cites the owner's declaration or import line as extra evidence.
* Constructor mentions `new Owner(args)`, `Owner#<init>(args)` and `Owner.<init>(args)` are rewritten
  to the catalog's stored form `Owner#Owner(args)` before resolution.
* Supported mentions resolve through `ExactSymbolResolver` over the catalog: `EXACT` (with
  `recordKey`), `AMBIGUOUS`, `INCOMPLETE` (insufficient signature) or, for unknown names, a
  guide-linker-equivalent fallback: a qualified type name by FQN, a bare type name by simple name
  (one is `EXACT`, several `AMBIGUOUS`), and a bare member name without its owner `AMBIGUOUS` for
  several candidates or `INCOMPLETE` for one. Anything else is `UNRESOLVED`; third-party names stay
  unresolved. The model never selects a record.
* Grouping comes from the bundle: application/component/interaction claims citing application members (Java or retained metadata) of more than
  one application get `MIXED_APPLICATIONS`; an `APPLICATION_MEMBER` target that is not an
  application member of the claim's application, or a `SHARED_IMPORT` target that is not `SHARED`,
  gets `MISATTRIBUTED_APPLICATION`.
* A claim whose evidence or association targets span guide and Java units must cite both kinds in
  its own evidence, else `ONE_SIDED_LINK`.
* Concept/component/interaction claims, claims with a `USES_API_CANDIDATE` association and
  unprefixed claims citing Java are API usage; without mentions they get `USAGE_WITHOUT_MENTION`.

Any of the first four reason groups makes the claim `WITHHELD`; otherwise `USAGE_WITHOUT_MENTION`
makes it `INCOMPLETE`; otherwise it is `GROUNDED`. Ambiguous and unresolved mentions are reported,
not withheld. Guide evidence carries the overlapping section title, the page/slide range of its
cited lines and `notes` (`none`, `some`, `only`) for converted decks, from retained bytes only.
`units` lists each application (claim evidence on a member file or a shared-only launch file) and guide section (claim evidence
overlapping its lines; `GUIDE_SECTION`, with `first`/`last`) that any claim cites, with the GROUNDED
claims citing it, whether it is `covered` (see [Analysis status](#analysis-status-story-39)), its
member, shared and cited source IDs and its `sourcesDigest` fingerprint. Shared and unassigned Java
sources are not units.

The synthetic rubric in [fixtures/contextual/rubric](fixtures/contextual/rubric) (two multi-file
applications sharing one helper, one with a launch-script METADATA member, a converted deck with
notes and an HTML article) lists 10 positive and 8 negative cases with expected verdicts, reasons, mention statuses and guide section/slide
context. `CheckAnalysisCommandTest` prepares it, accepts it, grades it and requires every fact.

## Analysis status (Story 3.9)

`analysis-status --context <bundle> --candidates <dir> --recipe <file> --provider <p> --model <m>
[--format text|json]` (`AnalysisLedger.status`) is read-only. Units are the bundle's applications
(by application ID; members are every APPLICATION-membership unit, Java or METADATA such as launch scripts and `.cfg` files) and guide **sections**: one per `GuideContextExtractor.sections()` entry, keyed
`<guide source ID>#<section record ID>` (the record ID derives from the heading/anchor key, so a
section keeps its unit when lines shift) and listed with its retained line range. For each
`<digest>.json` package in the directory whose `<digest>.grounding.json` names that package and its
context, only the report's `covered` units count:

* an application is covered by a `GROUNDED` `application:` claim that cites every member file.
  If a usable indexed application has only shared files, the claim must cite each of its launch
  files. Those files keep their `SHARED` classification.
* a guide section is covered when `GROUNDED` claims cite lines inside it; other sections of the same
  deck or article stay `MISSING`.

The unit is `COVERED` when its fingerprint, recomputed against the current bundle, recipe bytes
(SHA-256) and provider/model labels all match that package; `STALE` with `SOURCES_CHANGED`,
`RECIPE_CHANGED`, `PROVIDER_CHANGED` or `MODEL_CHANGED` when only mismatching coverage exists; and
`MISSING` otherwise. The fingerprint (domain `analysis-unit-sources/2`) frames the labelled arrays
`members`, `shared` (the application's reachable shared sources) and `cited` (every claim, mention and
association source of the GROUNDED claims citing the unit), each as a count and sorted (source ID,
hash) pairs, with hash `absent` for a source no longer in the bundle. Shared-only applications append
the `launches` array in the same format. Packages without a valid report are counted as `unchecked`.
Older reports can show `SOURCES_CHANGED` when the ledger first includes indirect dependencies.
Run `check-analysis` against the candidate's original frozen bundle to regenerate its report. Reprepare
with `/4` to include the configuration reachability that earlier bundles omit.

JSON output (`analysis-status/1`) lists each unit's `sourceIds`: its members, shared sources and the
sources previously cited by the coverage it was judged against, restricted to the current bundle.
That list is a valid `accept-analysis` selection for reanalysing the unit, including claims that
cite its shared helpers or linked guide.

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
3.9 owns semantic quality, 3.10 publication, and 3.11 orchestration. Its import-grouping prerequisite is verified separately.
