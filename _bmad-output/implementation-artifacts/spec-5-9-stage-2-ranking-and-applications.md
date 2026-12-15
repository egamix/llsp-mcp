---
title: '5.9 stage 2: rerank each list''s top hits, parent text, sample applications (parts E, C, F)'
type: 'feature'
created: '2026-12-15'
status: draft
route: 'dispatch'
review_loop_iteration: 0
context: ['{project-root}/_bmad-output/implementation-artifacts/spec-5-9-smaller-responses.md', '{project-root}/_bmad-output/implementation-artifacts/review-spec-5-9-2026-12-15.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Scope and build order

Stage 2 of the 5.9 follow-up (owner, 2026-12-14/15). Split from `spec-5-9-smaller-responses.md` on 2026-12-15
(owner: build stage 1 first); the part texts below are unchanged from that spec. Build order: E, then C, then F.

**Starting point.** Stage 1 (parts A, B, D) is built and its gate passed: the hit lists of the 20 search tasks, the
42 agent queries with names and the 130 exact names are saved in `verification/5-9-smaller-responses/baseline-hits/`.
Every check here compares against those files, not against the live server. E is checked on stage 1 + E; C on
stage 1 + E + C; F on all of them.

**Terms.** "The note" is `verification/5-9-smaller-responses.md`, where every check writes its results. "Re-run (c)"
is the Observer sites re-run of 2026-12-14 ([report](verification/rerun-2026-12-14c/report.md)); "the Haiku run" is
the small Observer task of 2026-12-14 ([report](verification/haiku-small-2026-12-14/report.md)). "Left out" means
the field is absent from the `/5` response. All checks use the check server on port 8767 with a copy of the live
index, and every script names its `contractVersion` explicitly.

**Never (all parts).** Do not write text with a model. Do not add query- or topic-specific rules. Do not leave out a
value that cannot be rebuilt from the same response. Do not drop words from cited text. Do not change the live
server before the owner accepts the checks.

**Never (all parts).** Do not write text with a model. Do not add query- or topic-specific rules. Do not leave out a
value that cannot be rebuilt from the same response. Do not drop words from cited text. Do not change the live
server before the owner accepts the checks.

---

## Part E: rerank each list's own top hits (stage 2, first)

**Problem.** On 20 everyday-word queries over 10 topics (Haiku report, "The general gap"), keyword search alone
ranks the answer 1-12 in 5 of them, and the live hybrid search ranks it 8, 10, 30, 33 and 13. Reciprocal rank fusion
(offset 60) scores a record that both lists rank about 40th above a record that one list ranks first: 2/(60+40) =
0.020 against 1/(60+1) = 0.016. The reranker moves the answer up on 8 queries (for example 17→8, 25→9), but it
scores only the fused top 30 (`RERANK_WINDOW`), so an answer fused below 30 never reaches it.

**Decision (owner, 2026-12-15).** The reranker also scores the top 10 of the keyword list and the top 10 of the
vector list. Prior art: reranking the union of each search method's top results. Fusion is unchanged.

**Rules.**
- Hybrid search with a reranker only. Exact-symbol hits stay first and are not scored.
- Candidates: the fused top 30 (without exact hits, as today), then every record in the keyword top 10 or the vector
  top 10 (after filters, as both lists are filtered inside search) that is not an exact hit and not in the fused top
  30, in fused order. A record taken from below the top 30 is removed from its fused place. A candidate with no
  passage is not added. At most 50 candidates.
- Rank of a candidate for the order rule: its fused rank for the top 30; for an added one, its best rank in the
  keyword or vector list. Order: today's rule (1/(60 + rank) + 1/(60 + model rank)), ties broken by fused rank. The
  reranked candidates take the first places after the exact hits; the rest of the fused order follows.
- Stopping: the top 30 are scored first. If the stop comes before all of them are scored, today's behaviour applies
  (fused order). If it comes after, the top 30 are ordered as today and added candidates not yet scored go back to
  their fused places. The trace reports a stop and how many added candidates were scored.
- Continuations and page offsets apply to the final order; the rerank recipe string (:450) changes, so tokens from
  the old order are refused.

**Files.** `CitedRetrieval.java`: hybrid flow (:155-156) passes `lexical.hits()` and `near` to `rerank` (:292);
`RERANK_WINDOW` (:73); order rule (:325-333); `stopped` (:339) keeps per-candidate scores; recipe (:450).

**Tasks.**
- [ ] `rerank` with the keyword and vector lists; tests: an added keyword-only candidate moves up; a candidate
  already in the top 30 is not doubled; a candidate from below 30 is not listed twice; exact hits untouched; cap 50;
  stop before and after the top 30 are scored; a candidate with no passage
- [ ] Check on port 8767 against the stage 1 baseline; times at 1 and 4 clients as in the reranker check

**Acceptance.**
- Held out (the gate): the 20 search tasks and the idea questions: judged relevance in the top 10 does not drop
  (`rerank_trial.py servers`); no record in a task's top 5 leaves its top 10; the 130 exact names keep their first hit.
- Target set: the 20 everyday-word queries: at least 3 of the 5 buried answers (live 8, 10, 30, 33, 13) move up, and
  no answer moves down more than 2 places. The note gives every rank before and after.
- Time: median and 95th percentile at 1 and 4 clients within 20% of today. At 4 clients, added candidates are scored
  on at least 90% of queries; the note reports the share.

---

## Part C: parent text for subclass docs that only name their parent (stage 2, second)

**Problem.** In the Haiku run, across 5 plain phrasings of "let the user click on the map to create an object",
Lucy's `ALcyLspCreateControllerModel` and `TLcyLspCreateControllerActiveSettable` are not in the top 100 hybrid hits.
Their docs only refer to their parent ("Extension of ALspCreateControllerModel which has a currentLayer property.");
the task words are on the parent. It is common: in random samples, 15 of 60 subclasses outside Lucy and 3 of 15 Lucy
subclasses of Lightspeed classes open with a sentence that names the parent.

**Decision (owner, 2026-12-14).** When a type's first sentence names its direct supertype, add that supertype's first
sentence to the type's search text (keyword and vector). Responses, snippets and summaries are unchanged. Prior art:
Javadoc `{@inheritDoc}`; document expansion (adding related text to a document before indexing). The rule uses only
Java structure, no names or packages.

**Rules.**
- API `TYPE` records only. Supertypes: the type's `EXTENDS_CLASS`, `EXTENDS_INTERFACE` and `IMPLEMENTS` edges whose
  target is a resolved SDK record; `java.*` types are not used.
- The type's first sentence (part A rules) contains the supertype's simple name as a whole word, case-sensitive. Each
  named supertype is used, in edge order. One level only. A supertype whose first sentence is empty is skipped.
- Added text: the supertype's first sentence, cut to 240 characters by the part A rule.
- Keyword index: added to the type's document as text that is not stored, so it never appears in a snippet, excerpt
  or highlight (`LuceneLexicalIndex.project`). A hit that matched only on added text shows the type's description
  section as usual.
- Vector index: appended after the type's own text in the passage that holds its description
  (`EmbeddingText.prepare`). The passage hash covers the added text, so a changed parent sentence changes the vector.
  The embedding recipe changes; passages that did not change keep their vectors.
- Before any embed run, the ingest report gives the number of types with parent text and the number of passages to
  re-embed, compared with the last manifest; the owner confirms before the run (vector reuse rule).

**Files.** One shared function (type record, supertype edges, first sentences → added text) used by
`LuceneLexicalIndex.java` `project` (:100) and `EmbeddingText.java` `prepare` (:39), `RECIPE` (:22). Sections come
from `DocumentationSource`, edges from the relationship store.

**Tasks.**
- [ ] The shared function; tests: one supertype named, two named, none named, a name inside a longer word, a `java.*`
  supertype, an unresolved supertype, a supertype that is also thin, cut at 240
- [ ] Rebuild the port 8767 index copy (keyword index and changed vectors only); run the checks below

**Acceptance.**
- Held out (the gate): the 20 search tasks and 42 agent queries against the stage 1 + E baseline: the note lists
  every changed hit list; no record in a task's top 5 leaves its top 10; the 130 exact names keep their first hit.
  The 20 everyday-word queries of part E: the note lists changed top 10s.
- Target set: the 5 create phrasings: `ALcyLspCreateControllerModel` or `TLcyLspCreateControllerActiveSettable` in
  the top 10 on at least 3 (today none in the top 100).
- 10 types drawn at random (seed 10) from those with parent text; one plain query per type, written from the
  parent's first sentence and saved before the build (`…/part-c-queries.json`): each type's rank before and after in
  the note; at least 6 of 10 move up.

**Why.** Search hits already list subclasses as linked records, but only once the parent is a hit; a query in task
words reaches neither when the subclass has no task words. One level and the first sentence only, so long parent
docs do not outweigh the subclass's own text. Not in the response: the text is not the subclass's own evidence.

---

## Part F: sample applications as a unit (stage 2, last)

**Problem.** A Luciad sample is a whole application (launcher, add-ons, format, controller, configuration), but the
server returns one class or method per record. The grouping exists: the
[sample catalogue](analysis/lightspeed-2024.0.07-catalogue/catalogue.md) (2026-11-06) puts all 2,038 Java files in
218 applications, 34 feature/helper groups and 62 shared-helper groups, and ingest already reads the same membership
from the analysis batch's context (`SampleDescriptionLinks`: `membership`, `application`, `entryHints`,
`sharedSourceIds`). Today it only links sample cards to explanations. The 218 sample cards and their "application: …"
explanations carry no file list, and no file links to its application. The Lucy trajectory sample (14 files: add-on,
Lightspeed format, create controller model, format bar) is close to the Observer task; all four MCP runs saw its files,
only re-run (b) used them much, and Haiku used neither its create controller nor its format. An application owns a
median of 3 files (maximum 84) and uses a median of 212 shared helper files, counting indirect ones (maximum 492).
Every sample file response starts with the same ~10-line license comment.

