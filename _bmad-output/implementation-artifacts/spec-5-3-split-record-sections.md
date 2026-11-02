---
title: 'Split API type records into sections so get_record can return large types'
type: 'bugfix'
created: '2026-11-02'
status: 'done'
baseline_commit: '42dd77c20279a88ba33b0a7b575e7f6718c92c75'
route: 'dispatch'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/epic-5-context.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Every API record is stored as one `api` section, so `get_record` with `includeContent` returns `PAYLOAD_TOO_LARGE` for types with long relationship lists (`ILcdCloneable`, 1,811 implementers; `ILcdDataObject`, 1,414), and `sectionIds` cannot narrow it. Separately, `ReadTools.fetch` sizes sections without the response wrapper, which counts content twice, so a record that should page is dropped whole by the final size check in `ReadTools.call`.

**Approach:** At ingest, move the three relationship-list blocks of type records into their own sections, chunked at 200 entries, leaving the rest in `api`. At serve time, make the `fetch` fit check use the same wrapped measure as the final check, so the final check never discards a record that fetch admitted.

## Boundaries & Constraints

**Always:** Keep all source text and links (source-faithful, 2.9/2.11): every list entry and link appears in exactly one section, in source order. Record IDs stay unchanged. `api` stays the first section and holds signature, description, notes, `all implemented interfaces`, since and deprecation. Builds made before this change stay servable unchanged.

**Never:** No contract/schema change. No dropping, truncating or summarising of list content. No change to member records, narrative records or example records. Do not make `ingest-javadoc` depend on the `mcp` module's wire format.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Small type | type with ≤200 implementers | sections `api`, `implementing-classes` | N/A |
| Huge list | 1,811 implementers | `implementing-classes`, `implementing-classes-2` … `-10`, 200 entries each, last 11 | N/A |
| Unlinked/generic entries | text `ILfnProgressCallback<R>, ILfnReadCallback`, or names without links | entries split on top-level `, ` (ignoring commas inside `<…>`); each link goes with the entry it starts | if links cannot be matched to entries in order, keep the whole list in one unchunked section |
| No lists | type without these blocks, or any member record | single `api` section as today | N/A |
| Default fetch of huge type | `get_record` ILcdDataObject, includeContent | FOUND; fills pages up to the budget, `sectionContinuation` for the rest | N/A |
| One section over budget | client `responseBytes` too small for one section | that record `PAYLOAD_TOO_LARGE` "One section exceeds response budget"; other records unaffected | existing verdict |
| Multi-record call | several large records in one call | each record admitted only if it fits with the records before it; later ones page or verdict | final check in `call` never needs to replace a record |

</frozen-after-approval>

## Code Map

- `app/ingest-javadoc/.../JavadocDocumentationAssembler.java:15-40` -- `assemble` builds `List.of(new Section("api",...))`; split here for type records (`symbol.memberIndex()<0`) only. `assembleNarrative` untouched.
- Block labels (exact, lower case, kind PARAGRAPH) from live 2024.0 index: `all known implementing classes` (max 1,811 links), `direct known subclasses` (305), `all known subinterfaces` (200). 1,265 of 1,283 have text equal to `", ".join(link labels)`; 18 contain generics or unlinked names.
- `app/mcp/.../ReadTools.java:117-157` -- `fetch`; fit check at :135 uses `Wire.bytes(sections) > bytes-20000`. `ReadTools.java:65-71` final check uses `wrappedBytes` (:85), which serialises the result twice (text + structuredContent).
- `app/cli/src/test/.../ReadToolsBoundaryTest.java:43` -- existing huge-record test; keep passing.
- `app/cli/.../CatalogStage.java` -- calls `assemble`; `CoverageAccounting.sections` counts sections per record, no fixed expectation.
- `tools/contracts/audit_ingestion.py` -- decodes any section id; only its tests build `"api"` fixtures. No change expected.
- `plugins/luciad/skills/luciad-sdk/references/tools.md:61-75` -- get_record docs; add the new section ids.

