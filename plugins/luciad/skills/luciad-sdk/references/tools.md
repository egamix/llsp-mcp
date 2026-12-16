# luciad MCP tool reference

All six tools are read-only. Requests below use `"contractVersion": "read-tools/5"`: answers
without null, empty and repeated fields. Record IDs are 16 characters
when that is unique in the build (send them back as they are; full IDs are accepted too), a
citation omits the record ID, SDK version and build ID it shares with its hit and the response,
`applicability`, `governance` and `knowledgeKind` appear only when they are not the default (a
record's own `proof` too, when it would be `NOT_APPLICABLE`; the response `proof` always stays), and `symbol` is a
readable name that `resolve_symbol` and `check_symbols` accept. `contractVersion` may be left out: the server then answers as `read-tools/5`. A version it does not know is refused with
`INVALID_REQUEST`.
A response has no `tool` or `contractVersion` (you sent both). `buildId` is `b-` and 16 characters; send it back as it is or in full. `coverage` is left out when it is the build's standing "Partial ingestion coverage" (`index_status` always gives it). An error response is only `{error, buildId}`. Four keys have plain short names: `path` (in a locator, not `relativePath`), `type` (a record's type, not `recordType`), `recordId` (the record a `check_symbols` verdict selected, not `selectedRecordId`) and `moreLinks` (not `linkedTruncated`).
Check `index_status` for the active build's `approved-explanations` capability.

## Fields every request accepts

| Field | Meaning |
|---|---|
| `pageSize` | Items per page, 1–50, default 10 |
| `continuation` | Value from a previous response's `continuation`; send it with an otherwise identical request |
| `limits` | Defaults: work 5000, candidates 1000, responseBytes 1048576 (`get_record` under `read-tools/5`: 32768, see `get_record`); omitted executionMillis is 5000 for search_knowledge/check_symbols and 1000 for other tools. Maxima: 50000 / 10000 / 5000 ms / 1048576 bytes. Explicit shorter budgets apply unchanged |
| `targetSdkVersion` | The version the user's project uses. Context only: never filters results |
| `sourceSdkVersion`, `buildId` | Restrict to that served source/build; a mismatch returns an `UNKNOWN_SDK` / `BUILD_UNAVAILABLE` error |

## Envelope every response has

HTTP and stdio share four execution slots and two FIFO waiters. Admission waits at most two
seconds before execution timing begins. Full/expired queues return WORK_LIMIT; interrupted or
closed admission returns CANCELLED without dispatch. Batch get_record/check_symbols calls when
possible; use resolve_symbol for signature discovery or disambiguation.

| Field | Meaning |
|---|---|
| `sdkVersion`, `buildId` | The SDK build that actually answered |
| `proof` | `EXACT`, `AMBIGUOUS`, `UNKNOWN_IN_SCOPE`, `INCOMPLETE_EVIDENCE`, `NOT_APPLICABLE` |
| `data` | Tool-specific payload (below); absent on error |
| `error` | `null`, or `{code, message, retryable}`; `message` names the field and the value sent, and the limit or the allowed values. Codes: `INVALID_REQUEST`, `UNKNOWN_SDK`, `BUILD_UNAVAILABLE`, `INCOMPATIBLE_BUILD`, `INVALID_CONTINUATION`, `PAYLOAD_TOO_LARGE`, `WORK_LIMIT`, `DEADLINE`, `CANCELLED`, `INTERNAL_ERROR` |
| `counts` | `{value, relation}`; `relation` `LOWER_BOUND` means "at least" |
| `truncated`, `continuation` | More results available, and the token to get them |
| `emptyReason` | Why `data` is empty: `NO_MATCH`, `UNKNOWN_IN_SCOPE`, `INCOMPLETE_EVIDENCE`, `NOT_APPLICABLE` |
| `coverage` | `{complete, reason}`: whether the ingested docs are complete |

