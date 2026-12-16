# Contract changes

## 2026-12-16 — `check_symbols`: own rules per name, class rules once per response (Work Item 5.10)

A change within `read-tools/5` (only the newest version is served). No request change, no reingestion.

- A verdict's `usageRules` holds only the rule sentences of the record's own Javadoc (a type name: its own class description). It no longer holds the class-description rules of other types.
- A verdict's new `ruleClasses` names the classes whose class-description rules apply, nearest first: for a member, the input-named type (when inherited), the declaring type and its nearest SDK supertypes; for a type name, its nearest SDK supertypes. At most 10 types are read; one without rule sentences is left out.
- The new `data.classRules` lists each of those classes once, keyed by name: `{"rules": [{"text", "forImplementers"}], "truncated": true}`, callers' rules first, at most 30 sentences; `truncated` only when some are left out, `forImplementers` only when true.
- "need to be" / "needs to be" alone no longer makes a sentence a rule.

## 2026-12-16 — `read-tools/5` only (Work Item 5.9, owner decision)

The server answers `read-tools/5` only. A request without `contractVersion`, or with null, is served as `/5`; `read-tools/2`, `/3` and `/4` are refused with `INVALID_REQUEST` ("Supported: read-tools/5"). Every request schema's `contractVersion` is `read-tools/5` or null; every response schema's is `read-tools/5`. Behaviour that only the older versions had is gone: keyword-only search by default and the `AUTHORITATIVE_FACT` kind filter (`/2`, `/3`), explanation records refused by `get_record` (`/2`), exact names without constructor forms, inherited members and single-overload matches (`/2`, `/3`), and the 1 MiB `get_record` default (`/4`; the default is now 32,768 bytes). The long form the schemas describe is still built and checked before it is compacted; entries below that name `/4` describe that long form.

## 2026-12-16 — Search ranking, sample applications (Work Item 5.9, parts E, C and F)

No change to a request. Search ranking, search text and the shapes below change; they apply to every contract version unless noted. Tokens of earlier searches are refused (`INVALID_CONTINUATION`) because the order changes.

- **Part E, reranking.** Hybrid search with a reranker also scores the first 10 keyword hits and the first 10 vector hits that are not in the fused top 30 (exact hits are never scored; at most 50 candidates). The order rule is the one of the top 30; an added candidate's rank is its best rank in its own list. No shape change.
- **Part C, parent text.** A type whose first sentence names a direct supertype (whole word, case-sensitive; SDK types only, one level) gets that supertype's first sentence as search text, in the keyword index (not stored, so never in a snippet or excerpt) and in the passage that holds its description (so its vector changes). No shape change; needs a new keyword index and the changed vectors (the embedding recipe changes).
- **Part F, sample applications.** New relationship type `APPLICATION_FILE` (family `CONTEXTUAL`) from a sample card to each file-level example record of its application (`LAUNCHER`, `OWN`, `REUSED`; the evidence names the role). `get_record` (`/4` and `/5`) on a card adds `application`: `files` (`{path, recordId, role, summary}`, path order, summary at most 120 characters) and `sharedFolders` (`{folder, files}`). A search hit for an example file or one of its methods lists the card in `linked` (relation `APPLICATION_FILE`, direction `IN`); the card's own `linked` leaves out its files. `get_relationships` serves the type in both directions. `read-tools/5` only: a `CODE` block that starts at line 1 of a file with a Luciad copyright block comment leaves the comment out and gives `firstLine`, the number of its first remaining line. Needs a new ingest (or `--reuse`) to write the edges.

## 2026-12-15 — More `read-tools/5` cuts (Work Item 5.9, part H)

Changes to `read-tools/5` only; `/2` to `/4` are unchanged. The server still builds the `/4` response, checks it against the full schema, then compacts it. The response schema given to MCP clients lists both the old and the new names of the four renamed keys, and a locator without `kind` is read as `SOURCE`. No reingestion.

