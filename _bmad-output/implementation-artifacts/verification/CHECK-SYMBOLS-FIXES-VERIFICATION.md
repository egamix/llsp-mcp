# check_symbols fixes: verification (2026-12-04)

Branch `codex/check-symbols-fixes`. Test server on port 8773 serving the live index (build
`b-f18b8d9f…`) read-only; the live server on 8766 was not changed.

## Gaps found in the Sonnet + skill runs

Coding runs that followed the skill still guessed names:

1. `check_symbols` returned no package, so agents guessed import lines (`com.luciad.gui.TLcdSWAction`
   instead of `com.luciad.gui.swing.TLcdSWAction`). Every earlier skill run needed 2–3 compiles.
2. Inherited members came back `UNKNOWN_IN_SCOPE` (`TLspCreateController#appendController` is
   declared on `ALspController`). Javadoc lists only declared members.
3. Constructors written `Type#<init>(...)` came back `UNKNOWN_IN_SCOPE`. The catalog stores
   `Type#Type(...)`. The grounding check already rewrote this form; the read tools did not.

## Fixes (read-tools/4 only; read-tools/2 and /3 unchanged)

- Each verdict adds `qualifiedName` (with package) and `inheritedFrom`.
- Inherited lookup: superclass chain, then interfaces, nearest first, at most 64 supertypes.
  Constructors are never inherited. `resolve_symbol` marks such matches `matchedBy: INHERITED`.
- `Owner#<init>(...)`, `Owner.<init>(...)` and `new Owner(...)` resolve as `Owner#Owner(...)`.
  One rule (`ConstructorForm`) now serves both the read tools and the grounding check.
- Grounding keeps exact resolution, so stored explanations do not change. No reingestion.
- The skill tells agents to write imports from `qualifiedName`.

## Real symbol names from all comparison runs

234 distinct names that agents passed to `check_symbols` (all `calls.log` files plus 9 extras),
checked on 8766 (old) and 8773 (fixed):

| Old → fixed | Count |
|---|---|
| EXACT → EXACT | 162 |
| UNKNOWN → EXACT | 21 (7 inherited members, 14 `<init>` constructors) |
| UNKNOWN → UNKNOWN | 25 |
| INCOMPLETE → INCOMPLETE | 25 |
| AMBIGUOUS → AMBIGUOUS | 1 |

Every `EXACT` verdict has a `qualifiedName`. The 25 still unknown are real mistakes: invented
methods (`TLcdUndoManager#canUndo()`, `#addPropertyChangeListener`, checked against the jar with
`javap`), wrong packages (`com.luciad.model.shp.TLcdSHPModelDecoder`, real package
`com.luciad.format.shp`), and types that do not exist (`TLspNavigateController`).

## Sonnet + skill, snapping-and-undo task (TASK-snap)

| Runs | Server | Elapsed (s) | Compile attempts |
|---|---|---|---|
| skill-base-1, -2, skill-ideas-1, -2 (earlier) | 8766 / 8772, old skill | 166, 168, 170, 150 | 2, 2, 2, 3 (wrong-package errors) |
| fix-1, fix-2, fix-3 | 8773, updated skill | 138, 135, 145 | 1, 1, 1 |

All three new programs compile again from their folders (`javac` exit 0, rechecked). Runtime is
not tested: the bundled development licence expired. Sample size is small (3 vs 4 runs).

## Remaining gaps (2026-12-04)

Measured against the 2024.0.07 jars by reflection (`api-catalogue-vs-jars/H.java`, 7,425 of 7,432
types loaded). Names and signatures match the jars; the gaps are in types and in how answers read.

1. **Hidden superclasses drop interfaces.** 138 types miss 249 supertype links. Example:
   `TLspPointToPointSnapper` is an `ILspSnapper` through the package-private `ALspPointSnapper`;
   the graph only has `ILspSnapperProvider`. "What implements ILspSnapper" misses it. The members
   themselves are fine: Javadoc copies them (`TLspPointToPointSnapper#snap(...)` is EXACT).
2. **JDK parents are not in the catalogue.** 593 SDK types extend a JDK class (310 enums, 46
   `JPanel`, 40 `EventObject`, ...). Members they inherit from it come back UNKNOWN:
   `ILspView.ViewType#name()`, `TLcdSWAction#addPropertyChangeListener(PropertyChangeListener)`.