Records (search hits, resolve matches, fetched records) share one shape:
`recordId`, `type` (`API`, `NARRATIVE`, `EXAMPLE`, `GUIDE`, `EXPLANATION`, …), `symbol` (readable name such as
`com.luciad.model.TLcdVectorModel#addElement(Object,int)`; absent for examples, guides, explanations and narratives),
`proof`, `matchedBy` (`COORDINATE`, `ALIAS`, `LEXICAL`, `VECTOR`, …; a hit without `matchedBy` matched by words and meaning),
`citations[]` with `locator` = `{path, anchor, lines: {first, last}, section, …}` (`kind` is given only when it is not `SOURCE`), and (search hits) `summary`.
A search hit of type `API` with a `symbol` has no `citations`: its page is the symbol's type with `.` replaced by `/` and `.html`
added (`com/luciad/view/lightspeed/ILspView.ViewType.html` for the nested type `ILspView.ViewType`; a member is on its type's page).
`get_record` gives the full citation with its anchor.

`GUIDE` records are one section of an allowlisted guide file under `--guides`: an SDK article
(`path` plus the heading `anchor` and `section`; the preamble has no anchor) or a converted
training deck (Markdown `lines` and `section`, with original PDF/PPTX provenance in
`locator.original`). `original.path` names the original document; `original.range`
gives inclusive page/slide numbers, according to `sourceKind`. Cite that original position.
Markdown lines locate the frozen conversion artifact. Speaker notes are informal `NOTE` blocks
labelled `notes`, searchable with lower weight than equivalent slide text. The section title
is `Article > Heading`. Source extraction does not establish approval of contextual explanations.

An `EXPLANATION` is reviewed derived knowledge (`DERIVED_EXPLANATION`, implied by the record type).
Its governance, shown only when not `APPROVED`, names the approving owner and binds the frozen
package, context and evidence.
The explanation section contains prose and API mention notes. Links in those blocks point
to evidence section IDs or exact API record IDs. Evidence sections contain the cited source
excerpts, with notes coverage in `sourceEvidence` when it applies.

Records and relationship summaries expose `sourceKind`: `guide`, `pdf`, `slide-deck`, or null
for non-guides. Available source kinds depend on the active build.

## search_knowledge

```json
{"contractVersion":"read-tools/5","query":"create a lightspeed layer for vector shapes","pageSize":10}
```
- `query`: plain words, a class name or `Type#member`. An exact type/member name is ranked first
  (`matchedBy: COORDINATE`). Names inside a sentence count too: in "a Lucy format with ALcyLspFormat",
  the `ALcyLspFormat` record comes first. Up to 3 named records go first; a name that is ambiguous or
  not in the SDK has no effect, so write full names you want to see.
- `mode`: leave it out for the default. Default search is `HYBRID` (keyword and meaning, merged)
  when the build has usable vectors and `LEXICAL` (keyword only) otherwise. `LEXICAL` is always
  available; `BROWSE` takes an empty query and lists records. Explicit `HYBRID` without usable
  vectors returns `INVALID_REQUEST`.
- `kinds`: optional filter on knowledge kind (`AUTHORITATIVE_FACT`, `EXPERT_APPROVED_PRACTICE`,
  `RECIPE`, `DERIVED_EXPLANATION`).
- `sourceKind`: optional source filter, `guide`, `pdf`, or `slide-deck`; works in every
  mode. Omit it when the task does not require a particular source kind.
- `data.hits[].linked`: on the first five hits, up to six records linked to the hit in the SDK or
  in reviewed explanations: the samples that
  use a class, its guide sections and explanations, the types a sample uses. `linked` is an object:
  each key is a relation and a direction (`"CONSTRUCTS OUT"`), each value the record IDs linked that way
  (`{"CONSTRUCTS OUT":["295191a3e60b1a91"],"CALLS OUT":["1bd096d252acde46"]}`). The record's `type` and `title`
  are in `data.linkedRecords` under the same ID (once per response), or it is one of the hits. The title of an
  API type is `class X`, `interface X` or `enum X` without modifiers and without `extends` or `implements`;
  `get_record` gives the full declaration.
  There is no citation: `get_record` gives it. Fetch them with `get_record` when they fit the task. `moreLinks: true` means more links may exist; use
  `get_relationships` to list them all. An empty list does not prove nothing is related.
- `data.hits[]`: records with a `summary`: one sentence from the record's own first section (an API's
  Javadoc sentence or signature, a guide's first paragraph, a sample's Javadoc sentence or first code
  line, a configuration file's leading comment). It says what the record is, not where the words
  matched; open the record with `get_record` for the matching passage. A hit without usable text has
  a `snippet` instead. Common words make `counts.relation` `LOWER_BOUND`;
  ranking still covers all matches.
- A sample file hit lists the sample card of its application in `linked` (`"APPLICATION_FILE IN"`), also for a
  method in the file. Open the card with `get_record` to see which files of the application work together
  (see `application` under `get_record`).

## resolve_symbol

```json
{"contractVersion":"read-tools/5","symbol":"TLspShapeLayerBuilder#newBuilder()"}
```
- Accepts a fully qualified name (`com.luciad.shape.ILcdShape`), a simple type name
  (`ILcdShape`), or `Type#member(paramTypes)` / `Type.member`. Nested types work as Java source writes
  them (`TLspIconStyle.Builder`, or `TLspIconStyle$Builder`). Parameter types may be simple or fully
  qualified; the index stores them as simple names, so a parameter's package is not checked.
- `includeAliases` (default true): allow simple names.
- `data.matches[]`: one match = `EXACT`; several = `AMBIGUOUS` (e.g. overloads). A method
  name without `(...)` is `INCOMPLETE_EVIDENCE` even with one candidate: add the parameter list.

## get_record

```json
{"contractVersion":"read-tools/5","recordIds":["<id1>","<id2>"],"includeContent":true}
```
- `recordIds`: IDs from any other tool's results (batch them).
- `includeContent`: `false` (default) returns section titles only, which is cheap for seeing what records are.
- A sample card (a `docs/samples.html` record) has `application` on its first page: `files`, in path order, each
  `{path, recordId, role, summary}` with role `LAUNCHER` (the entry point), `OWN` (files only this application owns) or
  `REUSED` (files of a shared launch package), and `sharedFolders`, the folders of the shared helper files the
  application uses, each `{folder, files}` (counted, not listed). Fetch the files you need with `get_record`.
  Under `read-tools/5` a sample file's code starts after the license comment: `firstLine` is the number of its
  first line.
- `sectionIds`: fetch only these sections. Under `read-tools/5` a section ID of 64 hex characters is given as
  its first 16 characters (two sections that would share them keep their full IDs); the 16 characters
  select the section when passed back.
- Under `read-tools/5` a `source excerpt` paragraph that held HTML is plain text (tags removed, lists and
  table rows on their own lines); a block link leaves out `label` when it is the locator's path,
  `sdkVersion` when it is the response's, and `locator` when the section it names is in the same response.
- Under `read-tools/5` a response is at most 32,768 bytes unless `limits.responseBytes` says otherwise. When a
  record, or one section of it, does not fit, the entry carries `sectionContinuation`; send the response's
  `continuation` with the same request to get the next sections. A section larger than a response comes in
  pieces cut at line breaks: the same section `id`, the next lines, locator `lines` narrowed to the piece.
  A record with status `PAYLOAD_TOO_LARGE` and "Response budget taken by earlier records" is answered by the continuation.
- `data.records[]`: one entry per requested ID, in order, each with a `status`:
  `FOUND`, `NOT_FOUND`, `INAPPLICABLE` (with `reason`), `PAYLOAD_TOO_LARGE`.
  A `FOUND` entry has `record` and `sections[]`, each `{id, title, locator, blocks[]}`. A block is
  `{kind: PARAGRAPH|CODE|TABLE|LIST|NOTE, label, text, links[], table, items[]}`.
- API records: blocks labelled `signature`, `description`, `parameter x`, `returns`, `throws X`,
  `since`, `deprecated`.
- API type records: section `api` (signature, description, notes, implemented interfaces, since,
  deprecation), then the relationship lists in their own sections: `subclasses`, `subinterfaces`,
  `implementing-classes`. A list over 200 entries continues in `-2`, `-3`, … (for example
  `implementing-classes-2`), each title giving its range (`All known implementing classes (201–400 of 1,811)`).
  For a large type such as `ILcdDataObject`, fetch `"sectionIds":["api"]` alone; use
  `get_relationships` or the list sections only when you need the implementers.
- `members` (a type's API record, first page only): its declared members, each
  `{kind, signature, recordId}`, fields and constants first, then constructors, then methods,
  alphabetical within each group, at most 200. `signature` is what follows `Type#` in
  `check_symbols`. `membersTruncated: true` means the type has more (or the budget cut the list).
  Inherited members are not listed; `check_symbols` finds them.
- Example records: optional `summary` (the sample's Javadoc), a `context` block naming the parent
  class record (for method records), `luciad imports` (class records), and `source` (the code, `CODE`).
- Explanation records: `explanation` contains the reviewed claim and mention notes. Evidence
  sections carry source paths, exact inclusive line ranges and any original deck page or slide
  positions. Follow each block's `links[].originalTarget` to the relevant section ID or exact API record ID.
- `sectionContinuation`: more sections of a very large record; pass the response `continuation`.

## get_relationships

```json
{"contractVersion":"read-tools/5","seed":"com.luciad.view.lightspeed.style.TLspLineStyle","direction":"IN","types":["CONSTRUCTS","CALLS","USES_TYPE"]}
```
- `seed`: a canonical key (`com.luciad.x.Type`, `com.luciad.x.Type#member(params)`), a record ID
  (API, example, guide or explanation), or any name `resolve_symbol` accepts. Ambiguous seeds return no edges.
- `direction`: `OUT` (default) = what the seed points to; `IN` = what points to the seed; `BOTH`.
- `mode`: `DIRECT` (default, one hop) or `RECURSIVE` with `depth` (1–8, default 3).
- `family` defaults to `SDK`. Omit `types` to traverse all types in the selected family.
- `SDK` types:
  - Javadoc structure: `EXTENDS_CLASS`, `EXTENDS_INTERFACE`, `IMPLEMENTS`, `IMPLEMENTED_BY`,
    `DIRECT_SUBCLASS`, `RETURN_TYPE`, `PARAMETER_TYPE`, `CONSTRUCTOR_PARAMETER_TYPE`,
    `THROWS_TYPE`, `FIELD_TYPE`, `OVERRIDES`, `SPECIFIED_BY`, `SEE_ALSO`.
  - Sample code: `USES_TYPE`, `CONSTRUCTS`, `CALLS` (source is an example record ID).
  - Guides: `SEE_ALSO` from a guide record ID to each catalog symbol the section names exactly
    (a Javadoc link, a fully qualified name, or a simple name only one type has). Ambiguous and
    unknown names get no edge.
- `APPLICATION_FILE` leads OUT from a sample card to each file of its application and IN from a file to its
  card or cards (a file can belong to several applications).
- For `family: "CONTEXTUAL"` use `EXPLAINS_API` and `CITES_SAMPLE`. Use `direction: "IN"`
  from an API or example to find explanations, or `direction: "OUT"` from an explanation.
- From an official sample description (`docs/samples.html`), use `direction: "OUT"` with
  `DESCRIBES_SAMPLE` for the Java entry point and `RELATED_EXPLANATION` for approved summaries
  that cite its source. Reverse the direction from either target. Fetch the Java example record
  for its authored Javadoc and full source.
- `data.nodes[]`: keys reached; `data.edges[]`: `{edgeId, sourceId, targetId, type, proof}`.
  Keys are canonical keys for SDK symbols and record IDs for examples, guides and explanations.
- `data.nodeSummaries[]`: one per node, same order: `{key, recordId, type, kind, signature,
  summary, locator}`. `signature` is the Javadoc signature (examples: the type/member name;
  guides: the section title), `summary` the first sentence of the description (examples: the
  sample's Javadoc; guides: the first paragraph), both capped.
  Use it to pick which nodes to fetch; pass `recordId` to `get_record` for the full documentation
  and cite `locator`. Null fields mean the build stores nothing there (no record, or no
  documentation); do not fill them in.
  When the response is `truncated`, null summary fields may only mean the work budget ran out;
  fetch those nodes with `get_record` instead.
- Each new node also counts toward `pageSize`, so a page of 10 holds about 5 edges. Follow
  `continuation` for more.
- Sample links exist only where the code proves the target: explicit import, fully qualified
  name, or unique wildcard import, plus a single matching overload for calls. Chained calls
  such as `X.newBuilder().label(…)` link only the first call.

## check_symbols

```json
{"contractVersion":"read-tools/5","symbols":["TLcdLonLatPoint","ILcdShape#contains2D(double,double)","TLspShapeLayerBuilder#newBuilder()"]}
```
- Up to 50 names per call, in the same formats as `resolve_symbol`.
- `data.verdicts[]`: `{input, proof, recordId, candidateRecordIds, reason, qualifiedName, inheritedFrom, modifiers, path, throws, toImplement, usageRules, usageRulesTruncated, ruleClasses}`.
- `data.classRules`: the class-description rules the verdicts point to, see `ruleClasses` below.
- `path` (`EXACT` verdicts with a record): the file the name is documented in, the file of the top-level
  type also for members and nested types. Cite `path` and the member's full name; do not build a path from
  a class name. A path that two or more verdicts share is listed once in `data.paths`,
  and those verdicts give a number: `"path": 0` means `data.paths[0]`.
- `throws` (`EXACT` methods and constructors with a `throws` clause): the exception types in the clause,
  in order, qualified when the index resolves them, otherwise as written (`E` for a type variable). A
  checked exception must be caught or declared by the caller. Javadoc `@throws` tags outside the clause
  are not listed.
- `qualifiedName` (`EXACT` only): the full name with its package, e.g.
  `com.luciad.gui.swing.TLcdSWAction` for `TLcdSWAction`. Use it for the `import` line. Under `/5` it
  is left out when it equals `input` (you already wrote the full name). When an `EXACT` verdict has
  a `qualifiedName`, `input` is left out instead: verdicts are in the order of your `symbols`, so
  the n-th verdict answers the n-th name you sent.
- Under `/5` an `EXACT` verdict has no `reason` unless there is a note, such as "toImplement is partial".
- A member the type inherits (`TLspCreateController#appendController(ILspController)`) is `EXACT`;
  `inheritedFrom` names the declaring supertype and `qualifiedName` the declared member.
  Constructors are never inherited. `resolve_symbol` returns such a match with `matchedBy: INHERITED`.
- Constructors: write `TLcdUndoManager#TLcdUndoManager()`, `TLcdUndoManager#<init>()` or
  `new TLcdUndoManager()`; all three resolve to the same record.
- A method with one overload may be written without parameters (`TLspShapeLayerBuilder#snapTarget`);
  it comes back `EXACT` with the full signature in `qualifiedName`. With several overloads write the one you mean.
- `modifiers` (`EXACT` only): e.g. `["public","final"]`, `["protected"]`. A method of an interface
  has no `modifiers` when they are `public abstract`; `static` and `default` ones keep them. Do not override a
  `final` method; call a `protected` one only from a subclass; call a `static` one on the type.
- `toImplement`: for an abstract class or interface, the abstract methods a class
  that extends or implements it must write, from it and its SDK supertypes, as an object: the
  declaring type's name, then its member signatures
  (`{"com.luciad.lucy.format.ALcyFormat": ["createGXYLayerFactory()", "isModelOfFormat(ILcdModel)"]}`).
  Methods a JDK supertype requires are not listed. A reason ending "toImplement is partial" means
  the list was capped.
- Members inherited from a JDK class (`ILspView.ViewType#name()`, `TLcdSWAction#getKeys()`,
  any `#hashCode()`) are `EXACT` with no `recordId`, `qualifiedName` the JDK member
  and `inheritedFrom` the JDK class. They come from the Java runtime, not the SDK index.
- `UNKNOWN_IN_SCOPE` with a reason "No overload with these parameter types; it has …": the method
  exists, the parameter types are wrong. Use one of the listed overloads (`candidateRecordIds`).
- `UNKNOWN_IN_SCOPE` with a reason "… is sample code (samples/…)": the class is in the SDK
  samples, not in the jars. Copy it into the project or write your own; `candidateRecordIds`
  are its example records.
- `UNKNOWN_IN_SCOPE` with a reason "…; near names: Type#A, Type#B": the type exists but has no
  member with that name. The names (up to 5, from the type and its supertypes, most shared name
  parts first; unrelated names are left out, so there may be none) are suggestions, not matches; their records are in `candidateRecordIds`. Check the
  one you choose.
- Rules are Javadoc rule sentences (must, never, do not, write lock and the like). Follow the `usageRules`
  and the `classRules` of each name's `ruleClasses`.
  `forImplementers: true` applies when you implement or override the API. Notes on parameter
  values (null, ranges) are left out.
- `usageRules` (`EXACT` names with a record): only the rule sentences of the name's own Javadoc; for a type
  name, its own class description. Each `{text, recordId, forImplementers}`, at most 8 per name, rules for
  callers first; `usageRulesTruncated: true` means more were left out (fetch the record for the rest).
  Under `/5` a rule has no `recordId` (it is the verdict's `recordId`), and `forImplementers` and
  `usageRulesTruncated` appear only when true. A sentence already returned in an earlier verdict's
  `usageRules` of the same call is not repeated. Null when the request budget ran out; the reason says so.
- `ruleClasses` (`EXACT` names with a record): the classes whose class-description rules apply to the name,
  nearest first. For a member: the type you named (when the member is inherited), the declaring type and its
  nearest supertypes. For a type name: its nearest supertypes. At most 10 types are read; one without
  rule sentences is not listed. Left out under `/5` when empty.
- `data.classRules`: each class named in a `ruleClasses`, once per response, keyed by its name:
  `{"com.luciad.model.ILcdModel": {"rules": [{"text": "When you do changes to the model or one of its elements, you must take a write lock:"}]}}`.
  Each rule is `{text, forImplementers}`, rules for callers first, at most 30 per class;
  `truncated: true` means more were left out. These apply to every name that lists the class.
- Envelope `proof`: `EXACT` only if every name is exact. Otherwise it is the worst verdict.

## index_status

```json
{"contractVersion":"read-tools/5"}
```
- `data`: `sdkVersion`, `buildId`, `state` (`ACTIVE`), `capabilities`, `mode` (default search, `HYBRID` or `LEXICAL`),
  `vectorSearch` `{state, reason, fingerprint}` (`ACTIVE`, `FALLBACK` with a reason, or `NONE`),
  `coverage` `{pages, records, sections}` counts, and contract/schema versions.
