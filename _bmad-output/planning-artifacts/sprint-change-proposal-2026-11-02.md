---
title: Context-aware ingestion of guides and sample applications
date: 2026-11-02
status: approved
review_mode: batch
planning_application: applied
implementation_application: not-applied
scope_classification: moderate
---

# Sprint Change Proposal — Context-aware ingestion

The ingestion workflow should retain what guides teach and how sample applications implement concepts across files, alongside their original content and exact API references. Use a configurable paid coding agent or local/self-hosted LLM for that analysis, then validate and store its output in the existing backend. The webpage is out of scope. Docling conversion is already implemented and is reused.

The owner selected batch review and approved this complete proposal on 2026-11-02 (“alright lets go”), including corpus-owner batch review before generated explanations become active. Planning amendments are now applied to PRD, architecture, epics, tracker, roadmap and context handoffs. Existing story statuses are preserved; 3.7–3.11 are backlog. No new technical schema is ratified, paid provider invoked or feature implemented by this amendment. OLD/NEW sections below are retained as decision history.

## 1. Issue summary

### Trigger and desired behavior

The trigger is a new owner requirement discovered while discussing ingestion, not a failed implementation story. The relevant completed foundations are Stories 3.1/3.2 (Java sample extraction and API linking) and 9.1 (Docling conversion). The current backlog adds guides, recipes and approved practices, but does not require a model to explain an application or connect concepts across related material.

The owner wants knowledge such as: “This application implements interactive selection using these cooperating classes and methods; this guide explains the mechanism; here are the supporting code and SDK references.” Merely recording that individual methods use particular APIs, or assigning a tag, does not satisfy that requirement.

Confirmed requirements from this chat:

- Ingestion is the feature. No webpage work is included.
- Related Java files must retain sample-application context. The existing sample directory/package layout normally supplies the grouping; preserve that structure rather than asking the model to invent groups.
- The backend must retain concepts and implementation explanations spanning files and APIs, not only per-symbol usage.
- Contextual enrichment belongs in the normal guide/sample ingestion workflow.
- A paid coding agent such as Codex or Claude is acceptable during analysis.
- A local/self-hosted provider through LiteLLM, Ollama or a similar endpoint must also be an option.
- Docling conversion is existing work, not a new feature to build again.

### Evidence and current baseline