**Decision (owner, 2026-12-15).** Serve the existing grouping: each application gets a file list, and each sample
file links to its application. Prior art: returning the parent document of a matched piece; a repository file tree in
code search. No whole-application dump: the agent opens the files it needs, with the part D paging.

**Rules.**
- The application's record is its sample card (the `docs/samples.html` GUIDE record with `DESCRIBES_SAMPLE` to the
  launcher). Membership comes only from the analysis batch's context; nothing is regrouped. `UNASSIGNED` files get
  no application.
- New edge type `APPLICATION_FILE` from the card to the file-level EXAMPLE record (the record of the file's top-level
  type, `KnowledgeRecord.exampleId(sdk, path, fqn, "")`) of each file the application has: its launcher, its
  `APPLICATION` members (through `entryHints`, as `ownersByPath` does) and its reused launch-package peers. A file of
  several applications gets one edge from each card. A file with no file-level record (`package-info.java`, a file
  with no top-level type) gets no edge; the ingest report counts these. It is a contextual edge like
  `DESCRIBES_SAMPLE` and comes right after it in `LinkedRecords` order. Ingest deletes existing `APPLICATION_FILE`
  edges before writing them, also on `--reuse`.
- `get_record` on a card with `APPLICATION_FILE` edges adds an `application` field: `files`, in path order, each
  `{path, recordId, role, summary}` with role `LAUNCHER`, `OWN` or `REUSED` and the part A summary cut to 120
  characters; and `sharedFolders`, each folder of the card's `sharedSourceIds` with its file count
  (`{"folder": "samples/common/", "files": 42}`), not the files. Built when served from edges and stored records;
  the card's own content and vectors are unchanged. The card's `linked` list leaves out its `APPLICATION_FILE`
  edges, which the outline already shows.
