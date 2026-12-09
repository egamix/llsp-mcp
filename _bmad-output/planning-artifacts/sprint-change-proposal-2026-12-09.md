---
title: MVP only, tracker brought up to date
date: 2026-12-09
status: applied to planning documents with the owner's approval, 2026-12-09
review_mode: batch
scope_classification: moderate
---

# Sprint Change Proposal: MVP only

## 1. Issue

The plan still carries the production release that the owner dropped. On 2026-11-06 the owner stopped process,
hardening and sign-off work that does not help an agent write Luciad code. On 2026-12-09 the owner asked to show off
the product instead of running more comparisons. Neither decision reached the Feature plan or the tracker:

- `docs/roadmap.md` still says "Release requirements still apply" and ends the agreed order with the formal
  10.1–10.4 evaluation.
- PRD 6.1 still requires controlled evaluation and the minimum lifecycle for the first product proof.
- `sprint-status.yaml` lists 33 Work Items that are not done. Six have said in progress for weeks after the work
  stopped: 5.3, 5.6, 6.1, 6.2, 6.5 and 7.1.
- 4.7 does not record the picture descriptions merged on 2026-12-09 (`e5c5a45`).

## 2. Check of the stale Work Items

| Work Item | Evidence in the code | Proposed status |
|---|---|---|
| 5.3 Record fetch | `get_record` serves API, narrative, example, guide and explanation records from the active build (`read-tools/4`) | done |
| 5.6 Serve validated builds | `serve` validates the build on startup, reloads `active.json` every 2 s and keeps the current build when a replacement fails (`RuntimeCommands`, `BundleRepository.reload`) | done |
| 6.1 Validation and activation | `validate`, `publish-staged` and `activate` commands; staged builds are invisible until activated | done |
| 6.2 Reject incompatible builds | Same validator on validate, activate, startup and reload. Rollback and restore do not exist (6.3, 6.4) | done for the existing paths; rest parked with 6.3/6.4 |
| 6.5 Diagnostics and conformance | `cli query` and MCP use the same services. The test matrix across rollback/restore and alternate routes was not built | parked |
| 7.1 Agent skill | `plugins/luciad/skills/luciad-sdk/SKILL.md` shipped, covers all six tools, explanations and `check_symbols` | done |

## 3. Impact

| Feature | Change |
|---|---|
| 3 Knowledge | 3.4 and 3.6 (team workflows and practices) parked. 3.3, 3.9–3.12, 3.14 and 3.11 stay in the MVP (owner, 2026-12-04). |
| 4 Search | 4.7 records the picture descriptions. No scope change. |
| 5 Tools | 5.3 and 5.6 done. 5.3b–5.3d already parked or retired. |
| 6 Builds | 6.1 and 6.2 done. 6.3, 6.4 and 6.5 parked. |
| 7 Agent skill | 7.1 done. 7.2 (citation guarantees) parked. |
| 8 Packaging | 8.1–8.3 parked. 8.4 already superseded. |
| 9 Decks | 9.3 (offline packaging of the converter) parked. |
| 10 Evaluation | 10.1–10.4 parked. One real development task through the app (agreed order step 4) stays as the MVP check. |
| PRD | 6.1 drops controlled evaluation and the minimum-lifecycle gate; 6.2 marked parked. |
| Architecture | None. The code that exists is unchanged. |

Parked means not scheduled and not deleted. Each keeps its text in `epics.md` and can be reactivated by the owner.

## 4. Recommended approach

Option 3, MVP review: reduce scope to what makes the product useful to an agent, and park the rest. Effort: low
(documents only). Risk: low; no code changes and nothing is deleted. Option 1 alone (closing stale items) would leave
the release and evaluation work in the plan. Option 2 (rollback) does not apply.

**MVP work left, in order:**

1. One full ingest with article and slide pictures, the converted decks (now in the guide root `local/guides/`) and the picture descriptions
   (`local/picture-descriptions/`). Closes 3.13, 9.4 and 4.7. Needs the owner's go-ahead.
2. 3.12: groups of docs, samples and pictures per idea (graph-based method chosen 2026-12-04).
3. 3.9, 3.3 and 3.10: explanations per group, checked, approved and published with links both ways.
4. 3.14: idea hierarchy and relations between ideas.
5. 3.11: the whole corpus, resumable.
6. One real development task through the configured app, as the MVP check.

## 5. Detailed changes

**PRD 6.1**, add after the 2026-12-04 paragraph:

> **MVP scope (owner, 2026-12-09):** The MVP is the product an agent uses: the six tools over the ingested
> sources, pictures, idea groups and approved explanations, checked by one real development task through the app.
> Controlled evaluation (10.1–10.4), the remaining lifecycle work (6.3–6.5), citation guarantees (7.2), packaging
> (8.1–8.3, 9.3) and team workflows and practices (3.4, 3.6) are parked. This replaces the evaluation and
> minimum-lifecycle requirements above. [Change proposal](../../sprint-change-proposal-2026-12-09.md)

**PRD 6.2**, add: "Parked by the owner on 2026-12-09."

**epics.md**: a new section "Course correction: MVP only — 2026-12-09" with the tables above, and one line under each
affected Work Item: "**Parked 2026-12-09** (MVP only)" or "**Done 2026-12-09** (evidence: …)". Under 4.7: picture
descriptions are added to the picture block of the page that shows the picture (`--picture-descriptions`,
`e5c5a45`); 1,506 written; files in `local/picture-descriptions/`.

**docs/roadmap.md**: replace the "Release requirements still apply" paragraph with the MVP scope line above; step 4
keeps the real development task without the 10.1 dependency; step 5 (measure the benefit) is marked parked.

**sprint-status.yaml**: 5.3, 5.6, 6.1, 6.2 and 7.1 → done. 3.4, 3.6, 6.3, 6.4, 6.5, 7.2, 8.1–8.3, 9.3 and
10.1–10.4 stay `backlog` and get entries under `deferred_scope` pointing to this proposal, the tracker's existing
convention for parked items (as for 5.3b–5.3d). The 6.5 status changes from in-progress to backlog. The 4.7 comment
records the descriptions.

## 6. Handoff

Moderate scope: backlog reorganisation, done by the developer agent in this session after approval. Success: the
tracker shows only the MVP Work Items above as open, and the PRD, epics and roadmap say the same thing.
