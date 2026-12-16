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

| Records | Count | In this test |
|---|---|---|
| API type records (classes, interfaces) | 7,432 | Yes |
| Guide records | 2,757 | Yes |
| API members (methods, fields, constructors) | 110,580 | No |
| Sample and config file records | 18,182 | No (part F's application cards already group samples) |

## Generation

- **Input per record:** its first section as `get_record` returns it (description, signature, members list for a
  type), plus its symbol or guide title and path. Nothing else: the generator never sees the test queries, the judged
  set, the 20 search tasks or any earlier search result.
- **Output per record:** 3 to 5 tasks, each one sentence in plain developer words, without the record's own class or
  method names (they are already indexed). Example form only: "let the user draw a new shape on the map by clicking".
  A record that answers no task gets none.
- **Model:** Claude Sonnet (owner rule for task runs), batched about 20 records per request; about 500 requests.
- **Run as a dev-time step**, like the picture descriptions: a script under `tools/task-questions/` writes one JSON file
  per batch to `local/task-questions/` (git-ignored), keyed by the record's stable key (canonical key for API records,
  path and section for guides), with the model name and the source content hash per entry. A changed source hash
  marks the entry stale; stale entries are not used.
- **The generation run needs the owner's go-ahead** (AGENTS.md: new batch model runs). The script and a 50-record
  dry run come first; the owner reads the 50 before the full run.

## Ingest and search

- `ingest --task-questions <dir>`: reads the files, matches entries to records by key and source hash, and adds the
  questions to that record's keyword document (the same field that holds part C's parent text). The ingest report
  counts records with questions, stale entries and unmatched entries.
- Keyword index rebuild only; catalog, vectors and responses unchanged. `ingest --reuse` copies the rest.
- Questions never appear in any tool response, and `get_record` is unchanged.

## Acceptance (measured on a copy of the live index on port 8767; a miss stops the build)

1. **Judged set, 20 everyday queries** (`rerank-diagnosis/judging/`): records the new run puts in a top 10 that nobody
   has judged are judged blind by the same guide (`judging-guide.md`), by two judges, before comparing. Targets, both:
   - average directly answering records in the top 10 from 1.4 to at least 2.0;
   - at least 2 of q2, q6, q12, q20 get a directly answering record in their top 10.
   Report nDCG@10 with paired bootstrap intervals (`score.py`).
2. **Held-out gate, unchanged:** the 20 search tasks (`4-3-search-comparison-tasks.json`) lose no judged relevance; no
   record of a task's top 5 leaves its top 10; the 130 exact names (`exact-symbols.json`) keep their first hit.
3. **Time:** search p95 within 20% of today's at 1 and 4 clients.
4. **Size:** keyword index growth and ingest time reported.
5. **Sample read:** 30 random records with their questions listed in the note; the owner judges whether the questions
   are plausible tasks.

## Tests

- Matching: by key and hash; stale and unmatched entries counted, not used; a record with no entry unchanged.
- The questions are in the keyword document and absent from every tool response (search, `get_record`).
- `--reuse` with and without `--task-questions` gives the expected keyword index.

## Not in this test

- Embedding the questions (vectors), member records, sample records.
- Query rewriting by the agent (HyDE, multi-query), idea links for task phrasing, a different embedder: other options
  in the problem statement, not tried here.
