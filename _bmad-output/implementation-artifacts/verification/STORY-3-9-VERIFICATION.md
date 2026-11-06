# Story 3.9 verification: grounded concept and implementation knowledge — 2026-11-07

Branch `story/3-9-grounded-knowledge`. Implementation is complete and verified below; independent
review and owner sign-off are pending. Nothing is published or served: the six MCP tools,
the ratified `context/1`, `analysis-package/1` and `analysis-draft/1` formats and their fixture
known answers are unchanged.

## What was added

- `prepare-context --guides <dir>`: allowlisted converted Markdown decks and HTML articles become
  `GUIDE` units (membership `UNASSIGNED`) in the same bundle as the samples, or in a guide-only
  bundle. Markdown-only guide bundles keep the 9.2 recipe digest; HTML adds `html-article/1`.
- `check-analysis`: grades a saved candidate against its bundle and a published catalog build
  offline and writes `<digest>.grounding.json` (`grounding-report/1`) beside the package.
- `analysis-status`: lists each application and guide section as `COVERED`, `STALE` (with the
  changed input) or `MISSING`, and counts unchecked candidates. It is a pure read. Review loop 1
  (2026-11-07) replaced the first ledger: an application is covered only by a grounded
  `application:` claim citing all its member files; guide units are sections, covered only by
  grounded claims citing lines inside them; the unit fingerprint (`analysis-unit-sources/2`)
  includes members, shared helpers and every source the covering claims cite; and each unit lists a
  reanalysis selection (members, shared, previously cited) that `accept-analysis` accepts.
- Agent instructions: concept kind prefixes, one application per application/component/interaction
  claim, guide section/page/slide/notes context, stricter `apiMentions` rules, and the
  check/status loop.

## Automated checks

From `app/` with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`:

```text
./gradlew --offline :domain:test :ingest-guides:test :cli:test checkDependencyDirection
BUILD SUCCESSFUL
domain 33 tests, ingest-guides 20 tests, cli 162 tests (1 pre-existing skip: IngestArgumentContractTest symlink), 0 failures
```

From the repository root:

```text
uv run --no-project --with jsonschema python tools/contracts/verify_contracts.py   -> 136 checks PASS
python tools/contracts/test_contextual_preparation.py                              -> 5 tests OK
git diff --check                                                                   -> clean
```

### Synthetic rubric

`docs/contracts/fixtures/contextual/rubric/`: two applications (`apps/routes`, `apps/tracks`), one
shared helper, one converted deck (slides and notes) and one HTML article, with a synthetic catalog.
`CheckAnalysisCommandTest` scores grounding facts, not JSON validity: each case's verdict, reasons,
mention statuses, evidence context (section, page/slide, notes) and unit attribution.

| Result | Value |
|---|---|
| Facts scored | 108 of 108 match |
| Positive cases | 9, all `GROUNDED`: two application explanations, component roles, ordered interaction, a guide+sample concept, deck procedure, deck notes caveat, deck prerequisite, HTML article caveat |
| Negative cases | 7: blank location and out-of-range location (`INVENTED_LOCATION`), foreign mention (`UNSUPPORTED_MENTION`), misattributed application, mixed applications, one-sided guide link, all `WITHHELD`; usage without mentions `INCOMPLETE` |
| Mention statuses | `EXACT`, `AMBIGUOUS` (owner-less `bodyEditable`), `UNRESOLVED` (`FooBar`), `INCOMPLETE`, `UNSUPPORTED` all exercised |
| Rejections | wrong catalog SDK, stale context and invalid options exit 2 without a report |
| Determinism | repeated checks produce identical report bytes |

`AnalysisStatusCommandTest` (8 units: 2 applications, 3 deck sections, 3 article sections) covers:
a deck-only package covering only its one cited section with both applications `MISSING`; concept,
component and interaction claims without an application claim leaving the application `MISSING`;
withheld application claims covering nothing; unchecked candidates; `MODEL_CHANGED` and
`RECIPE_CHANGED`; editing the cited shared helper making the application `STALE` while the deck
section stays `COVERED`; editing the cited deck making the application and the cited section
`STALE` while uncited sections stay `MISSING`; editing another application leaving it `COVERED`;
and the listed sources of a missing and of a stale application, used as the `accept-analysis`
selection, accepting a draft whose interaction cites the shared helper (and the deck link), after
which the unit is `COVERED` again. The rerun is byte-identical and writes nothing. `GuidePreparationTest` checks that the combined bundle equals
the sample-only units plus the guide-only units, HTML sections, replay identity and option rules.

## Real slice (LuciadLightspeed 2024.0.07)

Inputs: SDK `D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07`, converted decks
`D:/tmp/guides-converted-9-2` (allowlist `*.md`), published catalog `D:/tmp/luciad-full/luciad-index`
(active build `b-49ec41e2fdb16cafa2925d8aff7ef5d25b84a8bfc48688a132e73e1fc06c848d`, SDK `2024.0`).
Artifacts are in [the slice folder](../analysis/lightspeed-2024.0.07-grounded-slice/).

### Prepare

```powershell
cli prepare-context --samples "<sdk>/samples" --guides D:/tmp/guides-converted-9-2 `
  --out D:/tmp/story39/contexts --sdk-version 2024.0
```