| Evidence | Observation |
|---|---|
| [PRD vision](prds/prd-luciad-mcp-2026-08-20/prd.md#1-vision) | The goal is cited SDK facts, examples, approved practices and recipes for a coding agent. Contextual explanations support that goal. |
| [Sprint tracker](../implementation-artifacts/sprint-status.yaml) | 3.1, 3.2 and 9.1 are `done`; 3.3–3.6, 9.2 and 9.3 are `backlog`. These statuses remain unchanged. |
| [9.1 implementation spec](../implementation-artifacts/spec-9-1-docling-conversion.md) | Completed worker, pinned dependencies, tests and implementation commits are recorded. It produces frozen Markdown with provenance and page/slide markers. |
| `app/ingest-examples/src/main/java/com/luciadmcp/knowledge/ingest/examples/JavaExampleExtractor.java:36–84` | Extraction is per Java file, emitting type/member examples, source and comments. It does not produce an application-level conceptual explanation. |
| `app/ingest-examples/src/main/java/com/luciadmcp/knowledge/ingest/examples/ExampleLinker.java:36–55` | Links represent `USES_TYPE`, `CONSTRUCTS` and `CALLS`; they do not explain the purpose of a multi-file application. |
| `app/cli/src/main/java/com/luciadmcp/knowledge/cli/pipeline/IngestPipelineRunner.java:119–147` | Current production wiring handles Javadoc, relationships, Java examples, lexical indexing and validation. No model-analysis stage or guide producer is wired here. |
| `app/domain/src/main/java/com/luciadmcp/knowledge/domain/KnowledgeRecord.java:5–16` | Existing record/kind enums have no explicit application/concept/derived-explanation classification. Storage support must be designed rather than assumed. |
| `app/domain/src/main/java/com/luciadmcp/knowledge/domain/StandardBuildValidator.java:23–29` | Candidate/unapproved knowledge is rejected from active builds. New analysis must integrate with this policy explicitly. |
| [Contract approvals](../../docs/contracts/sign-offs.json) | Identity, schema and interfaces were approved on 2026-10-23; the dependent-story gate is open. Old “2.8 pending” wording elsewhere is historical drift, not evidence that current contracts are unapproved. New contract changes still need their own review. |

## 2. Impact analysis

### Epic and story impact

| Epic | Impact |
|---|---|
| 1 — Foundation | Preserve completed work. Forward orchestration/report/fingerprint changes belong to new stories. |
| 2 — Javadoc/contracts | Reuse exact catalog and source evidence. Version extensions through new Story 3.7; do not reopen completed 2.8 acceptance or invalidate its approval history. |
| 3 — Samples/guides/knowledge | Main owner. Preserve 3.1/3.2; extend prospective 3.3–3.6 handoffs and add 3.7–3.11. |
| 4 — Retrieval | Add indexing/search coverage for approved contextual knowledge in 3.10. Preserve completed exact/BM25 behavior and keep vectors deferred. |
| 5 — MCP | Integrate new content through the existing six tools in 3.10. Version affected content/relationship schemas; no seventh tool or reactivation of 5.3d. |
| 6 — Lifecycle | Extend shared validation, reports and capability compatibility for contextual outputs in 3.7/3.10/3.11. Preserve immutable activation, rollback and backup work. |
| 7 — Agent guidance | Explain how to retrieve contextual explanations and distinguish them from verified API facts; include in 3.10. Citation completion remains 7.2. |
| 8 — Packaging | Document separate preparation and offline compilation/serving. No coding-agent client, credential or model-server dependency in the serving image. |
| 9 — Document conversion | 9.1 stays done. 9.2 still ingests converted material; 9.3 still packages Docling. Analysis consumes 9.1 output without altering the converter or creating Training records. |
| 10 — Evaluation | Add extraction-only versus context-enriched comparisons and analysis cost/coverage metrics. Preserve held-out isolation and external compile/test. |

No epic is removed, renumbered or rendered obsolete. Extend Epic 3 rather than create a parallel knowledge product or new tracker.

### Artifact conflicts

- **PRD:** F1/FR-1–3 currently describe zero-egress, model-free ingestion; §5 excludes a separate LLM without distinguishing build-time analysis from runtime generation. F4 lacks application/concept synthesis. FR-17/21–24/31/45 need forward coverage for generated explanations and their evidence.
- **Architecture:** AD-2/9/10/16/17/25/31 need explicit preparation boundaries, config ownership, generation fingerprints and trust handling. AD-28 continues to govern Docling unchanged. AD-29's governed technique tags are not a substitute for explanations.
- **Epics/tracker:** New stories and dependencies are needed. Completed statuses are preserved; no planning edit marks implementation done.
- **Roadmap:** Must distinguish completed conversion from pending converted-guide ingestion, and add contextual analysis to content delivery.
- **UX:** Not applicable. No UX artifact was found in planning; the owner removed the webpage from scope.
- **Specs/contracts:** No separate planning SPEC was found. Relevant implementation specs are existing evidence; frozen completed-story intent remains unchanged. Future schema/identity/tool changes need version/changelog and fresh technical review.

### Technical implications

Reuse JavaParser/JSoup extraction, the Javadoc catalog, SQLite, Lucene, shared validation and six read-only MCP tools. Add preparation/analysis adapters and a common frozen output format. A paid-agent adapter and an HTTP LLM adapter need different execution mechanisms; they share the knowledge contract, not an assumed identical vendor API.

Do not infer that a paid account supports unattended programmatic access. Concrete adapter invocation, authentication and supported execution modes must be verified during implementation; unavailable modes produce explicit capability errors.

Multi-file explanations need multiple evidence references. A single existing primary source locator is not sufficient on its own. Define additional evidence associations and bounded reads rather than flattening every citation into one guessed source location.

External APIs mentioned by samples may be retained as cited context. Exact verification applies only to indexed catalog evidence. This does not add multi-SDK catalog merging or certify unindexed third-party APIs.

## 3. Recommended approach

**Direct adjustment, moderate scope:** add five cohesive stories to Epic 3 and amend affected forward acceptance/handoffs. Effort is **high** relative to a parser extension because it includes contracts, provider execution, generation quality, persistence and retrieval. Risk is **medium-high**, primarily unsupported explanations and incomplete application context. Calendar duration is not estimated without a corpus pilot, provider measurements and capacity. No rollback is recommended.

| Option | Decision | Reason |
|---|---|---|
| Extend current ingestion/backend | Recommended | Reuses existing extraction, evidence, search and lifecycle foundations. |
| Revert sample parsing or Docling | Reject | Both supply necessary source evidence; reverting does not solve conceptual understanding. |
| Replace the project with a model answering live questions | Reject | Adds runtime generation/provider dependence and loses the frozen-knowledge goal. |
| Keep enrichment as an optional unrelated utility | Reject | Does not satisfy the owner's requirement that guide/sample ingestion produces contextual knowledge. |
| Introduce the webpage, vectors or a graph database | Reject for this change | None is required for stored explanations and relationships. |

### Proposed end-to-end workflow

1. **Prepare inputs:** reuse Docling for PDF/PPTX when conversion is needed; written guides and Java sources enter directly. Preserve source/section/page/line provenance.
2. **Extract facts and context:** reuse catalog and AST parsing; preserve sample directory/package hierarchy as the default basis for application grouping, with a bounded source inventory, document hierarchy and related-file evidence. Overrides are an exception for genuinely unclear layouts or shared utilities.
3. **Analyze:** the selected provider reads the authorized evidence package, explains concepts/implementations and proposes source-backed links. Guides are interpreted with document context; samples with application context; cross-material associations require evidence.
4. **Validate and freeze analysis:** validate shape, source hashes, referenced IDs/ranges, scope and API-reference resolution. Record provider/model or agent identity, prompt/recipe version, coverage, limitations, usage/cost where available and the output hash. Generated interpretations remain distinguishable from extracted facts.
5. **Review and compile:** apply the proposed approval policy below, then compile accepted analysis into canonical backend records/relationships. Original source content remains separately accessible.
6. **Index and activate:** index through existing ports, run shared validation and publish a new immutable build. Serve saved knowledge through the six tools without provider calls.

This is one normal operator workflow with durable intermediate artifacts. It is not a requirement to place Python, paid-agent clients or network calls inside the existing Java ingest process. The workflow can pause for review and resume without repeating successful model work. Exact command spelling and process placement are design decisions in 3.7/3.11.

For guides and samples, the new standard workflow requires contextual analysis. Missing credentials, provider failure, skipped files, stale outputs or unapproved analysis cannot be hidden behind an “ingestion complete” status. An explicitly named extraction-only diagnostic mode may remain, but it must report that contextual ingestion is incomplete. Existing Javadoc-only ingestion and lexical serving remain model-free.

### Approved governance default — batch publication review

Generated explanations are initially candidate interpretations. Structural/citation validation does not establish semantic truth. The corpus owner may approve a batch of frozen explanations before activation; no per-file UI is required. Approval records identify the output digest, owner and evidence. Rerunning analysis or changing its supporting source invalidates approval for that output. Active explanations carry a distinct derived classification and generation provenance; they are not `AUTHORITATIVE_FACT` merely because the source was official. Practice/recipe approval remains explicit and cannot be assigned by the model.

The owner approved the complete proposal after an explicit question including batch review before publication. This retains the current no-autonomous-promotion rule. Automatic publication would require a subsequent explicit trust-policy amendment.

### Delivery order and MVP impact

- Start with 3.7 contracts/application grouping and the 3.5/9.2 source-ingestion path; reuse completed 3.1/3.2/9.1.
- 3.3 approval metadata can proceed alongside provider work. Finish 3.8 provider adapters, then 3.9 grounded analysis, 3.10 stored retrieval and 3.11 the complete resumable workflow.
- Deliver one representative multi-file sample and one guide/converted-document path end to end before broad corpus expansion. All required provider options must pass the common contract before feature completion.
- Existing 3.4/3.6 practices/recipes consume reviewed outputs where appropriate; generated descriptions are not automatically recommendations or best practices.
- Preserve the owner's content-before-remaining-hardening priority. Existing lifecycle correctness is not bypassed; final release hardening/packaging gates remain required.
- 10.1 precedes ranking/prompt tuning against evaluation material or outcome claims, per the later usable-first ordering. Synthetic feature construction need not wait for a held-out benchmark.

This expands near-term content scope and moves the content-completion date later. It does not erase the delivered Javadoc/sample MVP or change its past acceptance. Full enriched-ingestion acceptance now includes meaning/context, not just successful parsing and symbol linking. NFR-6/7 remain targets for deterministic compilation; preparation/model-generation time, peak memory, retries and monetary cost are reported separately and end-to-end, with no implied eight-hour guarantee for remote agents.

## 4. Detailed change proposals

The following OLD excerpts are literal current text or explicitly labeled summaries. NEW text is proposed, not yet applied.

### P01 — PRD: clarify goal, workflow and model boundary

**Locations:** §1 vision, §2.3 UJ-2, F1/FR-1–3, §5 non-goals, §6 scope, NFR-11/13 and SM-9.

**OLD (vision excerpt):** “A Luciad-first offline knowledge layer gives a coding agent version-scoped SDK facts, cited examples, approved practices and recipes.”

**NEW:** “A Luciad-first knowledge layer gives coding agents version-scoped SDK facts, cited examples, application context, source-grounded concept and implementation explanations, approved practices and recipes. Knowledge preparation may use an operator-selected paid coding agent or local/self-hosted LLM. Frozen inputs compile into immutable builds; serving remains offline and never invokes an analysis provider.”

**OLD (FR-2 excerpt):** “Preserve ordered catalog → relationships → selected examples/curated records → lexical index → validation → atomic activation and staging-only checkpoints.”

**NEW:** “The normal guide/sample workflow prepares source material, extracts catalog/content evidence, establishes application/document context, runs contextual analysis through the selected provider, validates/freezes and obtains required approval for its output, then compiles records/links, indexes, validates and activates an immutable build. Each phase has explicit completion and resumable state. Extraction-only diagnostics never claim contextual-ingestion completion. Javadoc-only ingestion remains available without a model.”

**OLD (non-goals excerpt):** “No compilation/execution of generated apps or ingested samples, SDK JAR lookup, Maven/Gradle execution against samples, server-side generation, package hosting, separate LLM, external vector/graph database, new runtime or semantic-web platform.”

**NEW:** “No compilation/execution of ingested samples or generated apps in this workflow, SDK JAR lookup, sample Maven/Gradle execution, runtime answer generation, package hosting, additional runtime database or semantic-web platform. Provider-backed analysis is permitted only in preparation; it is not part of MCP serving or deterministic offline compilation.”

**NEW boundary text for FR-1/NFR-11/SM-9:** “The integrated preparation workflow may contact the explicitly configured analysis provider, including a paid service or local endpoint. Docling conversion and deterministic Java compilation/validation/serving retain their offline boundaries. Provider access is explicit, has no silent cloud fallback, and is not configured by MCP requests. Offline tests cover the compiler and serving paths; local-only preparation is tested without external egress. Online-provider preparation is separately labeled and measured.”

**NEW reproducibility clarification for FR-3/NFR-13:** “Replaying identical frozen source and analysis artifacts yields identical logical compiled output. Fresh LLM generation is not promised byte-identical. The build binds source, analysis-output, recipe and approval digests; changed relevant inputs invalidate cached analysis/approval and cannot reuse stale completion.”

**Rationale:** Allow both requested provider choices without silently relaxing runtime safety or claiming deterministic model generation.

### P02 — PRD: add contextual knowledge requirements

**Location:** New F12 after F11. Reserve new FR-51–55; do not reuse FR-37 or the retired training IDs.

**OLD:** No contextual-analysis feature or FR-51–55.

**NEW:**

- **FR-51 — Application/document context:** Preserve sample directory/package hierarchy and derive application grouping and file membership from that existing structure by default, without model-generated regrouping. Retain relevant entry points/resources and document hierarchy in a bounded inventory. Do not treat every Java package as a separate application: preserve nested packages within their sample root and distinguish shared utilities. Permit owner overrides only where structure is unclear; report partial or ambiguous membership.
- **FR-52 — Grounded contextual analysis:** Normal guide/sample ingestion produces concept descriptions and explanations of implementations/procedures across relevant sections/files and APIs. Each substantive claim links to evidence with stable source IDs, hashes and typed locators. Preserve original material separately; unsupported claims or insufficient context are explicit outcomes.
- **FR-53 — Configurable providers:** Support a paid coding-agent execution adapter and local/self-hosted LLM endpoint adapters, including LiteLLM/Ollama configurations. All emit one versioned output contract. Operator settings own provider/model/endpoint, credential references, input scope and bounded concurrency/time/token/cost/retry controls where supported. No implicit provider substitution or runtime provider dependency.
- **FR-54 — Derived-knowledge lifecycle:** Retain analysis provenance, evidence associations, scope, review state, input/recipe/output digests and stage outcomes. Validate structural evidence independently of generated text. Candidate interpretations remain outside active stores until explicit approval under the adopted policy. The model cannot declare an API exact, approve a practice or activate a build. Resume/replay uses frozen artifacts and invalidates stale analysis when relevant inputs change.
- **FR-55 — Stored retrieval:** Approved contextual knowledge and application/concept/evidence associations are stored in the existing canonical backend and indexed for existing `search_knowledge`, `get_record` and `get_relationships`. Bound multi-source evidence and traversal; expose derived provenance and honest coverage. Serving requires neither credentials nor the original model. Exact API lookup/checking behavior stays unchanged.

**Acceptance examples:** A two-file sample receives one correct application group and a cited cross-file implementation explanation; unrelated nearby files are not silently merged. A guide and a matching sample can be associated with cited evidence, while a similarly named but unrelated sample is not asserted to implement it. An unsupported model claim, forged line range or stale source hash is rejected or explicitly withheld, not activated as fact.

### P03 — PRD: preserve and connect existing content requirements

**Locations:** FR-12–15/17/21–24/31/35/36/39/40/42/43/45; scope and coverage maps.

**OLD (summary):** Parsed examples and selected guides are linked to APIs; recipes/practices are explicitly governed; broad tags and `search_concepts` are deferred; PDF/PPTX conversion feeds Guide records.

**NEW additive text:** “FR-51–55 add application/contextual knowledge without replacing source records, exact API-reference resolution or practice governance. Guide analysis uses the surrounding permitted document context and preserves procedural order and caveats. Converted material retains 9.1 provenance/page-slide markers and the existing distinction between notes and source slide content. Contextual relationships use a separately versioned family, not inferred values in the governed technique-tag field. Broad vocabulary/vector search/extra concept tools remain deferred. Original material coverage and analyzed/approved/rejected/failed coverage are reported separately.”

**Rationale:** Enrichment cannot erase source material, rebrand notes as official guidance or silently reactivate unrelated deferred features. The current all-PDF/PPTX input decision remains intact; analysis selection must report unsupported or incomplete material, not conceal it.

### P04 — Architecture: add contextual preparation boundary and data flow

**Locations:** System Structure; AD-2/9/10/16/17/25/31; new AD-37; Consistency Conventions; dataflow/ERD; capability map.

**OLD (AD-2 excerpt):** “No component opens any other server socket or connects to an external data/model service.”

**NEW:** “The serving appliance and deterministic compiler retain embedded engines and no external model-service dependency. A separate preparation adapter may invoke the explicitly configured coding agent or local/self-hosted/remote LLM endpoint. No model process is started by serving and no endpoint/credential is accepted from MCP requests.”

**NEW AD-37 — Contextual knowledge preparation:** “The normal guide/sample ingestion workflow includes bounded analysis over extracted source/application/document context. Adapters produce a shared, versioned frozen analysis package containing evidence-backed explanations, proposed associations, source/recipe/provider metadata and coverage. Analysis is separate from deterministic compilation; compilation verifies evidence, governance, identity and compatibility before writing canonical records. Candidate outputs cannot mutate active data. One workflow reports preparation, review, compilation and activation separately.”

**Related amendments:**

- AD-9 distinguishes permitted provider preparation from offline compiler/serve/Docling paths; local endpoints are explicit, not an excuse for unrestricted egress.
- AD-10 retains no sample compilation/execution. Paid coding-agent tooling is constrained to reading authorized inputs and emitting artifacts, without running sample code or modifying the corpus/live database.
- AD-16 keeps `application.yaml` as serving config. Preparation has a separate documented operator configuration with credential references; secrets are not written into prompts, artifacts, manifests or logs.
- AD-17/25 define the preparation-to-build identity/checkpoint handoff. Freeze outputs before final compiled-build identity is sealed; do not key a package by the final build ID if that ID itself depends on the package. Preserve coordinator-owned staging and immutable publication.
- AD-31 adds an explicit derived-explanation classification and evidence associations, distinct from source facts and approved practices. Exact enum/DDL and approval transitions are frozen in 3.7, not invented by an adapter.
- AD-28 stays unchanged: completed Docling conversion produces the same frozen guide Markdown.

**Diagram changes:** Add source preparation/Docling → extracted evidence + application/document inventory → configured analysis provider → frozen candidate package → evidence/review checks → canonical store → Lucene → shared validation → immutable build. ERD gains application membership, conceptual/implementation associations and multiple evidence references for derived explanations. Keep source SDK/build isolation; no generic cross-SDK framework or second database.

### P05 — Epics: amend prospective stories and preserve done work

| Story / section | OLD | NEW | Rationale |
|---|---|---|---|
| Epic 3 summary | Selected examples, recipes, guides and practices | Add application context and grounded contextual knowledge; 3.7–3.11 own extensions | Assign a single content owner. |
| 3.1 / 3.2 | Completed extraction/linking | Preserve text/status; new application grouping and analysis are forward work | Do not rewrite completed acceptance. |
| 3.3 acceptance | Governed quality/approval metadata; no inferred approval | Add reviewed batch-output approval metadata and explicit derived/candidate states under 3.7 contracts; analysis never approves itself | Preserve trust boundary with model-generated content. |
| 3.4 / 3.6 acceptance | Compile explicitly approved recipes/practices | Add that analysis may propose source-backed drafts, but existing explicit recipe/practice approval and dependency rules still apply | Interpretation does not establish best practice. |
| 3.5 acceptance | Allowed sections, source/locators, hashes and API links; accepts 9.1 Markdown | Add a bounded document-context export/handoff to 3.9 and preserved notes/source-kind distinctions; extraction alone is not enriched-workflow completion | Supply contextual input without making the parser call a model. |
| 9.1 | Done converter | No change | Reuse implementation. |
| 9.2 acceptance | Converted sections become cited, linked Guide records | Add handoff of the same sections and provenance to the contextual workflow; source conversion need not rerun for analysis-only changes | Separate conversion, source ingestion and interpretation outcomes. |
| 9.3 | Package offline Docling worker | No new analysis-provider responsibility | Avoid conflating two different workers. |
| Existing 4.x/5.x completed slices | Existing exact/search/relationship capabilities | New contextual integration belongs to 3.10, with versioned extension and regression coverage | No reopening or false completion of broad pending acceptance. |
| 6.1/6.2/6.4/6.5 future acceptance | Shared validation, profiles, backup, diagnostic reports | Include contextual package/output digests, approval/compatibility and preparation/compile outcome distinctions | All load paths apply the same policy. |
| 7.1/7.2 future acceptance | Six-tool guidance and citations | Add multi-source explanation evidence and the interpretation-versus-API-proof distinction | Consumers must understand the new knowledge correctly. |
| 8.1–8.3 future acceptance | Offline image/bundle/headless CLI | Keep preparation dependencies/credentials out of serving; document frozen-output transfer, replay and complete workflow status | Enriched knowledge serves offline. |
| 10.1/10.2/10.3 future acceptance | Controlled task trials/costs | Compare extraction-only and enriched builds; assess cross-file grounding, unsupported claims, coverage and model/build cost; freeze generation recipes before trials | Measure the intended improvement without tuning to gold. |

### P06 — Add Story 3.7: Preserve application context and freeze contextual contracts

**OLD:** No story.

**NEW:** As a corpus owner, I want related source files and document sections represented with stable context and a versioned analysis contract, so providers can explain a complete implementation without losing evidence.

**Acceptance:**

1. A synthetic corpus with two structurally separated sample roots, nested Java packages and a shared helper preserves the directory/package hierarchy and derives application membership deterministically, without a model call. Nested packages stay within their sample application; shared helper-use links do not merge applications. Overrides and ambiguous/incomplete layouts are represented as exceptions.
2. Bounded source inventories retain application entry points/resources when evidenced, document hierarchy, stable source-record references and content hashes. No builds, SDK JAR solving or sample execution.
3. Define application/concept/explanation entities, derived-versus-fact classification, multiple evidence locators, analysis package/manifest/report, identity/content/recipe digests and candidate/approval transitions. Define bounds and handling for missing/unsupported context.
4. Review/version schema, identity, dependency/relationship-family and affected six-tool contracts; record migration or rebuild policy and new technical sign-off. Preserve existing SDK relation semantics and FR-37 reservation.
5. Tests distinguish supported structural evidence from semantic interpretation and reject invalid cross-source links/locators. Membership-only MVP is usable through bounded backend records before model generation lands.

**Dependencies:** Completed 2.8/3.1/3.2; existing contract approvals are baseline, not approval of this extension. **Coverage:** FR-51/54/55; AD-3/12/15/17/22/31/32/37.

### P07 — Add Story 3.8: Run configurable analysis providers

**OLD:** No story.

**NEW:** As a corpus owner, I want paid coding-agent and local/self-hosted LLM options, so I can choose cost, privacy and hardware without changing the stored knowledge format.

**Acceptance:**

1. A verified paid coding-agent adapter and endpoint adapter configurations for LiteLLM/Ollama emit the same 3.7 contract. Support is demonstrated per adapter, not inferred from a provider name.
2. Operator config selects provider, model/agent, endpoint and credential reference with explicit input scope and finite concurrency/time/retry/output limits. Cost/token ceilings are enforced where measurable; unavailable usage estimates are labeled unknown and cannot be called a guaranteed spend cap.
3. Authentication failure, missing local model, connection failure, invalid structured output, timeout and budget exhaustion yield explicit per-work-item outcomes. No hidden fallback from local to paid or substitution of model/provider.
4. Agent execution reads authorized material and writes only preparation outputs; it cannot compile/run samples, edit the corpus, activate a build or write the live database. Endpoint adapters never accept these settings through MCP.
5. Unit/contract tests use fakes; operator-run integration smoke verifies each supported adapter with synthetic material. Ordinary tests incur no paid calls and do not upload proprietary fixtures.

**Dependencies:** 3.7. **Coverage:** FR-53/54; AD-9/10/16/37.

### P08 — Add Story 3.9: Produce grounded concept and implementation knowledge

**OLD:** No story.

**NEW:** As a coding-agent user, I want guides and sample applications interpreted together with their context, so stored knowledge explains what they teach and how implementations work across files and APIs.

**Acceptance:**

1. A multi-file sample produces an application explanation, concept implementations, roles of cooperating components and ordered interaction where supported, each linked to specific retained evidence.
2. A guide analysis retains procedures/prerequisites/caveats and section context; converted guides retain page/slide references and notes distinctions. A concept can connect a guide explanation and a sample implementation when evidence supports the association.
3. Analysis consumes the application grouping established from source layout rather than inventing or replacing it. It preserves uncertainty and partial context; similar names or model confidence alone cannot establish behavior, best-practice quality, compatibility or exact API identity.
4. API names are checked through the deterministic catalog path; ambiguous/unresolved/third-party references remain explicit. Unsupported claims and invented locations are withheld/reported, not silently accepted.
5. Define and exercise a small synthetic expected-concept/evidence rubric including negative cases. Measure semantic grounding as well as valid JSON. Production evaluation follows 10.1 and does not expose held-out answers to the analyzer.
6. Output is frozen with input/recipe/provider metadata and coverage. Failed units can be resumed without repeating successful unchanged work; source/prompt/model changes invalidate relevant cache entries.

**Dependencies:** 3.7/3.8; 3.5 for guide inputs; 9.1/9.2 for converted-guide end-to-end acceptance. Sample-only development can start first. **Coverage:** FR-51–54; AD-4/7/15/30/31/34/37.

### P09 — Add Story 3.10: Store and retrieve contextual knowledge through the six tools

**OLD:** No story.

**NEW:** As a coding agent, I want approved contextual explanations linked to source code, guides and exact APIs in the existing backend, so I can retrieve an implementation rather than reconstruct every application from isolated snippets.

**Acceptance:**

1. Compile reviewed frozen packages through domain ports into canonical SQLite records/evidence associations and Lucene projections, preserving original content and explicit derived provenance. Candidates/unapproved/stale packages cannot enter the active build.
2. A conceptual query finds the explanation; `get_record` returns bounded explanation/evidence sections; `get_relationships` traverses application membership and concept/implementation/evidence associations under a separately versioned family.
3. A derived explanation and its source evidence remain retrievable after the provider is stopped and input directory removed. Serving needs no provider credentials or model weights.
4. Multi-source evidence is complete within declared scope and paginates honestly; exact API proof, source/version isolation, result caps and unknown/ambiguous safety do not regress.
5. Shared validation/compatibility rejects unsupported schema, corrupt/missing evidence and invalid approval on activation, startup, reload and other supported entry routes. Update guidance and contract changelog with the feature.

**Dependencies:** 3.7/3.9; 3.3 approval metadata; existing retrieval/validation/tool foundations. **Coverage:** FR-17/21–24/31/45–47/55; AD-1/5/6/11/15/18/19/31/33/35/37.

### P10 — Add Story 3.11: Complete the resumable contextual ingestion workflow

**OLD:** No story.

**NEW:** As a corpus owner, I want normal guide/sample ingestion to coordinate preparation, analysis, review and compilation with truthful status, so complete ingestion means the backend contains usable contextual knowledge.

**Acceptance:**

1. One documented operator workflow runs the relevant preparation/extraction, provider analysis, evidence validation, review, deterministic compilation, indexing and normal build validation. It reuses Docling output and completed analysis rather than reconverting or rebilling unchanged work.
2. It pauses/resumes at review and interrupted phases with portable digests. Missing/stale analysis, provider errors, unapproved output and partial coverage cannot yield false full success or replace a valid active build with an invalid one.
3. The report distinguishes conversion/extraction/analyzed/validated/approved/compiled units, failure/skip reasons, actual context coverage and usage/time/cost availability. No success flag implies every source or concept was understood.
4. Required-enrichment completion policy and explicit extraction-only diagnostic behavior are tested. Javadoc-only workflows remain model-free and usable.
5. The final build incorporates frozen analysis and governance inputs in its recipe/content digests. Replaying frozen artifacts is deterministic without a provider; fresh generation may differ. Changed content/provider recipe cannot reuse stale approval or completion.
6. The representative sample-plus-guide flow works with a paid adapter and a local/self-hosted configuration; switching providers does not require a different backend representation. Tests include timeout, invalid evidence, stale-source rejection and recovery without duplicate records.
7. Document worker/compiler/serve boundaries, configuration, supported adapter modes, frozen transfer/replay and measured resource/cost behavior. No provider service is required by the serving image.

**Dependencies:** 3.8/3.9/3.10 and existing guide/conversion path. **Coverage:** FR-1–3/34/51–55; AD-5/9/16/17/25/33/37.

### P11 — Tracker, roadmap and context reconciliation after approval

**OLD:** Epic 3 ends at 3.6; roadmap lists guide parsing/conversion and governed practices without contextual analysis; no preparation dependencies.

**NEW tracker additions, all `backlog`:**

```yaml
3-7-preserve-application-context-and-freeze-contextual-contracts: backlog
3-8-run-configurable-analysis-providers: backlog
3-9-produce-grounded-concept-and-implementation-knowledge: backlog
3-10-store-and-retrieve-contextual-knowledge: backlog
3-11-complete-resumable-contextual-ingestion: backlog
```

Add the dependencies stated above under `delivery_dependencies`, preserving existing keys and done statuses. Update roadmap content order and Epic 3 summary; keep 9.1 done and 9.2/9.3 backlog. Add this dated owner amendment to PRD/epics/architecture and refresh their coverage maps and Epic 3/Epic 9 context handoffs. Do not migrate tickets, renumber epics, reactivate vectors/5.3d or change completed-story frozen specs.

Reconcile directly relevant stale “2.8 pending”/3.1/3.2/9.1 scheduling statements against the current tracker and contract sign-offs. Preserve historical quotes as dated provenance; do not manufacture new approval entries for new contracts. The forge brief is discussion provenance only, not a competing backlog; its earlier webpage decisions are superseded by the owner's explicit scope removal.

### P12 — Evaluation and resource-accounting amendments

**OLD (10.2 excerpt):** “Run unaided, exact+lexical, then relationship/example/practice treatments with the same agent/model/prompt/environment/limits except the intended treatment.”

**NEW additive text:** “Include extraction-only versus context-enriched knowledge builds as an explicit paired treatment. Freeze source inventory, analysis provider/model/recipe/output and approval state for each build. Measure explanation grounding, incorrect grouping, unsupported cross-material claims, retrieval usefulness and downstream task outcomes. Report preparation tokens/time/monetary cost, retries and coverage separately from query-time costs. Keep generation inputs away from held-out gold. A valid structured output or successful ingestion does not prove better answers.”

**Rationale:** Prevent wider scope or extra model spend from being mistaken for measured implementation value.

## 5. Implementation handoff

**Classification:** Moderate backlog reorganization with substantial engineering and targeted architecture/contract work. Core product goal, storage engines, serving model and tool names remain intact.

| Recipient / responsibility | Deliverable |
|---|---|
| Product owner / PM | Approve or revise this proposal, including reviewed publication default and revised content scope/order. |
| Architect / technical owner | Refine 3.7 boundaries, entities/evidence/identity, configuration, provider adapters and version/migration policy; approve the new contracts separately. |
| Backlog owner | Apply approved P01–P12 to PRD, epics, spine, roadmap, tracker and affected context files; preserve completed history. |
| Developer | Implement 3.7–3.11 in dependency order on feature branches, with cohesive verified commits and feature-owned tests. Verify actual paid-agent and local endpoint integration; no vendor support assumptions. |
| Corpus owner | Provide representative authorized material, resolve exceptional ambiguous layouts if needed, and approve frozen derived explanations under the adopted policy. Existing source structure supplies normal grouping. |
| Evaluation owner | Freeze development/held-out boundaries and compare enriched versus extraction-only treatments without tuning against gold. |

These are role responsibilities, not messages sent or agent sessions spawned. No handoff to an external person has occurred.

### Completion criteria

- A representative multi-file sample and guide produce source-grounded conceptual explanations stored in the backend, with correct application grouping and links to supporting code/API facts.
- Both paid-agent and local/self-hosted routes satisfy the same versioned output contract and have verified integration evidence.
- Normal guide/sample ingestion includes analysis; failures, partial results and review waits remain visible.
- Frozen outputs replay into the same logical build without provider calls; source/recipe changes cannot reuse stale outputs or approval.
- Existing six tools retrieve explanations, source material and relationships with bounded multi-source citations; serving remains offline and exact proof is preserved.
- Docling 9.1 remains done; 9.2/9.3 and other unfinished work are not falsely declared complete.
- No webpage, live answer-generation server, new graph database, embeddings requirement or inferred practice approval is added.

## 6. Checklist and approval record

| Checklist IDs | Status | Finding |
|---|---|---|
| 1.1 | [x] | New owner requirement; no failed triggering story. Foundations: 3.1/3.2/9.1. |
| 1.2–1.3 | [x] | Contextual knowledge gap and supporting code/planning/status evidence recorded. |
| 2.1–2.5 | [x] | Epic 3 extension; all remaining epic impacts assessed; additive sequencing; no rollback/renumbering. |
| 3.1–3.2 | [x] | PRD/architecture conflicts, data contracts and provider boundary documented. |
| 3.3 | [N/A] | Human UI excluded; no UX artifact required. |
| 3.4 | [x] | Reports, packaging, config, guide/context handoffs, governance and evaluation covered. |
| 4.1 | [x] | Direct adjustment viable; high effort, medium-high risk. |
| 4.2 | [N/A] | Rollback evaluated and rejected; completed foundations retained. |
| 4.3 | [x] | MVP/content scope expands; original goal and delivered MVP remain valid. |
| 4.4 | [x] | Direct adjustment selected with rationale and dependencies. |
| 5.1–5.5 | [x] | Issue, impacts, explicit edits, MVP effects and role-based handoff included. |
| 6.1–6.2 | [x] | Proposal checked against current tracker and approvals; no claims of implementation or outcomes. |
| 6.3 | [x] | Owner approved complete proposal and batch publication policy on 2026-11-02. |
| 6.4 | [x] | Applied approved planning edits; 3.7–3.11 added as backlog, completed statuses preserved. |
| 6.5 | [x] | Moderate-scope backlog/architecture handoff recorded; next work is 3.7 context/contracts alongside guide source work. No implementation dispatched. |

Review mode: **batch**. Complete proposal approved and planning applied on 2026-11-02. New technical schemas still require their own review/sign-off. Handoff: backlog owner/architect refine 3.7, then developer implements in dependency order; existing guide source work can proceed alongside it. No external message or implementation dispatch was performed.

### Planning application verification — 2026-11-02

- Parsed the tracker and document frontmatter with duplicate-key detection; checked that all dependency references exist and the dependency graph is acyclic.
- Compared against the pre-amendment Git baseline: all 76 existing tracker statuses and 27 completed story definitions are unchanged; exactly five new stories are backlog.
- Checked unique FR-51–55 definitions, local link targets, balanced fenced blocks and whitespace. No runtime tests were needed for this documentation-only amendment.
- Applied on `codex/contextual-ingestion-plan`. Source code, actual contract sign-offs and feature implementation remain unchanged. Next implementation entry point is Story 3.7; this workflow does not dispatch it.
