---
title: Idea links and pictures
date: 2026-12-03
status: applied to planning documents at the owner's direction, 2026-12-04
review_mode: batch
scope_classification: moderate
---

# Sprint Change Proposal: idea links and pictures

## 1. Issue

The owner expected the ideas in the docs, samples and pictures to be linked to the code that implements them.
The trigger was Work Items 4.3–4.5: embeddings were built for search only and create no links, and pictures were left
out without being raised with the owner. On 2026-12-03 the owner directed that both be added to the plan.

Most of the linking is already approved (2026-11-02, FR-51–55, Stories 3.9–3.11). It is unfinished:

| Agreed | What exists |
|---|---|
| 3.9 AC2: a concept connects a guide explanation and a sample | The check supports it on synthetic cases. The live build has 218 sample summaries and six claims from one training guide. |
| 3.10 AC2: `get_relationships` traverses concept, implementation and evidence links | Edges exist to APIs, samples and sample descriptions. None go from an explanation to an article or training section. |
| 4.4: each top result includes its bounded relationship neighborhood | **Not built.** The 4.3–4.5 spec omitted this criterion and 4.4 went to review. |
| 4.6: bounded relationship context (moved from 4.4) | The backend operation `searchWithRelated` exists. `search_knowledge` does not call it, by a decision in the 4.6 spec to keep the tool contract unchanged. |

Nothing in the plan finds which articles, samples and pictures belong to one idea, and nothing covers pictures.
Evidence: 183,116 links in `b-a8f8520e…`, nearly all by name or Javadoc structure; 7,324 of 17,663 sample records and 853 of 2,737
guide sections have none. 814 article pictures and 205 sample thumbnails are on disk. Training slide pictures have not been counted.

## 2. Impact

| Feature | Impact |
|---|---|
| 2, 5, 7 (exact API use) | No change. [Catalogue check](../implementation-artifacts/verification/api-catalogue-vs-jars/result.md). |
| 3 (examples, guides, knowledge) | Owns idea links. Change 3.10; add 3.12, 3.13 and 3.14. |
| 4 (retrieval) | Return 4.4 to in-progress; note the 4.6 limit; add 4.7. |
| 9 (PDF and deck conversion) | Add 9.4. |
| 10 (evaluation) | No scope change. New links are one more treatment. |
| 1, 6, 8, 11 | None, beyond validating and packaging the new content. |

- **PRD:** extend FR-52 and FR-55; add FR-57 (pictures); remove the stale `[DEFERRED]` from FR-18 and FR-20.
- **Architecture:** AD-21 and AD-8 cover picture input; AD-37 no longer says vectors are deferred. AD-28 permits kept slide pictures.
- **Contracts:** new edge types and picture evidence need a version and changelog entry.
- **UX:** none.

## 3. Approach

**Direct adjustment.** Finish 3.9, 3.10 and 4.4 as agreed and add five Work Items. Effort medium to high; risk medium: grouping quality
and picture embedding are untested. Rollback gains nothing. The MVP grows: all five new Work Items and 3.11 are in it.
A small 3.12 test on several topics comes first and the owner looks at the groups; if they are poor, stop there.

### Method: RAPTOR and GraphRAG

Descriptions are from general knowledge of the published methods and were not rechecked for this proposal.

| Step | Taken from | Work Item |
|---|---|---|
| Group pieces by vector closeness; a piece can belong to several groups | RAPTOR | 3.12 |
| Find communities in a graph of relationships | GraphRAG. The graph combines the stored exact code links with vector closeness | 3.12 |
| A model names each group and writes a cited summary | Both | 3.9 |
| A model extracts how ideas and classes relate (uses, configures, replaces, requires) | GraphRAG. Class names come from the catalogue and are never invented by the model | 3.14 |
| Embed the summaries, group them again and summarize, up to broad topics | RAPTOR | 3.14 |
| Search summaries and source pieces together; broad questions use the upper levels | Both | 3.14, 4.4 |

The methods are used; their libraries are not installed. Those libraries are Python, and GraphRAG calls a model for
every passage. Here the current coding agent writes the drafts (2026-11-04 decision), published output is checked
and approved, and serving stays in Java and offline. 3.12 compares vector grouping alone with grouping
on the combined graph.

## 4. Changes

**Story 3.10, AC2. Old:** "`get_relationships` traverses application membership and concept/implementation/evidence associations under a separately versioned family."
**New:** add "including links both ways between an explanation and each article or training section it cites."

**Story 4.4.** Remove the stale deferral note. Criterion unchanged: each top result includes its bounded relationship neighborhood, citations included. Tracker: `review` → `in-progress`.

**Story 4.6.** No status change. Note that `searchWithRelated` is not exposed through MCP; 4.4 delivers linked results to agents and may reuse it. This changes the `search_knowledge` contract.