`--sdk-version 2024.0` matches the catalog build's SDK label; the install folder is 2024.0.07.
Bundle `d25356b8f2aa194d1f235562526d637814983d016fe39814fe0b5e4355660313`, profile
`luciad-configuration-reachability/3+converted-guides/1`, 2,261 units: 2,038 Java (992 application,
871 shared, 175 unassigned), 221 metadata, 2 guides (LuciadLightspeed deck 4,019 lines, Lucy deck
1,858 lines); 177 applications.

### Draft and accept

The drafts were written by the current coding agent (Claude Code, `claude-opus-5-5`) from the
frozen bundle bytes only, following `recipe.txt` (the copyable prompt with paths filled in).
Held-out samples were not opened. Eight applications and one deck in three packages:

| Package | Scope | Claims | Selected sources | Candidate digest |
|---|---|---|---|---|
| applications-1 | datamodel, geoid, printing, mapoverview | 17 | 9 | `45365cad…92d7b8` |
| applications-2 | customization/paintrepresentation, style/animated, style/thematic, style/handles | 17 | 12 | `7e435de7…646920` |
| deck | LuciadLightspeed deck pages 58-63, 73, 141-145, linked to thematic, animated, geoid files | 7 | 5 | `b6f815d3…0531da` |

```powershell
cli accept-analysis --context <bundle> --draft draft-<package>.json --sources selection-<package>.json `
  --provider claude-code --model claude-opus-5-5 --recipe recipe.txt --out D:/tmp/story39/candidates
```

All three accepted (exit 0).

### Check

```powershell
cli check-analysis --context <bundle> --analysis <candidates>/<digest>.json --catalog D:/tmp/luciad-full/luciad-index
```

The three checks ran in parallel; each took 226 s, almost all of it opening and validating the
full published build.

| Package | Claims | Grounded | Withheld | Incomplete | EXACT | AMBIGUOUS | UNRESOLVED | INCOMPLETE | UNSUPPORTED |
|---|---|---|---|---|---|---|---|---|---|
| applications-1 | 17 | 17 | 0 | 0 | 45 | 2 | 1 | 0 | 0 |
| applications-2 | 17 | 17 | 0 | 0 | 46 | 0 | 1 | 3 | 0 |
| deck | 7 | 7 | 0 | 0 | 12 | 0 | 1 | 4 | 0 |
| Total | 41 | 41 | 0 | 0 | 103 | 2 | 3 | 7 | 0 |

Claim kinds: 8 application, 8 component, 8 interaction, 6 concept (2 linking the deck and samples),
3 procedure, 5 caveat, 3 uncertainty. Every application has an application explanation, component
roles and an ordered interaction claim. Every deck citation carries its section path and page range;
the notes-only caveat (page 58) is reported with `notes: only`.

Non-exact mentions, checked against the 2024.0.07 Javadoc:

| Mention | Status | Cause |
|---|---|---|
| `TLspViewComponentPrintable#createViewComponent(ILspAWTView)` | UNRESOLVED | Draft error: the parameter is `ILspView`. Correctly not resolved. |
| `ILspView#addModel` (deck page 62) | UNRESOLVED | The deck names a method absent from 2024.0 `ILspView` (`addLayersFor` exists). True finding about the deck. |
| `ALspEditHandle#getStyleTargetProviders(TLspHandleGeometryType)` | UNRESOLVED | Method is declared on superclass `ALspHandle`; the resolver keys members by declaring owner, so inherited members do not resolve. Resolver limit. |
| `ALspViewXYZWorldTransformation#viewPoint2WorldSFCT`, `TLspViewXYZWorldTransformation2D#lookAt` | AMBIGUOUS | Overloaded; the mention has no parameter list. |
| `TLspPaintRepresentation#getInstance`, `TLspEditController#setHandleLabelStyler`, `ALspComplexStroke#append`, `ILspView#addLayer`, `ILspView#setLayerFactory`, `ILspLayerFactory#canCreateLayers` (twice) | INCOMPLETE | Member without a parameter list. |