- **H1.** A block link that has a `locator` leaves out `originalTarget` (the raw HTML href) unless it names a section or record of the response. A link without a `locator` keeps it.
- **H2.** A search hit with `recordType: API` and a `symbol` leaves out `citations`. Its page is the symbol's type with `.` replaced by `/` and `.html` added (`com/luciad/view/lightspeed/ILspView.ViewType.html` for a nested type). `get_record` gives the full citation. Other hits keep theirs.
- **H3.** A search hit's `linked` is an object: each key is the relation and the direction joined by a space, each value the record IDs in the earlier order (`{"CONSTRUCTS OUT":["295191a3e60b1a91"],"CALLS OUT":["1bd096d252acde46"]}`), keys in the order of first use.
- **H4.** A locator leaves out `kind` when it is `SOURCE`.
- **H5.** An `EXACT` `check_symbols` verdict that has `qualifiedName` leaves out `input` (verdicts are in request order).
- **H6.** `coverage` is left out of every response but `index_status` when it is incomplete with the reason the build's standing coverage has ("Partial ingestion coverage…"). Any other `coverage` stays.
- **H7.** `matchedBy` is left out when it is `LEXICAL_AND_VECTOR`.
- **H8.** An API title in `data.linkedRecords` loses its leading modifiers, annotations and everything from ` extends `, ` implements ` or ` permits `: `public class X extends Y implements Z` is `class X`. Member titles are unchanged.
- **H9.** `tool` and `contractVersion` are left out of every response, error responses included.
- **H10.** `buildId` is `b-` and its first 16 characters. A `buildId` in a request matches on those 16 characters as well as in full. `index_status` keeps the full ID in `data.buildId`.
- **H11.** A `check_symbols` verdict for an interface member leaves out `modifiers` when they are exactly `public` and `abstract`; `static` and `default` members keep them.
- **H12.** Four keys have shorter names wherever they appear: `relativePath` is `path`, `recordType` is `type`, `selectedRecordId` is `recordId`, `linkedTruncated` is `moreLinks`. No object has both an old and its new name; a graph edge's own `type` (its relation) is unchanged.
- **Errors.** An error response holds only `error` and `buildId`. `proof`, `counts`, `coverage`, `emptyReason`, `truncated` and `sdkVersion` are left out.

## 2026-12-15 — Error messages that say what is wrong (Work Item 5.9, part G)

All contract versions. `error.code` and `error.retryable` are unchanged; `error.message` used to repeat the code and now says what is wrong and what is allowed, in one or two plain sentences, naming the request field and the value sent: `symbols: 60 items, at most 50 are allowed. Split the request.`, `pageSize: 500 is over the maximum of 50.`, `maxHits is not a field of search_knowledge. Fields: …`, `direction: "UP" is not allowed. Allowed: OUT, IN, BOTH.`, `recordIds: at least 1 item is required.`, `sourceSdkVersion "2023.1" is not served. This server serves 2024.0.`, `buildId "…" is not the active build. The active build is …`, `limits.work: the work limit of 5,000 was reached. A narrower request or a higher limits.work helps.`, and the same for `limits.candidates`, `limits.executionMillis` and `limits.responseBytes`. Other schema errors give the validator's message with the field path, at most 3. `INTERNAL_ERROR` says `The server failed on this request.` and nothing about the cause. No schema change.

## 2026-12-15 — Smaller `read-tools/5` responses, version default (Work Item 5.9, stage 1)

