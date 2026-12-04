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

Use `"contractVersion": "read-tools/4"` for the requests below. If the server advertises only
`read-tools/3`, use that version; if only `read-tools/2`, use it for SDK documentation, sample and
guide lookups. Check
`index_status` for the active build's `approved-explanations` capability.

## Tools

| Tool | Use it to | Minimal request |
|---|---|---|
| `search_knowledge` | Find API docs, samples, guides, decks and approved explanations | `{"contractVersion":"read-tools/4","query":"dashed line style"}` |
| `resolve_symbol` | Turn a name into the exact type/member, with overloads | `{"contractVersion":"read-tools/4","symbol":"TLspShapeLayerBuilder"}` |
| `get_record` | Read saved documentation, code, explanations and evidence for record IDs | `{"contractVersion":"read-tools/4","recordIds":["<id>"],"includeContent":true}` |
| `get_relationships` | SDK structure, sample usage and approved explanation links | `{"contractVersion":"read-tools/4","seed":"ILcdModel","direction":"IN"}` |
| `check_symbols` | Verify up to 50 names at once before presenting code | `{"contractVersion":"read-tools/4","symbols":["ILcdShape#contains2D(double,double)"]}` |
| `index_status` | Which SDK version and build the answers come from | `{"contractVersion":"read-tools/4"}` |

Full request fields, response shapes and limits: [references/tools.md](references/tools.md).

The active build determines which samples, guides and approved explanations are available.

## Workflows

**Answer "how do I …" / write code**
1. `search_knowledge` with the task in plain words. Results mix `API` records (Javadoc),
   `EXAMPLE` records (shipped sample methods and classes) and `GUIDE` records (one section of a
   selected SDK guide article or converted training deck), plus `EXPLANATION` records when the
   active build includes a reviewed batch.
   The first five results also carry `linked` records: samples that use the class, guide sections,
   explanations, or the API types a sample uses.
2. Batch `get_record` with `includeContent: true` on the 2–5 most relevant IDs, from results and their `linked` records. Sample records
   contain real code in a `CODE` block; API records contain the signature and description;
   guide records contain the section's prose, lists, tables, notes and code in source order.
   Explanation records include the reviewed claim, mention status and cited source excerpts.
3. Use `resolve_symbol` when you need signature discovery or disambiguation beyond the fetched
   evidence. For overloaded methods pick the overload from the returned candidates; never guess.
4. Optional: `get_relationships` from the main type to find what it extends, what
   implements it, or what its methods take and return.
5. Write the code from that evidence. Then run `check_symbols` on every Luciad type and
   member the code uses (batch up to 50 names per call), before compiling. Write every `import`
   from the verdict's `qualifiedName`, never from memory. Members a type inherits come back
   `EXACT` with `inheritedFrom`. When a class extends an abstract class or implements an
   interface, check that type first and write every method in its `toImplement`. Respect
   `modifiers` (`final`, `protected`, `static`). Fix or flag anything not `EXACT`:
   `UNKNOWN_IN_SCOPE` means the name does not exist on that type in this build; its reason says
   when only the parameter types are wrong or the class is sample code.
6. Compile and run tests if the project allows it; on failure, look up the failing symbol
   again rather than guessing.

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

For converted documents, cite the returned locator's `original.relativePath` and
`original.range.first`–`last` as PDF pages or presentation slides, according to `sourceKind`,
with the actual source SDK/build. Keep Markdown path/lines as retained evidence positions;
they are not PDF pages. If original provenance is absent, cite only the position actually returned.

## When the tools are unavailable

If the `luciad` server is not connected or errors, say so and tell the user to start it
(`cli serve --config application.yaml`). You may still give general Java help, but mark any
Luciad-specific names as unverified.