**New 3.12: Find the docs, samples and pictures that belong to one idea.**
1. Propose groups of related article sections, training sections, whole samples and pictures. Compare RAPTOR-style grouping on saved vectors with GraphRAG-style communities on vectors plus stored links. A member can be in several groups. Text is not re-ingested or re-embedded; a whole sample is represented by its saved passage vectors.
2. Show why each member is in the group: vector closeness, shared API, or both.
3. No topic-specific rules. Held-out clustering and expression-styling material is not used for tuning.
4. Test on several different topics. The owner reviews the groups before any wider run.
5. Accepted groups are input to 3.9, which names the idea and writes what each member does in it, cited and checked. Closeness alone never publishes a link. Application membership (3.9 AC3, AD-37) is unchanged.

Depends on 3.9, 4.3 and 4.5. Coverage FR-52, FR-54; AD-37.

**New 3.14: Build the idea hierarchy and the relations between ideas.**
1. Approved idea summaries are embedded, grouped and summarized again until the groups are broad topics. Every summary cites the ideas below it, down to the original sources.
2. Relations between ideas, and between ideas and classes, are drafted with cited evidence and checked like 3.9 claims. An unsupported relation is withheld.
3. `get_relationships` moves up, down and across the hierarchy. Search covers all levels.
4. When a source changes, the summaries above it are marked stale.
5. Compare with 3.9 ideas alone on broad and specific questions. Report the result to the owner.

Depends on 3.9, 3.10, 3.12 and 4.3–4.5. Coverage FR-52, FR-54, FR-55; AD-37.

**New 3.13: Keep article pictures and sample thumbnails.**
1. Each picture is stored with its file hash, caption or alt text, and its article section or sample. A thumbnail's file name identifies its sample.
2. A fetched section or sample lists its pictures with citations.
3. Logos and icons are excluded by a general rule and counted in the report. Javadoc pictures are out until the owner decides.

Depends on 3.5. Coverage FR-57; AD-15.

**New 4.7: Embed pictures with EmbeddingGemma 2.**
1. First check that the model's picture files run in-process in Java, offline, and that text and picture vectors are comparable. Stop and report if not.
2. Picture vectors share the space and fingerprint rules of 4.5. Text vectors are reused if the fingerprint allows it; otherwise ask the owner first.
3. A search hit on a picture returns its article section or sample.
4. Compare with and without pictures on real queries on several topics.

Depends on 4.3–4.5 and 3.13. Coverage FR-18, FR-20, FR-57; AD-8, AD-21.

**New 9.4: Keep training slide pictures.** Docling keeps slide and page pictures with their page or slide number; converted text stays the same. Depends on 9.1 and 3.13. Coverage FR-39, FR-57; AD-28.

**Order.** Everything here is in the MVP (owner, 2026-12-04: "these stuff should all be part of my mvp. Don't cut down").
Work Item numbers are not the order.

| Step | Work | Result |
|---|---|---|
| 1 | 3.12 test | Groups for a few different topics from the text and links already stored. The owner reviews them. |
| 2 | 3.13, 9.4, 4.7 | Article, thumbnail and slide pictures kept and embedded. |
| 3 | 3.12, 3.9, 3.3 | Groups with pictures, then ideas named, explained, cited, checked and approved. |
| 4 | 3.10 | Idea links published both ways; search returns them through 4.4. Needs 4.3–4.5 merged. |
| 5 | 3.14 | Idea hierarchy and relations between ideas. |
| 6 | 3.11 | The whole corpus, resumable. |
| 7 | Real Luciad task | An agent completes it through the app, using the links. |
| After | 10.2–10.4 | Measure the benefit. 10.1 still starts early. |

New full ingestion or embedding runs need the owner's go-ahead each time.

**Update 2026-12-04.** The 4.4 criterion is built on `codex/hybrid-search` (`7426d07`–`f7dfee0`): the first five results
carry stored links. 4.4 leaves step 4. Nothing else in the order changes.

## 5. Handoff

Moderate: backlog changes to `epics.md`, PRD, architecture, tracker and roadmap are applied, then `bmad-build` per Work Item.
Done when an agent starting from an idea reaches its articles, samples and exact APIs, and starting from an API reaches the idea.

## Checklist

1.1–1.3 done · 2.1–2.5 done · 3.1 and 3.2 action needed (section 2) · 3.3 not applicable · 3.4 contracts and guidance ·
4.1 viable and selected · 4.2 not viable · 4.3 not needed · 5.1–5.5 done · 6.1–6.2 done · 6.3 owner directed the scope in chat 2026-12-04, no formal sign-off phrase · 6.4 done · 6.5 order above
