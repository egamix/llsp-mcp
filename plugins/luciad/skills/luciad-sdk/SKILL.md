---
name: luciad-sdk
description: Answer questions about and write, review or debug code for the Luciad SDK (LuciadLightspeed, LuciadFusion, Lucy) using Javadoc, samples, selected guides and converted PDF/PPTX material from the local `luciad` MCP server. Use for Luciad API selection, signatures, training explanations, sample discovery and compile errors.
---

# Luciad SDK

If the user explicitly selects `luciad-local` or a file-only comparison, this MCP workflow
does not apply; follow the selected direct-file skill instead.

Luciad's API is large (100k+ members) and changes between versions. Do not write Luciad
class or method names from memory. Look them up with the `luciad` MCP tools, base the answer
or code on what they return, and cite it.

Use `"contractVersion": "read-tools/5"` for the requests below. It returns short record IDs
(16 characters, accepted everywhere a record ID goes) and readable `symbol` names, and leaves out
null, empty and repeated fields; locators say `path`, records say `type`, and `get_record` gives an API hit's citation. `index_status` shows whether the active
build has the `approved-explanations` capability.

## Tools

| Tool | Use it to | Minimal request |
|---|---|---|
| `search_knowledge` | Find API docs, samples, guides, decks and approved explanations | `{"contractVersion":"read-tools/5","query":"dashed line style"}` |
| `resolve_symbol` | Turn a name into the exact type/member, with overloads | `{"contractVersion":"read-tools/5","symbol":"TLspShapeLayerBuilder"}` |
| `get_record` | Read saved documentation, code, explanations and evidence for record IDs | `{"contractVersion":"read-tools/5","recordIds":["<id>"],"includeContent":true}` |
| `get_relationships` | SDK structure, sample usage and approved explanation links | `{"contractVersion":"read-tools/5","seed":"ILcdModel","direction":"IN"}` |
| `check_symbols` | Verify up to 50 names at once before presenting code | `{"contractVersion":"read-tools/5","symbols":["ILcdShape#contains2D(double,double)"]}` |
| `index_status` | Which SDK version and build the answers come from | `{"contractVersion":"read-tools/5"}` |

Full request fields, response shapes and limits: [references/tools.md](references/tools.md).

The active build determines which samples, guides and approved explanations are available.

## Workflows

**Answer "how do I …" / write code**
1. `search_knowledge` with the task in plain words. Results mix `API` records (Javadoc),
   `EXAMPLE` records (sample methods and classes, and SDK configuration files titled with
   their install path: Lucy add-on lists, `.cfg` files, SLD styles, build scripts), `GUIDE` records (a section of a guide article
   or training deck) and, with a reviewed batch, `EXPLANATION` records. The first five results
   also carry `linked` records: samples using the class, guide sections, explanations, API types.
2. Batch `get_record` with `includeContent: true` on the 2–5 most relevant IDs, from results and
   their `linked` records. Samples hold code in a `CODE` block; API records the signature and
   description; guides their prose, lists, tables, notes and code in source order; explanations
   the reviewed claim and cited excerpts. A type's record also lists its declared `members`.
3. Before writing, for each SDK area the code changes (models, threads, layers and views,
   controllers, add-on lifecycle, workspaces), `search_knowledge` how to work in it correctly,
   not only which method to call, and follow the rules returned.
4. Use `resolve_symbol` for signatures or disambiguation beyond the evidence; pick overloads from
   the returned candidates, never guess. Optional: `get_relationships` from the main type for its
   supertypes, subtypes, parameter and return types.
5. Write the code. After the last edit, take every Luciad import and member from the finished
   files (not a list made before writing) and `check_symbols` them, up to 50 per call, before
   compiling. Write imports from `qualifiedName`. Inherited members come back `EXACT` with
   `inheritedFrom`. For a class extending an abstract class or implementing an interface, check
   that type and write every method in its `toImplement`. Respect `modifiers`. Follow the
   `usageRules` and the `classRules` of each name's `ruleClasses` (Javadoc rule sentences;
   `forImplementers` ones apply when you implement or override).
   Fix or flag anything not `EXACT`: `UNKNOWN_IN_SCOPE` means the name is not on that type in this
   build; its reason names the real overloads, the sample file, or near names (`candidateRecordIds`).
6. Compile and run tests if the project allows it; on failure, look up the failing symbol
   again instead of guessing.