3. **No modifiers in answers.** abstract, static, final and protected appear only in the
   signature text of `get_record`. Nothing answers "which methods must I implement when I extend
   ALspCreateControllerModel", and there is no tool that lists a type's members.
4. **Wrong parameter types read as "no symbol with this name".** Sonnet concluded
   `TLcdUndoManager#addChangeListener` does not exist after passing `PropertyChangeListener`.
5. **Single-overload method without parameters is INCOMPLETE** (24 of 25 incomplete verdicts).
6. **Sample-only classes** (`ControllerFactory`) read as plain UNKNOWN, not "sample code".

## Status of the remaining gaps (2026-12-04, commit e8ce4fe)

Fixed under read-tools/4 (gaps 2–6): modifiers, `toImplement`, JDK-inherited members, single
overload without parameters, wrong-parameter overload lists, sample-class answers. `toImplement`
matches the jars for 1,525 of 1,532 abstract types and interfaces that load (`B.java` reflection);
the other 7 differ only in generic parameter names. Full test suite passes.

Open: gap 1 (interfaces behind hidden superclasses). Plan: in `RelationshipsStage`, read the type
page's "all implemented interfaces" / "all superinterfaces" blocks, and after all pages add
IMPLEMENTS / EXTENDS_INTERFACE edges only for interfaces not reachable through declared edges.
Needs an index rebuild (vectors are cached, so no re-embedding). Sonnet reruns not done yet.

## Gap 1 fix: interfaces behind hidden superclasses (2026-12-04)

- The Javadoc extractor now reads each type page's "All Implemented Interfaces" / "All Superinterfaces"
  list (`ExtractedType.allInterfaces`).
- After all pages, `RelationshipsStage` adds an `IMPLEMENTS` (class) or `EXTENDS_INTERFACE` (interface)
  edge for each listed interface the declared edges do not reach. It then drops each added edge that
  another path already covers, so subclasses and sub-interfaces get no redundant links.

Checked by running only the catalog and relationship stages on the 2024.0.07 Javadoc into a scratch
folder, then `H.java` against the jars:

| | Live build `b-f18b8d9f…` | With the fix |
|---|---|---|
| Types missing supertype links | 138 | 3 |
| Missing links | 249 | 9 |
| `IMPLEMENTS` edges | 2,869 | 2,971 |
| `EXTENDS_INTERFACE` edges | 756 | 765 |
| `IMPLEMENTED_BY ILspSnapper` | — | `TLspPointToPointSnapper` |

Stage failures are unchanged (31,158, none build-invalidating). Full test suite passes (523 tests).

Still open:

- The 3 remaining types (`TLcyAPP6AAddOn`, `TLcyMS2525bAddOn`, `TLcyPIMGXYLayer`) name a public
  `com.luciad.internal` superclass in their header. The page's inheritance tree has the documented chain.
- The live index is not rebuilt yet; the server still serves the old graph.
- Found in passing, then fixed (next section): the type-level "Since" and "See Also" reader took only
  the first notes list on the page.

## Type "Since" / "See Also" fix (2026-12-04)

On 4,112 of 7,432 type pages the first notes list is the interface list, and "Since" / "See Also" sit in a
second list below the description. The extractor read only the first list, so those notes were lost.
It now reads every notes list in the type description.

Extractor output on the 2024.0.07 Javadoc compared with the pages themselves:

| | Pages | Extractor after fix | Live graph `b-f18b8d9f…` |
|---|---|---|---|
| Types with "Since" | 4,402 | 4,402 | — |
| Types with "See Also" | 2,943 | 2,932 | 387 (with `SEE_ALSO` evidence) |
| Type "See Also" links | 3,897 | 3,896 | 509 |

About 1,800 of the recovered links are "Serialized Form" boilerplate; about 1,400 point to SDK classes or
members (for example `ILcdAerodrome` → `ILcdAerodromeFeature`). Full test suite passes (523 tests). The
live index is not rebuilt.

Follow-up (owner request): "Since" is now left out of keyword search and search excerpts, as it already
was for embeddings, so the ~4,000 recovered Since values do not make the word "since" or a version number
match records. `get_record` still returns it.