Mention-level problems do not withhold a claim; only invented locations, unsupported mentions and
membership violations do. No claim needed withholding in this slice.

### Status

```powershell
cli analysis-status --context <bundle> --candidates D:/tmp/story39/candidates `
  --recipe recipe.txt --provider claude-code --model claude-opus-5-5 [--format json]
```

Review loop 1 changed the report's `units` field, so the three packages were regraded with the
same command (226-228 s each, run in parallel). Every report field except `units` is identical to
the first grading (41/41 grounded, same mention counts); the package files are unchanged.

The bundle has 601 units: 177 applications, 278 LuciadLightspeed deck sections and 146 Lucy deck
sections.

| Run | Result |
|---|---|
| First run | `covered=16 stale=0 missing=585 unchecked=0`: the 8 analyzed applications (each through its application claim citing all member files) and the 8 deck sections the deck package cites (pages 58-63, 73, 141-145); 169 applications, 270 other LuciadLightspeed sections and all 146 Lucy sections `MISSING` |
| Second run | byte-identical output; nothing written; covered units would be skipped |
| `--model other-model` | `covered=0 stale=16 missing=585 unchecked=0`, every covered unit `STALE` with `MODEL_CHANGED` |
| Bundle reprepared with one deck line edited (line 2060, section "Style collector") | `covered=8 stale=8 missing=585 unchecked=0`: the 8 covered deck sections `STALE` with `SOURCES_CHANGED` (the deck is their member file); the 8 applications stay `COVERED` because their covering claims do not cite the deck |

The deck package's two concept claims that link the deck to the geoid, animated and thematic
samples do not cover those applications (no application claim in that package); before review
loop 1 they would have.

Reanalysis lists: for each of the 8 covered applications, the listed `sourceIds` (members, shared
helpers such as `LspDataUtil.java`, `SampleData.java`, `LightspeedSample.java`, `ToolBar.java`) were
used as the `accept-analysis` selection for that application's claims extracted from the
original drafts. All 8 accepted (exit 0), including interaction claims citing shared helpers.

Saved as `status.txt`, `status.json`, `status-other-model.txt` and `status-guide-edited.txt`
(the edited-deck bundle itself is outside the repository). Status runs take about 2 s; text and
JSON are written as UTF-8 because deck titles contain non-ASCII characters.

Replay: rerunning `check-analysis` on the deck package rewrote a byte-identical report
(compared with `cmp`); the package file was not changed.

## Limits and risks

- Opening the full published catalog takes about 3-4 minutes per `check-analysis` run.
- Inherited members resolve `UNRESOLVED` unless the mention names the declaring type.
- Owner-less member names resolve `AMBIGUOUS` (several candidates) or `INCOMPLETE` (one candidate);
  this is a design choice beside `ExactSymbolResolver`'s `UNKNOWN_IN_SCOPE`.
- Claim kind comes from the concept prefix (`application:`, `component:`, …); claims without a
  prefix are `OTHER` and only count as usage claims when they cite Java.
- Application roots whose files are all shared have no application unit and are not listed.
- Guide section units are keyed by guide source ID and section record ID (derived from the heading
  or anchor key), not by line range, so a section keeps its unit when lines shift; renaming a
  heading makes it a new, missing unit. A section whose lines cannot be located in the retained
  bytes (an HTML anchor not found) is listed but can never be covered.
- Editing anything in a deck marks every covered section of that deck stale, since the deck file is
  each section's member; finer, per-section hashing was not required.
- The grounding check verifies locations, name presence, catalog resolution and application
  attribution. It does not judge whether an explanation is correct; that stays with review (3.10).
- The full-SDK run, the Lucy deck and publication remain 3.10/3.11.