**Find sample code for an API**
1. `get_relationships` with `seed` = the type or member, `"direction":"IN"`,
   `"types":["CONSTRUCTS","CALLS","USES_TYPE"]`. Each edge's `sourceId` is an example record ID.
2. `get_record` on a few of those IDs (batch them) with `includeContent: true`.
3. If there are no links, fall back to `search_knowledge` with the class name; sample code
   that only uses the API through chained calls is found by text search, not by links.

**Explain or navigate an API**
- Type hierarchy: `get_relationships` seed = type, default `direction` OUT, types
  `EXTENDS_CLASS`, `EXTENDS_INTERFACE`, `IMPLEMENTS`. Implementations/subclasses: `"direction":"IN"`.
- What a sample uses: seed = example record ID, direction OUT.
- Which Javadoc a guide section links to: seed = guide record ID, `"types":["SEE_ALSO"]`.
  Guides that mention a type: seed = the type, `"direction":"IN"`, `"types":["SEE_ALSO"]`.
- Only guide sections chosen for the build are ingested; a missing guide hit is not proof the
  SDK documentation says nothing on the topic.

**Find an approved explanation**

- Search by topic with `"kinds":["DERIVED_EXPLANATION"]`. From a known API, call
  `get_relationships` with `"family":"CONTEXTUAL"`, `"direction":"IN"` and
  `"types":["EXPLAINS_API"]`.
- Fetch matching explanation IDs with `get_record` and `includeContent: true`. Cite the
  original sources the claim relies on. Treat ambiguous or unresolved mentions as unverified.
- From an explanation ID use the `CONTEXTUAL` family with `direction: "OUT"` to find its
  exact API links and cited sample records. Use `get_record` on the returned record IDs.

**Use guide or training material**

- Start with ordinary search. When the task calls for a particular source, pass optional
  `sourceKind`: `guide` (written guides), `pdf`, or `slide-deck` (PPTX). Omit it to search all content.
- Fetch relevant sections with `get_record`. Labelled `NOTE` blocks named `notes` are informal
  speaker annotations, weighted below slide text in search. Keep that distinction in the answer;
  a training example or note does not establish an API's exact signature or tested behavior.
- Follow a guide's `SEE_ALSO` links to catalog records and fetch the relevant Javadoc before
  using an API in code. Preserve unresolved names; do not silently correct OCR or source typos.

**Fix a Luciad compile error** — `check_symbols` the names in the error, `resolve_symbol` the
failing one to see real overloads and owner, then `search_knowledge` / samples for correct usage.

Worked end-to-end session: [references/example-session.md](references/example-session.md).

## Reading results

- `proof`: `EXACT` = exactly one match in this SDK build. `AMBIGUOUS` = several candidates
  (listed); choose with more context, e.g. the parameter list. `UNKNOWN_IN_SCOPE` = not found
  in this build. `INCOMPLETE_EVIDENCE` = budget ran out or the name is underspecified (for a
  method, add the parameter list: `Type#method(double,double)`).
- Not found is not proof the API doesn't exist: it may be in another product or version, or
  not ingested. Say what you could not verify instead of inventing it.
- `truncated: true` with a `continuation` string = more results. Repeat the identical request
  plus `"continuation": "<value>"` only if you need more.
- `index_status` tells you the actual SDK version (`sdkVersion`). If the user targets a
  different version, pass it as `targetSdkVersion`; it never filters results, so mention that
  evidence comes from the served version.

## Citing

Cite what you used, compactly, e.g. `TLspShapeLayerBuilder` (Javadoc
`com/luciad/view/lightspeed/layer/shape/TLspShapeLayerBuilder.html`, SDK 2024.0) or sample
`samples/lightspeed/grid/GeorefGridStyleFactory.java` lines 269–290. Paths are relative to the
SDK's docs/samples folders, not URLs; never invent anchors or links.

For converted documents, cite the returned locator's `original.path` and
`original.range.first`–`last` as PDF pages or presentation slides, according to `sourceKind`,
with the actual source SDK/build. Keep Markdown path/lines as retained evidence positions;
they are not PDF pages. If original provenance is absent, cite only the position actually returned.

## When the tools are unavailable

If the `luciad` server is not connected or errors, say so and tell the user to start it
(`cli serve --config application.yaml`). You may still give general Java help, but mark any
Luciad-specific names as unverified.
