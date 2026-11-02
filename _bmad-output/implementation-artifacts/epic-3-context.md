# Epic 3 Context — Sources and contextual knowledge

Planning applied 2026-11-02 from the approved contextual-ingestion proposal. Runtime implementation is not applied by this document.

## Goal

Ingest guides and Java sample applications as source content plus explanations of concepts and implementations across files/APIs. Preserve source evidence, exact API verification and governed practices. No webpage is included.

## Existing foundations

- 3.1 Java extraction and 3.2 API linking are done; preserve completed intent and commits.
- 9.1 Docling conversion is done. 3.5/9.2 guide ingestion and 9.3 packaging remain backlog.
- SQLite, Lucene, six MCP tools and shared validation are reused. Existing contracts are ratified; new extensions require technical review.

## Forward work

- 3.3 approval metadata; 3.4 recipes; 3.5 guides; 3.6 approved practices remain prospective.
- 3.7 preserves application/document context and defines versioned contextual contracts.
- 3.8 implements paid-agent and local/self-hosted provider adapters.
- 3.9 produces grounded concept and implementation explanations.
- 3.10 compiles approved outputs into existing storage/search/relationships.
- 3.11 coordinates the full resumable ingestion workflow with truthful phase status.

## Binding decisions

- Existing sample roots and nested package layout normally establish application grouping deterministically; shared helpers do not merge applications. The model interprets this grouping. Overrides are exceptions.
- Written guides and Docling-converted PDFs/PPTX are analysis inputs. Preserve surrounding selected document context, page/slide provenance, informal notes and original content separately.
- Configurable paid coding-agent and local/self-hosted endpoint adapters share one frozen output contract. Verify concrete paid execution modes and LiteLLM/Ollama configurations; never assume a paid subscription is an automation API.
- Provider access is only in preparation. Deterministic Java compilation/serving and Docling retain offline boundaries. Provider/model/endpoint/credential references are operator config, not MCP inputs; no silent cloud fallback.
- Candidates remain outside active stores until corpus-owner approval of the frozen batch. Retain a derived classification and multiple source-evidence associations. The model cannot approve practices, establish exact symbol proof or activate builds.
- Freeze analysis, source/recipe/output/approval digests and coverage; replay does not require the provider. Fresh generation is not guaranteed byte-identical. Changes invalidate stale outputs/approval.
- Normal guide/sample ingestion includes analysis/review/compilation. Extraction-only diagnostics are explicit and never claim contextual completion. Javadoc-only ingestion remains model-free.
- Use existing six tools and stores. New schema/identity/relationship-family contracts are owned by 3.7, not ad-hoc changes to SDK relations or governed technique tags.
- No sample compilation/execution, new graph database, vectors, extra concept tool or general multi-SDK framework.

## Order and acceptance

Start 3.7 alongside 3.5/9.2 source work and 3.3 approval metadata. 3.8 → 3.9 → 3.10 → 3.11 deliver runnable increments. Sample-only analysis may start before guide integration; full acceptance needs both a multi-file sample and guide/converted-document path and required provider options. Keep feature-owned tests and cohesive verified commits. 10.1 precedes evaluation-material tuning and outcome claims; protect held-out gold. Existing lifecycle correctness is not bypassed.

Canonical detail: [epics](../planning-artifacts/epics.md), [proposal](../planning-artifacts/sprint-change-proposal-2026-11-02.md), and sprint-status.yaml. New stories remain backlog until their own implementation workflow.
