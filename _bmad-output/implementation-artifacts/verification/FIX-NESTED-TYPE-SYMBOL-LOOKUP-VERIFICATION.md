# Verification: nested-type and qualified-parameter symbol lookup

Date: 2026-10-29. Branch `fix/nested-type-symbol-lookup`. Spec: `../spec-fix-nested-type-symbol-lookup.md`.

## Automated

- `./app/gradlew -p app :retrieval:test`: 14 tests, 0 failures.
- `./app/gradlew -p app check`: passed.
- Run against the unfixed `ExactSymbolResolver`:
  - `nestedTypesAndQualifiedParametersResolveAsJavaSourceWritesThem` fails with `Outer.Builder ==> expected: <EXACT> but was: <UNKNOWN_IN_SCOPE>`.
  - `sameNameMethodAndConstructorSharePublicAliasButKeepCanonicalIdentity` throws `StringIndexOutOfBoundsException: Range [16, 14)`.

## Live build

Corpus: LuciadLightspeed 2024.0.07 Javadoc and samples from the training install.
Build `b-df76eff3ce8e4c10a62038471010d15e0ae06ce5920e03182a33e3efaff19c29`, 118,870 API records.
Calls were made over MCP HTTP at `http://127.0.0.1:8766/mcp` with `check_symbols`.

| Input | Before | After |
|---|---|---|
| `TLspIconStyle.Builder#icon(ILcdIcon)` | UNKNOWN_IN_SCOPE | EXACT |
| `TLspIconStyle.Builder#scalingMode(TLspIconStyle.ScalingMode)` | UNKNOWN_IN_SCOPE | EXACT |
| `TLspIconStyle.Builder#worldSize(double)` | UNKNOWN_IN_SCOPE | EXACT |
| `TLspIconStyle.Builder#build()` | UNKNOWN_IN_SCOPE | EXACT |
| `TLspIconStyle.ScalingMode#WORLD_SCALING` | UNKNOWN_IN_SCOPE | EXACT |
| `TLspIconStyle.Builder` | UNKNOWN_IN_SCOPE | EXACT |
| `TLspIconStyle$Builder` | UNKNOWN_IN_SCOPE | EXACT |
| `TLspIconStyle.ScalingMode` | UNKNOWN_IN_SCOPE | EXACT |
| `TLspIconStyle$ScalingMode#WORLD_SCALING` | UNKNOWN_IN_SCOPE | EXACT |
| `com.luciad.view.lightspeed.style.TLspIconStyle$Builder#worldSize(double)` | UNKNOWN_IN_SCOPE | EXACT |
| `com.luciad.view.lightspeed.style.TLspIconStyle.Builder#icon(com.luciad.gui.ILcdIcon)` | UNKNOWN_IN_SCOPE | EXACT |
| `com.luciad.view.lightspeed.style.TLspIconStyle.Builder#scalingMode(com.luciad.view.lightspeed.style.TLspIconStyle.ScalingMode)` | UNKNOWN_IN_SCOPE | EXACT |
| `Builder` | not run | AMBIGUOUS (50 candidates, page cap) |
| `ScalingMode` | not run | AMBIGUOUS (5 candidates) |
| `TLspIconStyle.Builder#worldSize(int)` | not run | UNKNOWN_IN_SCOPE |
| `TLspMadeUpLayer` | UNKNOWN_IN_SCOPE | UNKNOWN_IN_SCOPE |

`resolve_symbol` for `TLspIconStyle.Builder#worldSize(double)` returns EXACT, `matchedBy` ALIAS, citing
`com/luciad/view/lightspeed/style/TLspIconStyle.Builder.html#worldSize(double)`.

The "Before" column was recorded earlier the same day on the same build, before the fix.