## Tasks & Acceptance

**Execution:**
- [x] `app/ingest-javadoc/.../JavadocDocumentationAssembler.java` -- for type records, pull the three list blocks out of `api` into sections `subclasses`, `subinterfaces`, `implementing-classes` (in that order, after `api`), chunked per the matrix; titles like `All known implementing classes (201–400 of 1,811)`; section locator = the record locator.
- [x] `app/ingest-javadoc/src/test/.../JavadocDocumentationAssemblerTest.java` (new) -- cover every matrix ingest row, plus: concatenating all chunk entries reproduces the original text, and links are preserved in order.
- [x] `app/mcp/.../ReadTools.java` -- in `fetch`, admit a section only if the running response (records so far + this record) still fits under `wrappedBytes` with the same allowance `call` uses.
- [x] `app/cli/src/test/.../ReadToolsBoundaryTest.java` (or a sibling test) -- a record whose sections fit unwrapped but not wrapped now pages with a continuation instead of becoming `PAYLOAD_TOO_LARGE`; a multi-record call never trips the final check.
- [x] `plugins/luciad/skills/luciad-sdk/references/tools.md` -- list the new section ids and say to fetch `api` alone for large types.

**Acceptance Criteria:**
- Given a fresh 2024.0 ingest, when `get_record` with `includeContent` is called for `ILcdDataObject` and `ILcdCloneable`, then each is `FOUND` and all of its sections can be read by following continuations.
- Given the same records, when `sectionIds:["api"]` is requested, then only the `api` section is returned and its wrapped size is under 64 KiB.
- Given any record in the fresh build, when it is fetched with defaults, then no record is `PAYLOAD_TOO_LARGE`.

## Design Notes

Chunking by entry count (not bytes) keeps ingest independent of the wire format; 200 entries is about 45 KB stored and well under the default budget. Keeping the source order (`subclasses`, `subinterfaces`, `implementing-classes`) matches the Javadoc page.

## Verification

**Commands:**
- `./app/gradlew -p app test` (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`) -- expected: all green.
- `cli ingest` → `publish-staged` → `activate` into `D:/tmp/luciad-test` -- expected: the build validates and is served.
- A get_record probe over the 20 largest records -- expected: all FOUND, continuations complete.

## Review Triage Log

| # | Finding | Verdict | Route | Evidence |
|---|---------|---------|-------|----------|
| 1 | `fetch` reserves every unfetched ID as the longest verdict plus a full cursor, but the `get_record` admission floor in `call` sizes a 25-char verdict and no cursor; with many IDs and a tight `responseBytes` the first records get a permanent `PAYLOAD_TOO_LARGE` "One section exceeds response budget" | medium | patch | Confirmed at `ReadTools.java:52-53` (floor) against the new `base` in `fetch`; the gap grows by about 94 bytes per ID plus the ID length; the request schema caps recordIds at 50, so the reachable worst case is 50 long IDs near the floor. The fix (8c96208) makes the floor use the fetch reservation. |
| 2 | Re-ingesting unchanged inputs gives the same `buildId`, so an existing published bundle keeps its single `api` sections | medium | defer | Pre-existing: the build ID is derived from profile, RECIPE, runtime fingerprint, SDK and input bytes (`BuildContext.forInputs`), not from the ingest code, and `BundleRepository.publish` keeps an existing bundle. Every earlier ingest change had the same trap. Bumping RECIPE would reject old builds, which the spec forbids. |
| 3 | Live probe: in a batch of the 20 largest records, a later record came back `PAYLOAD_TOO_LARGE` "Response budget taken by earlier records" because earlier records left less room than its empty FOUND entry | medium | patch | Found during verification, not by the review layer. Fixed in 465a3a3: `fetch` looks records up first and reserves each unfetched one as the larger of its verdict and its empty continuing FOUND entry. Probe re-run: 0 failures. |