- An EXAMPLE hit or record whose file belongs to an application lists its card(s) in `linked` (relation
  `APPLICATION_FILE`, direction `IN`), also for method-level records: the file-level record is found by path.
- `/5`: a `CODE` block whose first line is line 1 of the file and that starts with a block comment containing
  "Copyright (c)" and "Luciad" leaves that comment out and adds `firstLine` (the locator's first line plus the
  removed lines). A block that is only the comment is unchanged. `/4` keeps it.
- `get_relationships` serves `APPLICATION_FILE` in both directions within its existing limits and paging.
- `tools.md`: from a sample hit, open its application (the linked card) to see which files work together.

**Files.** `RelationshipType.java` (new type, `contextual()`); `LinkedRecords.java` (`ORDER`);
`SampleDescriptionLinks.java`: `explanationLinks` (:87) already maps files to cards (`ownersByPath`), `write` (:51)
writes edges, both `stage` and `relinkExplanations`; `ReadTools.java` `fetch` for the outline and `linked`;
`CompactResponse.java` for the license comment. Check data: `analysis/lightspeed-2024.0.07-catalogue/catalogue.json`.

**Tasks.**
- [ ] Edge type, ingest writing and deleting, outline, `linked` on files, license comment; tests: launcher, own,
  reused, a file in two applications, unassigned, no file-level record, method-level hit, card without files,
  license comment present, absent, and comment-only block
- [ ] `ingest --reuse` into the port 8767 index copy; compare with `catalogue.json`

**Acceptance.**
- All 218 cards: `LAUNCHER`, `OWN` and `REUSED` files equal the catalogue's `entryPoints`,
  `exclusiveMemberSourceIds` and `reusedMemberSourceIds`, except files with no file-level record, which the note
  lists; the 175 unassigned files have no application.
- "Lucy trajectory creation": the outline lists its 14 files with roles and summaries; a hit on
  `TrajectoryCreateControllerModel#create(ILspView,…)` lists the card in `linked`.
- Outline size under `/5`: median at most 3 KB, the 84-file application under 24 KB; the note gives both.
- Every sample file fetched in the 14b and 14c re-runs: no license comment in the `/5` code, and `firstLine` is the
  number of the first line shown.
- Hit lists (record IDs and order) are identical to the stage 1 + E + C build.

---

## Done when

- Every acceptance item above passes and is written in the note.
- `app/gradlew -p app test` passes (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`).
- `docs/roadmap.md`, the `5-9-compact-responses.md` note and `sprint-status.yaml` are updated in the same merge.

**Check commands** (port 8767, contract version named in each): `rerank_trial.py servers` (E), the everyday-query
and part C query scripts against the baseline files, `ingest --reuse` and the catalogue comparison (F).

**Rollback.** The live server is changed only after the owner accepts. The previous image and index stay available
(`hybrid-runtime` rollback).

</frozen-after-approval>

## Code Map

See the Code Map of `spec-5-9-smaller-responses.md` (CR search flow and rerank, `LuceneLexicalIndex`,
`EmbeddingText`, `SampleDescriptionLinks`, `RelationshipType`, `LinkedRecords`, module rule). Refresh it when this
spec is built: stage 1 changes `ReadTools`, `CompactResponse` and adds `domain/.../RecordSummary.java`, which part C
reuses for the first-sentence rule.
