# Epic 3 Context: Selected Examples, Recipes, Guides and Practices

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

[Roadmap](../../docs/roadmap.md) for current capabilities and delivery order. [Sprint tracker](sprint-status.yaml) for Work Item states.

## Goal

Give coding agents cited Java examples, guides, approved practices and recipes, and reviewed
explanations of what guides teach and how sample applications work across files and APIs.

## Stories

- Story 3.1: Parse Java examples via AST
- Story 3.2: Link examples to catalog symbols
- Story 3.3: Apply governance-supplied quality and approval metadata
- Story 3.4: Compile workflow recipes and required knowledge links
- Story 3.5: Ingest selected guide sections for the proof
- Story 3.6: Compile approved engineering practices
- Story 3.7: Preserve application context and freeze contextual contracts
- Story 3.8: Prepare analysis with the current coding agent
- Story 3.9: Produce grounded concept and implementation knowledge
- Story 3.10: Store and retrieve contextual knowledge through the six tools
- Story 3.11: Complete the resumable contextual ingestion workflow

## Requirements & Constraints

- Never compile, build or run samples, and never solve symbols against SDK JARs. Complete sample source is preserved once; child records cite source ranges and reach the parent through bounded fetch.
- Application grouping comes from deterministic structural evidence, never from a model. Shared helpers do not merge applications; partial, ambiguous and unassigned membership stays explicit. Analysis explains the established grouping and may report grouping uncertainty, not replace it.
- Analysis covers multi-file samples (application explanation, concept implementations, component roles, ordered interaction where supported) and guides (procedures, prerequisites, caveats, section context). Converted guides keep page/slide references and the slide-versus-notes distinction. A concept may link a guide explanation to a sample implementation only when evidence supports it.
- Every substantive claim cites stable source IDs, hashes and truthful locators. Unsupported claims and invented locations are withheld and reported; missing context and partial coverage are explicit outcomes.
- Every claim lists the Luciad types/members it relies on as `apiMentions` (token as written plus evidence lines). The model never selects a catalog record; mentions resolve through the deterministic catalog path, and ambiguous, unresolved and third-party names stay explicit. An API-usage claim without any mention is reported as incomplete.
- Grounding is measured, not just JSON validity: a small synthetic expected-concept/evidence rubric with negative cases. Held-out evaluation answers are never exposed to the analyzer; outcome claims wait for formal evaluation.
- Generated explanations stay candidates outside active builds until the corpus owner approves a frozen batch bound to owner, evidence and output digests. Changed source or output invalidates approval. The analyzer cannot approve output, assign best-practice status, declare an API exact or activate a build.
- Practices and recipes need explicit governance, owner and SDK applicability; missing metadata grants no label or approval. Required recipe dependencies must resolve compatibly before activation. Analysis may propose recipe/practice drafts only.
- Stored explanations link to APIs in both directions: exact `apiMentions` become edges, inexact ones become explicit reference evidence, and an explanation inherits the exact API edges of sample records whose lines it cites. Relationship traversal from a type or member returns explanations about it, as it does samples and guide sections.
- Normal guide/sample ingestion is not complete until analysis, review and compilation finish. Provider errors, missing or stale analysis, review waits and partial coverage never report full success or replace a valid active build. Extraction-only diagnostics are labelled as such; Javadoc-only ingestion and lexical serving stay model-free.

## Technical Decisions

- Reuse domain-owned contracts, canonical SQLite, Lucene projections, the shared build validator and the six read-only tools. Contextual knowledge is exposed through search/fetch/relationships under a separately versioned contextual relationship family; no concept tool, extra tool names, runtime database, vectors or tag vocabulary.
- Preparation is the only phase that may involve a model. Owner rescope 2026-11-04: the user's current coding agent reads a frozen context bundle with explicit source-ID selection and writes a strict `analysis-draft/1`; the offline `accept-analysis` command validates it and saves an immutable digest-named candidate in the existing analysis-package contract. Java owns hashes, identity and metadata; operator provider/model labels are truthful assertions (`unknown` when not known). Agent restrictions are instructions, not a sandbox. Automated paid-agent and LiteLLM/Ollama adapters are deferred (requirements kept in deferred-work.md).
- Compilation, validation, serving and Docling stay offline. Provider settings and credentials are operator-owned preparation config, never MCP inputs, prompts, artifacts or logs. Analysis writes preparation artifacts only and never mutates the corpus or live store.
- Freeze source, analysis, recipe, provider and approval metadata before sealing the final build identity; use a preparation run identity to avoid circular package/build IDs. Replaying frozen artifacts is deterministic without a provider; fresh generation may differ. Source/prompt/model changes invalidate cached analysis and approval; failed units resume without repeating unchanged successful work.
- Preparation/review phase state lives outside sealed builds; compilation then uses coordinator-owned staging. Compilation re-verifies evidence hashes/ranges, scope, identity, approval and compatibility before canonical writes.
- Exact API identity comes only from the version-scoped catalog (example linking uses the fixed resolution ladder; only EXACT becomes a verified symbol). Third-party APIs may be cited context but stay unverified unless indexed. No multi-SDK merge.
- Serving needs saved records only: explanations and evidence remain retrievable with the provider stopped and inputs removed. Bounds, honest pagination/truncation, source/version isolation and unknown/ambiguous safety must not regress. Shared validation rejects unsupported schema, corrupt/missing evidence and invalid approval on every load route. New contextual schema/identity/relationship changes need versioning, a changelog entry and fresh technical review.
- Unavailable usage/time/cost metrics are reported as unknown, never as zero or a spend cap.

## Cross-Story Dependencies

- Load installed Java samples and HTML articles through the existing importers, then validate the
  build and publish a single owner-approved batch of linked explanations through the six MCP tools.
  Run the real coding task with those explanations available. Compare with direct file lookup and
  MCP source retrieval before expanding analysis across the full SDK.
- 3.9 depends on 3.7/3.8. Guide inputs come from 3.5 and converted guides from 9.1/9.2. The
  [Lightspeed sample catalogue](analysis/lightspeed-2024.0.07-catalogue/catalogue.md) supplies the grouping evidence for analysis.
- 3.10 depends on 3.7/3.9 and on 3.3 approval metadata. 3.11 depends on 3.8/3.9/3.10 and the existing guide/conversion path, and must reuse Docling output and completed analysis rather than reconverting or redoing unchanged work.
- 3.3 builds on 3.7 contracts; 3.4/3.6 depend on 3.3, and curation waits for the 10.1 evaluation protocol.
- Freeze evaluation controls (10.1) before tuning or making outcome claims. Build validation applies throughout delivery.
