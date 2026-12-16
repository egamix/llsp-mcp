---
title: '4.9: task questions in the keyword index (doc2query test)'
type: 'feature'
created: '2026-12-16'
status: draft
baseline_commit: 'b39a74d'
context: ['{project-root}/_bmad-output/planning-artifacts/problem-everyday-words-search-2026-12-16.md', '{project-root}/_bmad-output/implementation-artifacts/verification/5-9-smaller-responses/rerank-diagnosis/README.md']
---

# 4.9: task questions in the keyword index (doc2query test)

Branch `4-9-task-questions`. Draft for the owner; nothing is built and nothing is generated.

## Problem

Searches in plain task words miss the records that solve the task, because the docs describe mechanisms ("create
controller model", "active settable") and not tasks ("the user clicks the map and a new object appears"). On the 20
everyday-word queries, the live search has on average 1.4 directly answering records in its top 10 (nDCG@10 0.540); for
4 queries (q2, q6, q12, q20) no tested setup has one. Reranking, bigger rerankers, longer passages and parent text did
not help. Full evidence: [problem statement](../planning-artifacts/problem-everyday-words-search-2026-12-16.md).

## Idea and prior art

**doc2query** (Nogueira et al. 2019; docTTTTTquery): before indexing, a model writes the questions a document answers,
and they are added to the document's search text. Here the model reads each record and writes the tasks a developer
would describe in plain words. The questions are search-only text, like part C's parent text: they are indexed, never
returned in a response.

This test adds them to the **keyword index only**. The vectors stay as they are, so no embedding run. If the test
passes, embedding them is a separate decision.

## Scope of the test

Counts from the catalog of the 5.9 check build `b-b2348036` (`D:/tmp/5-9-c/index-root`, the live content plus 5.9).

| Records | Count | In this test |
|---|---|---|
| API type records (classes, interfaces) | 7,432 | Yes |
| Guide records (one per section; 932 files) | 2,757 | Yes |
| API members (methods, fields, constructors) | 110,580 | No |
| Sample and config file records | 18,182 | No (part F's application cards already group samples) |

## Generation

- **Input per record:** a type's first section as `get_record` returns it (description, signature, members list); a
  guide record is one section, given whole up to 6,000 characters (longer sections cut at a block boundary). Plus its
  symbol or its guide file and section title. Nothing else: the generator never sees any test query, the judged set,
  the 20 search tasks or an earlier search result.
- **Output per record:** 3 to 5 tasks, each one sentence in plain developer words, without the record's own class or
  method names (they are already indexed). A record that answers no task gets none.
- **Model:** Claude Sonnet (owner rule for task runs), batched about 20 records per request; about 510 requests.
- **The prompt is frozen before the dry run.** The owner reads the 50-record dry run and either accepts it or rejects
  it; a rejected prompt starts a new numbered attempt, and every attempt is reported. The prompt is never changed after
  any search result is seen.
- **Run as a dev-time step**, like the picture descriptions: a script under `tools/task-questions/` writes one JSON
  file per batch to `local/task-questions/` (git-ignored). Each entry: record ID, the record's documentation source
  hash, model, prompt attempt number, questions. An entry whose source hash differs from the record's is stale and
  not used.
- **The full generation run needs the owner's go-ahead** (AGENTS.md: new batch model runs).

## Ingest and search

- `ingest --task-questions <dir>`: reads the files and matches entries to records by record ID and source hash. The
  lexical stage needs the source hash: add a `DocumentationSource` method that returns it (from
  `documentation.source_hash`). The ingest report counts records with questions, stale entries and unmatched entries.
- **Own field.** Questions go into a new keyword field `taskQuestions`, not `prose`: 3 to 5 generic sentences on 10,000
  records would lower the rarity of words like "map", "user", "layer" for every query and could outweigh the real text
  of thin docs. The field has its own statistics (it does not join the `prose`/`informalNotes` population) and its
  terms are added to the word query with **boost 0.5, fixed now**. Boosts 0.2 and 1.0 are measured for the record
  only; the pass decision uses 0.5.
- Part C's parent text stays in `prose`; a type can have both, unchanged.
- **Build identity.** The questions folder is hashed into the build inputs like `--picture-descriptions`, so the build
  ID changes. `ingest --reuse` from a bundle without questions must still copy the catalog and vectors and rebuild the
  keyword index only (questions change no record, passage or vector); state the rule in `ReusedRecords` and test it.
- Questions never appear in any tool response; `get_record`, the catalog and the reranker passage text are unchanged.

## Before generation: held-out queries

20 new everyday-word queries are written before any question is generated, by an agent that sees neither the
problem's 20 queries nor any generated question, from a list of SDK areas (models, layers and styling, controllers,
Lucy add-ons and workspaces, formats, terrain and analysis, threading). The owner approves the list. They are judged
with the same guide as the first 20 (below) on the current live search and on the new build.

## Judging

- Every record a run puts in a query's top 10 that nobody has judged is judged before comparing: the new runs are
  added to `pool.py`'s runs, new pairs are shuffled with no run label, and two independent Sonnet judges grade them by
  `judging-guide.md`, seeing the same section text as before (never the questions). A gap of 2 between judges is
  settled as before (`--settled`).
- All earlier runs and the new ones are rescored together with `score.py`, since new judged records change the ideal
  ordering of every run.

## Acceptance (copy of the live index on port 8767; a miss stops the build)

1. **Search quality, final top 10** (after fusion and the reranker), boost 0.5, against the current search:
   - on all 40 queries, the paired bootstrap 95% interval of the nDCG@10 difference lies above 0;
   - on the 20 held-out queries alone, the mean nDCG@10 difference is above 0;
   - at least 2 of q2, q6, q12, q20 get a directly answering record in their top 10.
   Reported, not gates: average directly answering records in the top 10 (today 1.4 on the first 20).
2. **Where a gain is lost.** For q2, q6, q12, q20 and every newly found directly answering record: its rank in the
   keyword list, in the fused list before the reranker, and in the final top 10. A gain only in the keyword list is a
   miss.
3. **Held-out gate, unchanged:** the 20 search tasks (`4-3-search-comparison-tasks.json`) lose no judged relevance; no
   record of a task's top 5 leaves its top 10; the 130 exact names (`exact-symbols.json`) keep their first hit.
4. **Overlap check:** no generated question equals or contains any of the 40 queries or the 20 search tasks
   (exact, and after lower-casing and removing punctuation); the count is reported and must be 0.
5. **Sample read:** 30 random records with their questions in the note; the owner judges whether they are plausible
   tasks.
6. **Size:** keyword index growth and ingest time reported. Search time at 1 and 4 clients is measured only if items
   1-3 pass (p95 within 20% of today's).

## Tests

- Matching by record ID and source hash; stale and unmatched entries counted, not used; a record with no entry
  unchanged.
- Questions are in `taskQuestions` and absent from `prose`, from the reranker passage and from every tool response
  (search, `get_record`).
- A query word found only in the questions still finds the record; the same word in `prose` scores higher than in
  `taskQuestions` alone.
- `--reuse` from a bundle without questions rebuilds only the keyword index; with the same questions folder, nothing.

## Not in this test

- Embedding the questions (vectors), adding them to the reranker text, member records, sample records.
- Query rewriting by the agent (HyDE, multi-query), idea links for task phrasing, a different embedder: other options
  in the problem statement, not tried here.

## Review log

Sonnet review 2026-12-16 (spec only): 9 findings, all taken in this version: reuse identity, gains lost in fusion or
reranking, targets tuned on the motivating queries (prompt frozen, 20 held-out queries, interval rule), own field and
fixed boost, key by record ID and source hash, guide records are sections, counts sourced, judging procedure, overlap
check, time check only after a gain.
