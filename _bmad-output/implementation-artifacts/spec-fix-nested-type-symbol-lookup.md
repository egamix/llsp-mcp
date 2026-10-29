---
title: 'Fix: match nested types and qualified parameter types in symbol lookup'
type: 'bugfix'
created: '2026-10-29'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Against the live LuciadLightspeed 2024.0 build, `check_symbols` and `resolve_symbol` return UNKNOWN_IN_SCOPE for nested types written the way Java code writes them: `TLspIconStyle.Builder`, `TLspIconStyle.ScalingMode`, `TLspIconStyle.Builder#worldSize(double)`, and the `$` binary form `TLspIconStyle$Builder#...`. Only the fully qualified owner (`com.luciad.view.lightspeed.style.TLspIconStyle.Builder#worldSize(double)`) matches. Fully qualified parameter types also fail: `...Builder#icon(com.luciad.gui.ILcdIcon)` is UNKNOWN while `...Builder#icon(ILcdIcon)` is EXACT. Agents get a false "does not exist" for real APIs.

**Approach:** Short nested names (`Outer.Inner`, `Outer$Inner`) and fully qualified parameter types resolve the same as the forms that work today. A short name that matches several types is still reported as AMBIGUOUS. Work on its own branch off master, with tests.

</frozen-after-approval>

## Implementation Notes

Cause, in `app/retrieval/src/main/java/com/luciadmcp/knowledge/retrieval/ExactSymbolResolver.java` `alias`:
- Type aliases required a dot-free query equal to `simpleName`, so `Outer.Inner` never matched.
- Member owner prefixes were only the qualified owner and its last segment (`Builder`), never `TLspIconStyle.Builder`.
- Query parameters were compared unsimplified against `simpleParameters(stored)`, so a qualified query parameter could not match a stored short one (real Javadoc keys store `ILcdIcon`, `TLspIconStyle.ScalingMode`).
- `$` was never treated as a nesting separator.

One resolver serves `resolve_symbol`, `check_symbols`, the `get_relationships` seed and the exact step of `search_knowledge` (`ReadTools`, `CitedRetrieval`), so the fix is local to `alias` and `simpleNameOf`.

Decisions:
- The type's name inside its package comes from the record's Javadoc page path (`com/luciad/.../TLspIconStyle.Builder.html` → package `com.luciad...style`). If `typeFqn` does not start with that package, fall back to the last segment (previous behavior). Every dotted suffix at a type boundary is an alias (`Builder`, `TLspIconStyle.Builder`), as Java imports allow.
- `$` in the query becomes `.` for alias matching only; canonical lookup is unchanged.
- Parameters match per position: equal, or one ends with `.` plus the other (more or less qualified at a segment boundary). `alpha.X` never matches `beta.X`, so qualified queries cannot turn an exact overload ambiguous.
- Canonical identity, case sensitivity, `SymbolCoordinate`, persistence and contracts are unchanged.

Files changed: `ExactSymbolResolver.java` (`alias`, new `aliasForm`, `ownerNames`, `sameParameters`; removed the now-unused `simpleParameters`), `ExactSymbolResolverTest.java` (new `nestedTypesAndQualifiedParametersResolveAsJavaSourceWritesThem`).

Surprises:
- A stored short parameter (`Icon`) cannot rule out any package, so `icon(r.Icon)` and `icon(q.Icon)` both match it. This is the limit of what Javadoc keys record, not a regression: before, every qualified form failed.
- The old parameter branch took `member.substring(open)` after rebuilding `member` from `simpleName`, so `open` pointed into the original key. For keys like `alpha.Collision#method:Collision(int)` the offset was wrong. The new code slices from `name.length()` instead.
- `SymbolCoordinate.from` derives the package as "owner up to the last dot", which is wrong for nested types (`com.luciad...style.TLspIconStyle`). Left alone: it is identity contract territory and does not affect matching.

Verification:
- `:retrieval:test`: 14 tests pass. The new test fails on the old resolver (`Outer.Builder ==> expected: <EXACT> but was: <UNKNOWN_IN_SCOPE>`).
- `./app/gradlew -p app check` passes.
- Live 2024.0 build: every form reported as failing is now EXACT with the correct citation (`TLspIconStyle.Builder.html#worldSize(double)`). `Builder` (50 candidates) and `ScalingMode` (5) stay AMBIGUOUS. `TLspIconStyle.Builder#worldSize(int)` and `TLspMadeUpLayer` stay UNKNOWN_IN_SCOPE.

## Review Triage Log

One blind review pass, 11 findings.

- medium, patch: `sameParameters` let an empty stored list match `(x.)` and `(.)`, and `(.double)` or `(x..double)` match `double`. Fixed with a well-formed-qualifier check (`qualifies`). Tests cover zero-argument, leading-dot, double-dot and digit-start qualifiers.
- medium, patch: the old `member.substring(open)` crash on `method:`-prefixed keys had no test. Added `Collision.Collision(String)` (EXACT, `method-string`) and `Collision.Collision(long)` (UNKNOWN_IN_SCOPE). On the old resolver the test throws `StringIndexOutOfBoundsException: Range [16, 14)`.
- medium, defer (owner decision 2026-10-29: accept and document): a qualified parameter with the wrong package is EXACT against a stored short type. Stored keys carry no parameter packages. Documented in `tools.md` and added to `deferred-work.md`.
- low, patch: missing test cases. Added `p.Builder` and `p.Builder#size(double)` as UNKNOWN, `includeAliases=false` on `Outer$Builder`, `matchedBy` and locator checks, and varargs and array parameters.
- low, patch: accepted forms were not documented. Updated `tools.md`. The frozen 4.1 spec and the contracts README still hold ("aliases never establish identity" is unchanged).
- low, patch: the live verification was prose only. Saved it to `verification/FIX-NESTED-TYPE-SYMBOL-LOOKUP-VERIFICATION.md`.
- defer: `SymbolCoordinate.from` package derivation for nested types. Added to `deferred-work.md`; it touches `symbol:1:` wire identity.
- low, rejected: `$` is rewritten across the whole query. No stored key in the 2024.0 build contains `$` (0 of 118,870), and a `$` member separator still resolves to the same symbol.
- false: `ownerNames` path parsing differs from `TypeName.fromRelativePath`. `CanonicalSymbolMinter` normalizes stored paths, so leading-slash, backslash and doubled-slash paths do not reach the resolver.
- false: spec status and commit not done. The finalize and commit steps had not run yet when the review ran.
- low, rejected: more allocations per candidate. They only matter on the full-scan fallback, which runs when the by-name lookup is unavailable.