Changes to `read-tools/5` (it is not yet used by anything outside this repository's plugin and scripts). `read-tools/2` to `/4` keep their shapes except as noted. No reingestion.

- **A request without `contractVersion`, or with `null`, is served as `read-tools/5`.** Clients that sent no version used to get `read-tools/2`; they now get the `/5` shapes below. `contractVersion` is optional in every request schema. A version the server does not know is refused with `INVALID_REQUEST`, and the error message lists the versions it answers (it used to fall back to the legacy contract).
- **Search `summary`.** Every search hit carries `summary` (`/4` and `/5`): one sentence, at most 240 characters, from the record's own first section by fixed rules (API: first sentence of the description, else the signature; guide: first text paragraph or list item; sample: first sentence of its Javadoc, else the first code line; configuration file: its leading comment unless it is a license, else the existing summary line; explanation and narrative: first sentence). `read-tools/5` sends it instead of `snippet`; a hit with no usable text keeps its `snippet`. `/4` keeps both.
- **Short section IDs.** A 64-hex section ID (`sections[].id`, a citation's `sectionId`, a link's `originalTarget` naming a section of the record) is given by its first 16 characters; two sections of one response that would share them keep their full IDs. `get_record` `sectionIds` (`/4` and `/5`): an exact match on a named or full ID first; otherwise a 16-hex value selects the record's one section whose ID starts with it; no match, or two, selects none. `sourceSha256`, `notesBaselineSha256` and a picture's `sha256` are given as 16 characters.
- **Plain-text excerpts.** A `source excerpt` paragraph that contains HTML tags is plain text: block tags become line breaks, table cells are joined with ` | `, `pre` keeps its spaces, `script` and `style` are dropped, other tags are removed and their text kept, valid entities are decoded and invalid ones left as written. `CODE` blocks and text without tags are unchanged.
- **Block links.** A link leaves out `label` when it equals `locator.relativePath`, `sdkVersion` when it equals the response's, and `locator` when `originalTarget` names a section of the same record that is in the same response with the same locator.
- **Left out:** `documentContentHash` and `pageContentHash` (continuations read them from the store), `ordered: false`.
- **`check_symbols` `toImplement`** is an object keyed by the declaring type's qualified name, each value its member signatures in the earlier order (`/4` keeps the array of declaring keys). The MCP output schema allows both.
- **`check_symbols` `path` and `throws`** (`/4` and `/5`, additive). An `EXACT` verdict with a record has `path`, the record's `locator.relativePath` (the file of the top-level type, also for members and nested types). An `EXACT` method or constructor with a `throws` clause has `throws`: the types in the stored signature's clause, in order, as qualified names when a `THROWS_TYPE` edge resolves them, otherwise as written. Under `/5`, a `path` that two or more verdicts share is listed once in `data.paths` (order of first use), and those verdicts give its position there as an integer; a path used once stays a string.
- **`get_record` size (`/5`).** Without `limits.responseBytes` the budget is 32,768 bytes of the `/5` response (it was 1 MiB). A request that sets `limits.responseBytes` keeps its value, measured on the `/5` bytes. A section that alone does not fit is sent in pieces cut at line breaks, with `sectionContinuation` resuming at the next line (locator `lines` narrowed to the piece); when the record IDs leave less than 8 KiB of room, the records that fit are answered and the others come back as `PAYLOAD_TOO_LARGE` "Response budget taken by earlier records" and are answered by the continuation. `/4` keeps 1 MiB. Section cursors issued earlier are refused (`INVALID_CONTINUATION`).

## 2026-12-14 — search: code names inside a query

`search_knowledge` (all contract versions, every mode with a query) looks up the code names inside a query that is not itself a name: a package, a `#member`, or a capital after a lower-case letter or digit (`ALcyLspFormat`, `ILspView`, `ILcyActiveSettable.SMALL_ICON`; not `Lucy`). Each is resolved as `resolve_symbol` would, then without `#member` and trailing `.names`; the first exact form counts. Up to 8 lookups and 3 records; those records go first with `matchedBy: COORDINATE` and item `proof: EXACT`, as the record of a one-name query does. Ambiguous and unknown names have no effect, and the response `proof` is unchanged. Continuation tokens issued before this change are refused as stale. No schema change; no reingestion. [Check](../../_bmad-output/implementation-artifacts/verification/search-names-in-query-2026-12-14/report.md)

## 2026-12-14 — Compact responses, `read-tools/5` (Work Item 5.9)

`read-tools/5` is `read-tools/4` with smaller responses. Requests, search, ranking, limits and errors are the same; the server builds the `read-tools/4` response, checks it against the full schema, and then leaves out repeated and default values (and, for search, lists linked records once):

- Fields whose value is null, an empty string or an empty list are left out. Lists directly under `data` stay, so an empty search still returns `"hits":[]`.
- A citation leaves out `recordId`, `sdkVersion` and `buildId` when they equal its record's ID and the response's `sdkVersion` and `buildId`.
- `applicability` is left out when it is the default (product `LuciadLightspeed`, only the response's SDK version, no conditions, `VERSION_SCOPED`); `governance` is left out when the record is `APPROVED`. Records that are not approved keep it.
- `sourceEvidence` leaves out `sourceId` and `sourceHash`, and `notes` when it is `not-applicable`; it is left out when nothing remains (2026-12-14, same day as the version). `read-tools/4` still returns them.
- In `get_record`, a section's `locator` is left out when it equals the record's first citation locator.
- Record IDs (`recordId`, `inputRecordId`, `selectedRecordId`, `candidateRecordIds`, graph `nodes`, `key`, `sourceId`, `targetId`) are given by their first 16 characters when no other record of the build starts with them, otherwise in full. Every tool that takes record IDs (`get_record` `recordIds`, `get_relationships` `seed`) accepts both forms under `read-tools/5`; an unknown or shared prefix is not found. `edgeId` is cut to 16 characters.
- `symbol` is the readable name, such as `com.luciad.model.TLcdVectorModel#addElement(Object,int)` (fields and types without parentheses), which `resolve_symbol` and `check_symbols` accept. The opaque `symbol:1:` form is still accepted as input.
- In `search_knowledge`, a `linked` entry keeps only `recordId`, `relation` and `direction`. The linked record's `recordType`, `sourceKind` and `title` are given once per response in `data.linkedRecords`, keyed by record ID, as graph results list each node once; a record that is itself a hit has no entry there. Linked citations are left out; `get_record` returns them (2026-12-14, same day as the version).
- A record (search hit, resolve match, fetched record) leaves out `knowledgeKind` when its `recordType` implies it (`EXPLANATION`: `DERIVED_EXPLANATION`, `RECIPE`: `RECIPE`, `PRACTICE`: `EXPERT_APPROVED_PRACTICE`, all others: `AUTHORITATIVE_FACT`), and `proof` when it is `NOT_APPLICABLE`. The response's own `proof` stays. The diagnostic `trace` is left out (2026-12-14, same day as the version).
- In `check_symbols`, an `EXACT` verdict leaves out the standard reason "Exact match in source …" (a note after it, such as "toImplement is partial" or "modifiers and toImplement not computed within the request budget", stays as the reason) and `qualifiedName` when it equals `input`. `usageRulesTruncated` is left out when false; a usage rule leaves out `forImplementers` when false and `recordId` when it equals the verdict's `selectedRecordId` (2026-12-14, same day as the version).
- In `get_relationships`, a node summary leaves out `key` when it equals `recordId`, and an edge leaves out `originalToken` when it equals `targetId`.

The tool response schemas given to MCP clients no longer list required fields, since `read-tools/5` leaves fields out; the schema files in this folder keep them and describe the `read-tools/4` shape a `read-tools/5` response is made from. `read-tools/2`, `/3` and `/4` responses are unchanged. No reingestion is needed.

## 2026-12-14 — Usage rules from supertypes, cut flag (Work Item 5.10, review fixes)

Under `read-tools/4`, `check_symbols` usage rules also come from the class description of the type the input names (when the member is inherited) and of up to 10 of the declaring type's nearest SDK supertypes, after the member's own and the declaring type's. Within the 8-sentence cap, rules for callers come before rules for implementers (`forImplementers`). The wording now includes "do not" / "don't" and lock method names such as `writeLock`. A sentence that mentions null is left out only when it names a parameter or a value word, as for ranges, so "must never return null" is kept. Verdicts add `usageRulesTruncated`: true when the 8-sentence cap left rules out, null when `usageRules` is null. Additive; `read-tools/2` and `/3` are unchanged.

## 2026-12-12 — Type members, near names and usage rules (Work Item 5.10)

Under `read-tools/4`, a `FOUND` entry of `get_record` for a type's API record, on its first page, adds `members` and `membersTruncated`. `members` lists the type's declared members (inherited ones are not listed), each `{kind, signature, recordId}` with `kind` one of `FIELD`, `ENUM_CONSTANT`, `CONSTRUCTOR`, `METHOD` and `signature` the member part of the canonical key; fields and constants come first, then constructors, then methods, alphabetical within each group, at most 200. `membersTruncated` is true when the type has more, or when the work or response budget cut the list. Other records and continuation pages omit both fields.

`check_symbols` verdicts add `usageRules`: for an `EXACT` name with a selected record, the rule sentences (modal wording such as must, never, only be called, write lock) of its own Javadoc and then of its declaring type's class description, each `{text, recordId, forImplementers}`, at most 8 per name. Description prose and notes are read; parameter, return and throws tags and sentences about parameter values (null, ranges) are not. `forImplementers` marks sentences that apply only when implementing or overriding the API. A sentence already returned for an earlier name in the same response is not repeated. Rules are computed last, from the budget left; names it does not reach keep `usageRules: null` and their reason says so. `usageRules` is null for other verdicts.

An `UNKNOWN_IN_SCOPE` member of a type that resolves exactly, with no JDK, overload or sample advice, now gets near names: up to 5 members of the type and its supertypes with the most shared name parts (split at `_` and camel case), then the smallest case-insensitive edit distance. A member counts only if it shares a name part or its edit distance is at most a third of the longer name; with none, the reason stays "No symbol with this name…". Their records are in `candidateRecordIds` and the reason lists them. The verdict stays `UNKNOWN_IN_SCOPE`; an owner that does not resolve exactly gets none.

All fields are built from the member records, supertype links and Javadoc text the build already holds. `read-tools/2` and `read-tools/3` results are unchanged; no reingestion is needed.

## 2026-12-10 — Idea hierarchy (Work Item 3.14)

The `CONTEXTUAL` family adds `IDEA_NARROWER`, from a topic to an idea or narrower topic directly under it, and `IDEA_RELATED`, from an idea or topic to another one; its stored evidence is the relation kind (`REQUIRES`, `USED_WITH` or `ALTERNATIVE_TO`) and the relation claim that states it. The tools do not return edge evidence, so the relation claim's own record has `IDEA_RELATED` links to both ends: `IN` from an idea finds it. Topics and relations are approved explanation records like ideas, so search covers every level. `get_relationships` accepts up to eight contextual types. `idea-groups/1` gains optional `topics` (`claim`, `children`) and `relations` (`claim`, `from`, `to`, `kind`); a file without them keeps its bytes and digest. Every claim they name must be in the approved batch, and topics may not form a cycle.

## 2026-12-09 — Idea links (Work Item 3.10)

The `CONTEXTUAL` family adds `IDEA_MEMBER`, from an approved idea to a guide section or sample file of the 3.12 group it was written from, and `IDEA_PICTURE`, from the idea to the guide, sample or API record that shows a picture of that group. The evidence names the group, the picture's SHA-256 for `IDEA_PICTURE`, and the grouping reason. Both support incoming and outgoing traversal, `get_relationships` accepts up to six contextual types, and search hits under `read-tools/4` list both among linked records (after `RELATED_EXPLANATION` and `CITES_SAMPLE` respectively). `ingest --analysis-groups` reads the new offline format `idea-groups/1`; the file is retained with the approved batch as `idea-groups.json` and its digest joins the build identity. Builds without it keep their bytes and identities. Storage schema 5 is unchanged, but a build with these links needs this runtime.

## 2026-12-08 — Pictures (Work Items 3.13, 9.4, 4.7)

Documentation blocks gain the kind `PICTURE` and a `picture` object on every block in `get_record` (`relativePath`, `sha256`, `mediaType`, `width`, `height`, `alt`; null for other kinds). Article pictures, sample thumbnails, converted slide pictures and Javadoc `doc-files` pictures are stored as such blocks; the file itself is not stored. The ingestion report gains an optional `pictures` object under `guides` (top level and per file) and an optional top-level `javadocPictures`, each counting pictures found, stored, outside the content, icons and unresolved. With picture vectors (4.7), the manifest's `embedding` gains an optional `pictures` object (the multimodal model that made them and its probe cosine, at least 0.999), and the report's `embeddings` gains an optional `pictures` object (model, version, probe cosine, picture passages, files). A search hit on a picture returns the section that shows it, with the caption as snippet. Builds without pictures or picture vectors omit every new field and keep their bytes and identities; existing builds need no reingestion.

## 2026-12-04 — check_symbols answers type questions

Under `read-tools/4`, each `check_symbols` verdict adds `modifiers` (Java modifiers from the stored signature, with the `public abstract` an interface implies; null unless `EXACT`) and `toImplement` (for an abstract class or interface, the abstract methods of it and its SDK supertypes that no class in its lineage implements, at most 50, as declaring canonical keys; null otherwise). Both are computed after every name is resolved, from the remaining request budget; when it runs out the reason says so. A method named without parameters that has exactly one overload is `EXACT` in `check_symbols` and `resolve_symbol`. A member inherited from a JDK class (`java.lang.Object`, `java.lang.Enum`, Swing parents linked from the stored Javadoc) is `EXACT` with `selectedRecordId` null, `qualifiedName` the JDK member and `inheritedFrom` the JDK class; it is looked up in the serving Java runtime. An unknown method whose name exists with other parameter types stays `UNKNOWN_IN_SCOPE`; its reason lists the overloads and `candidateRecordIds` holds them. An unknown class that is a sample source file stays `UNKNOWN_IN_SCOPE`; its reason names the sample file and `candidateRecordIds` holds its example records. `read-tools/2` and `read-tools/3` are unchanged; no reingestion is needed.

## 2026-12-04 — check_symbols names packages and inherited members

Under `read-tools/4`, each `check_symbols` verdict adds `qualifiedName`, the selected symbol's canonical name with its package (null unless `EXACT`), and `inheritedFrom`. A member that a type inherits but does not declare, such as `TLspCreateController#appendController(ILspController)` declared on `ALspController`, is now `EXACT` instead of `UNKNOWN_IN_SCOPE`: lookup follows Java, superclass chain first, then interfaces, nearest first, up to 64 supertypes. `inheritedFrom` names the declaring supertype; constructors are never inherited. `resolve_symbol` returns such a match with the new `matchedBy` value `INHERITED`, unpaged. Both tools also accept constructors written `Owner#<init>(args)`, `Owner.<init>(args)` or `new Owner(args)`, the forms Javadoc, bytecode and Java source use; they resolve as `Owner#Owner(args)` and the verdict echoes the input unchanged. `read-tools/2` and `read-tools/3` results are unchanged. Grounding checks keep exact resolution, so stored explanations and builds are unaffected; no reingestion is needed.

## 2026-12-03 — Hybrid search (Work Items 4.3–4.5; owner review pending)

`read-tools/4` adds `mode: HYBRID` to `search_knowledge`, `matchedBy` values `VECTOR` and `LEXICAL_AND_VECTOR`, and `index_status.data.vectorSearch` (`ACTIVE`, `FALLBACK` with a reason, or `NONE`). Under `read-tools/4`, search without a mode is hybrid when the active build has usable vectors and keyword-only otherwise; explicit `HYBRID` without usable vectors returns `INVALID_REQUEST`. `read-tools/2` and `read-tools/3` keep keyword-only search, reject `HYBRID` and never return the new values. Exact symbol matches still rank first. A `HYBRID` continuation is bound to the embedding fingerprint.

Under `read-tools/4`, each of the first five hits on a page also carries `linked`: up to six records one stored edge away, with record ID and type, source kind, relation, direction, title and citation. Record kinds (explanation, guide, example, API and others) take turns, one entry per record, different files first. Parameter, return, field and thrown types are left out because the signature shows them. A request's `kinds` filter also applies to linked records; `sourceKind` does not. `linkedTruncated` is true when links exist that were not returned or not examined. Links are dropped before any hit when the work, time or payload limit runs out. A request with a work limit of at least 980 sets 245 aside for links. `read-tools/2` and `read-tools/3` results are unchanged, and no index change is needed.

The manifest gains the `vector-search` capability with a required `embedding` object: the in-process model's digests, text recipe and dimension, the program that made the document vectors with its model digest and version, and the lowest probe cosine (at least 0.999). Builds without vectors omit both and keep their bytes, identities and fingerprints. The ingestion report gains an optional `embeddings` object with embedded passages and skipped sections by reason. It also gains an optional `reusedFrom`, the build whose records `ingest --reuse` copied; reports of builds that read their sources omit it. Storage schema 5 and the stored runtime fingerprint are unchanged; existing builds need no reingestion. `sign-offs.json` is unchanged until the owner reviews this version.

## 2026-12-03 — Official sample descriptions

The `CONTEXTUAL` family also supports `DESCRIBES_SAMPLE` from an official sample description
to its Java entry point and `RELATED_EXPLANATION` to an approved explanation associated with
its cited Java source. Both edge types support incoming and outgoing traversal.

## 2026-12-02 — Approved explanations (Story 3.10)

Storage schema 5, runtime `catalog-runtime/5` and ingestion recipe `javadoc-lexical/5` add version-scoped `EXPLANATION` records of kind `DERIVED_EXPLANATION`. The `explanation/1` record identity binds the SDK, package digest and claim ID. The `explanation-citation/1` section extension preserves the frozen source ID and SHA-256, inclusive source lines, original page or slide range when available, and notes coverage. Existing documentation sections retain their content hashes.

An explanation build advertises `approved-explanations` and retains the `analysis-package/1` output, its `analysis-approval/1` owner decision, and the frozen evidence needed for offline admission. The approval binds the output, context and evidence digests. Ingestion and immutable bundle admission recheck grounding, staged source identity, explanation content and exact edges.

`read-tools/3` exposes explanations through the six existing tools. `search_knowledge` accepts `DERIVED_EXPLANATION`, `get_record` returns paged explanation and citation sections, and `get_relationships` adds the `CONTEXTUAL` family with `EXPLAINS_API` and `CITES_SAMPLE`. The existing `SDK` family keeps its established edge vocabulary. Clients can still request `read-tools/2` for source records and the SDK graph. Schema 5 builds require the updated runtime.

## 2026-11-07 — Grounding report, analysis status and guides in context bundles (Story 3.9; technical review pending)

New offline preparation formats, outside every runtime contract: `grounding-report/1` (a sidecar `<package-digest>.grounding.json` beside each saved candidate, per-claim verdicts `GROUNDED|WITHHELD|INCOMPLETE`, mention statuses `EXACT|AMBIGUOUS|UNRESOLVED|INCOMPLETE|UNSUPPORTED`, guide section/page/slide/notes context and per-unit `sourcesDigest` over domain `analysis-unit-sources/1`) and `analysis-status/1` (read-only per-unit `COVERED|STALE|MISSING` ledger). `prepare-context --guides` adds allowlisted Markdown decks and HTML articles to a bundle: combined profile `<sample profile>+converted-guides/1`, recipe domain `context-recipe-combined/1`; guide recipes add `html-article/1` only when HTML is retained. `context/1`, `analysis-package/1`, `analysis-draft/1`, their digests and fixture known answers are unchanged; samples-only and Markdown-only guide bundles keep their identities. The six MCP tools, runtime schema and identity are unchanged. See [contextual preparation](contextual-preparation.md#grounding-check-story-39).

## 2026-11-04 — MCP request reliability

Omitted executionMillis now defaults to 5000 ms for search_knowledge/check_symbols and 1000 ms for other tools; explicit budgets and the 5000 ms maximum remain unchanged. HTTP/stdio share four executing slots plus two FIFO waiters, with a separate two-second admission bound. Full/expired queues return WORK_LIMIT; interrupted/closed admission returns CANCELLED. Simple-name lookup uses an immutable map of the validated catalog snapshot, ordered by record ID and bounded by existing result limits. No schema, identity, hash, stored-index or contract-version change; existing published builds need no reingestion.

## 2026-11-03  --  Converted Guide provenance (Story 9.2; technical review pending)

Store schema/4 and content/2 preserve conversion provenance in the canonical locator frames and the twentieth metadata field. Converted Guide locators retain Markdown path/lines and raw source hash alongside `original` (input-derived source kind, original relative file and SHA-256, converter, worker, model identifiers, optional notes baseline and SHA-256, inclusive page/slide range). No anchors are fabricated. Runtime `catalog-runtime/4`, ingestion recipe `javadoc-lexical/4`, and lexical format/2 invalidate incompatible builds and indexes: rebuild from frozen Markdown; no migration or deletion of existing builds. Identity/1 and guide/1 remain unchanged.

The six read-tools/2 tools remain unchanged. Search accepts optional `sourceKind: guide|pdf|slide-deck`; results and relationship summaries expose it (null for non-guides). Guide citations expose original provenance. Labelled informal notes remain NOTE blocks and use a separate lexical field weighted 0.2 relative to prose; exact-symbol priority remains. Per-file guide reports add sourceKind and originalSource. The context/1 file bundle is unchanged; section/provenance/notes metadata is derived separately from verified retained Markdown for Story 3.9. Extraction does not imply analysis, approval or enrichment completion. These format/interface changes await technical owner review in sign-offs.json.

## 2026-11-02 — Offline contextual preparation (technical review pending)

Add `context/1` and `analysis-package/1`, self-contained hash-verified source bundles, bounded evidence reads, candidate contextual associations, and separate approval-binding validation. These formats require fresh technical review; existing ratification does not authorize them. [Contextual preparation](contextual-preparation.md) defines profiles, identities, limits, synthetic/adverse examples and replay/rebuild policy. Runtime identity/1, schema/3, read-tools/2, exact-proof rules and six MCP tools are unchanged. Publication and trusted operator approval remain later work.

Before review, `analysis-package/1` claims gained a required `apiMentions` array (token plus evidence), included in the output and evidence digests, so compiled explanations can link to exact API records in both directions. The fixture known answer changed to `4d7c5f20…24dc`.


## 2026-11-02 — GUIDE records and guide links (Story 3.5)

Additive: `recordType` gains `GUIDE` (common.schema.json, get_relationships node summaries, where a `GUIDE` node has a null `kind` like an `EXAMPLE`). Guide records come from the `.html` and `.md` files under `--guides` that match a glob in `guides-allowlist.txt` at that root; without the file no guide is read. Each record is one section: an article preamble or `sect1` (split at `sect2` when over the payload limits), or one `## ` section of a converted deck. It has no SDK symbol, one payload section whose locator equals the record locator, and cites `relativePath`, the heading `anchor` (HTML only, never invented) and `section`, plus markdown `lines`. Identity is `guide/1` over product, SDK, path and section key (heading id, or heading text for markdown; empty for the preamble). Names in a section resolve against the catalog without guessing: exact ones become `SEE_ALSO` edges from the guide record, with evidence `link <href>` or `name <token>` in the edge identity; every verdict, including ambiguous and unresolved, is stored as reference evidence with the guide record as source. Validation accepts a guide source only for `SEE_ALSO` and only with non-empty evidence. The ingestion report gains an optional `guides` object (allowlist found or not, files selected/skipped/failed, sections stored/failed, exact/ambiguous/unresolved names, per-file entries). Store schema/3 is unchanged (no new tables or columns); existing builds stay valid. Clients that reject unknown `recordType` values must accept `GUIDE`. Recorded in sign-offs.json as an additive exemption, pending owner review, rather than a read-tools version bump.

## 2026-10-29 — Relationship node summaries

Additive: `get_relationships` responses gain `data.nodeSummaries`, one entry per `data.nodes` key in the same order. Each entry carries `key`, `recordId`, `recordType`, `kind` (catalog element kind; null for examples), `signature` (stored Javadoc signature, or the example display name), `summary` (first sentence of the stored description, or the example `summary` block) and the record's citation `locator`. Signature and summary are length-capped (512 and 300 characters); full documentation bodies stay in `get_record`. Values come only from the pinned build's stored catalog rows, knowledge records and first documentation section; a node with no stored record keeps a summary whose record fields are null, and a record with no stored sections has null signature and summary. `data.nodes`, edges, the request schema, traversal limits, paging and cursor binding are unchanged; each summary lookup charges request work. Store schema/3 is unchanged and existing builds stay valid. Clients that reject unknown response properties must accept `nodeSummaries`. Recorded in sign-offs.json as an additive exemption, pending owner review, rather than a read-tools version bump.

## 2026-10-28 — Example links (Story 3.2)

`USES_TYPE`, `CONSTRUCTS` and `CALLS` edges are now produced, with an `EXAMPLE` record as source and a catalog symbol as target. The edge `evidence` column carries `L<line> <token>` and is part of the edge identity, as the column was reserved for. Validation accepts an example source only for these three types and only with non-empty evidence. In `get_relationships`, example nodes and edge `sourceId`s are example record IDs, and a `seed` may be an example record ID. Request and response schemas and store schema/3 are unchanged; existing builds remain valid.

## 2026-10-23 — EXAMPLE records (Story 3.1)

Additive: `recordType` gains `EXAMPLE` (common.schema.json). Example records come from `--samples` `.java` files: one per declared type (whole-file or nested-type source) and one per method/constructor of at least three lines. They have no SDK symbol, cite `relativePath` plus `lines`, carry the code as a `CODE` block labelled `source`, and use identity `example/1` over product, SDK, path, type and member signature. Store schema/3 is unchanged (no new tables or columns); existing builds stay valid. Clients that reject unknown `recordType` values must accept `EXAMPLE`. Recorded in sign-offs.json as an additive exemption, pending owner review, rather than a read-tools version bump.

## 2026-10-23 — get_relationships, check_symbols and index_status served

The three remaining read-tools/2 tools are now served over MCP and the CLI `query` command; request and response schemas are unchanged except one correction: `index_status.data.schemaVersion` was `const 1`, which contradicted the ratified store schema/3, and is now an integer of at least 1. Relationship edges report canonical symbol keys as `sourceId`/`targetId`. A `seed` may be a canonical key, a catalog record ID or a resolvable symbol name.

## 2026-10-23 — Technical ratification

Owner (eric) ratified identity/1, schema/3 with the docs/contracts JSON schemas, and read-tools/2 as implemented on master `12b1ba5`. The dependent-story gate in sign-offs.json is open. From here on, changes to these contracts need a version bump and an entry here (or a reviewed exemption). Story 10.1 evaluation acceptance is still not run. Earlier "ratification pending" notes in this file and in the verification docs are historical.

## read-tools/2 — 2026-10-21 — policy approved, technical ratification pending

Breaking interface change: remove conflated request sdkVersion; add optional targetSdkVersion context and independent optional sourceSdkVersion filter. Responses echo nullable target context and declare actual pinned source SDK/build, with per-content citations matching that source. Default source selection remains bounded and deterministic; no retrieval/MCP handler or source registry is implemented. Missing target documentation does not block available evidence or imply API absence. Exact matches prove cited-source identity only. Notices require concrete, cited target-relevant change evidence; mismatch alone produces no automatic warning. Explicit GENERAL applicability preserves governance without imposing a target restriction.

read-tools/2 changes catalog-runtime/1 and complete build identity; rebuild old runtime builds and reject stale cursors. Cursor-binding/2 includes optional target independently from source/build. SQLite schema/1, identity/1, symbol:1 and source-specific record/edge IDs remain unchanged. Portable runtime known answers were recomputed independently; prior read-tools/1 snapshot hashes below and in historical verification are not current v2 claims. The user approved this guidance policy only; schema/identity/interface technical sign-offs remain pending.


## v1 - 2026-10-21 - technical ratification pending

Breaking rebuild-only change from provisional schema 0 to SQLite schema 1; identity/1 record/edge domains and recoverable symbol:1 wire grammar; qualified parameter preservation and source-relative partial occurrence identities; complete portable build digests; content/1, javadoc-lexical/1, catalog-runtime/1 and knowledge-dependency/1 separation. Old stores are rejected unchanged before DDL.

Added optional-symbol knowledge/governance/applicability/dependency and durable section/block/locator/storage contracts; shared validation operations/reasons with persisted build metadata; manifest/report v1 and read-tools/1 schemas for all six read-only tools. Lexical operation no longer requires or hashes a model. Unsupported capabilities remain skipped and cannot simulate activation.

No reviewed exemptions are claimed. Human schema, identity and interface approvals remain pending in sign-offs.json. Synthetic checks do not establish evaluation acceptance or approval.

## v1 implementation-candidate edge-case corrections - 2026-10-21

Pre-binding error envelopes now explicitly permit paired null build/capability binding while successful responses require both. Added missing-build and unknown-SDK specimens. FOUND section content requires citations independently of snippets. Search mode defaults to LEXICAL with an explicit nonblank query; explicitly selected BROWSE permits an omitted/empty query and kind-only filters. Added positive/adverse schema checks for each case. This remains an unratified v1 candidate; no approval or product-handler behavior is implied.

Independent review corrections enforce complete persisted SDK-scope validation identically at CLI/startup and require practice/recipe governance independently of knowledge kind. Existing v1 semantics are preserved; focused and full cross-platform regression checks pass. Human technical ratification remains pending.

## 2026-10-21 — Story 2.9 scoped adoption

Adopt identity/1, DocumentationPayload, typed locators and bounded DocumentationStore for API persistence. schema/2 adds atomic catalog/knowledge/document/section storage, rejects older stores unchanged, and versions javadoc-lexical/2 and catalog-runtime/2. Production capabilities add api-documentation; read-tools/2 guidance is unchanged. Interface, evaluation and release sign-offs remain pending.

## 2026-10-22 — Story 2.10 structured documentation implementation

Rebuild-only schema/3 moves the documentation foreign key to knowledge_records and adds explicit PACKAGE/OVERVIEW narrative kind metadata. Narratives reuse narrative/1 source-specific IDs and have no symbol or API catalog row. API identity/1, content/1, existing block DTO wire shape and read-tools/2 guidance remain unchanged. javadoc-lexical/3, catalog-runtime/3, javadoc-parser/3 and schema/3 toolchain components invalidate incompatible builds; declared capabilities add narrative-documentation and structured-documentation.

Owned paragraphs, whitespace-preserving code, homogeneous simple nested lists, rectangular column-header tables, labeled notes and offline href provenance persist through production ingestion. Unrepresentable shapes report PARTIAL_UNSUPPORTED and preserve HTML evidence where ownership is known. Unknown/ambiguous/empty narrative ownership reports issues. Coverage reconciliation, search, MCP and lifecycle handlers remain outside this story; technical human ratification and private-corpus acceptance are not claimed.


## 2026-10-22 — Story 2.11 reconciled ingestion report and audit

Report/2 replaces deferred coverage placeholders with disjoint page dispositions and source-specific
logical record/assembled-section totals. Coverage/1 sidecars bind accounting to build, SDK, input,
recipe and runtime and are atomically written before checkpointing. Missing evidence stays
unavailable; fail-fast resume honors the configured failure policy. Source reads and filesystem
traversal have finite admission before materialization.

The optional inventory/1 audit compares independent expectations with actual structured payload
bytes, parent associations and canonical metadata under bounded read-only access. Private mode
requires explicit attestations before opening protected inputs. Schema/3, identity/1, content/1
and read-tools/2 remain unchanged; this execution does not supply pending technical ratification.
