---
title: 'Ingest speedup: parallel work, faster catalog writes, same output'
type: 'feature'
created: '2026-12-17'
status: draft
baseline_commit: 'f4692e3'
context: ['{project-root}/_bmad-output/implementation-artifacts/verification/ingest-speedup-2026-12-16.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Scope

The owner asked for a multithreaded ingest on 2026-12-03, 2026-12-10 and 2026-12-16. Branch
`claude/ingest-speedup-c1ae31` already has two commits (`fab0028` selectors parsed once, `8ab3e38` Javadoc pages on up
to 8 workers). This spec covers those two commits and the rest of the ingest work found on 2026-12-16
([record](verification/ingest-speedup-2026-12-16.md), "Not done"). Everything happens on that branch.

| # | Work | State |
|---|---|---|
| 0 | Output check, and check the 2 existing commits with it | Not done |
| 1 | Time per stage in the ingest report | Not done |
| 2 | Catalog writes (SQLite) | Not done |
| 3 | Parallel work in the stages that part 1 shows are slow | Not done |
| 4 | Rebuild after a code change | Owner decides first |
| 5 | Ollama runs several texts at once | Owner decides first |

Out of scope: the two server findings in the record (`SqliteSymbolSource` reads take turns, `/5` page budget). They are
not ingest.

**Never (all parts).**
- The output changes. Part 0 defines "same output"; every part passes it.
- `cli embed` runs without the vector-reuse rule in `AGENTS.md`: seed `--out` with the saved `.vectors` folder first.
  A run of more than a few thousand new passages, `--new-text-vectors`, a different embedding model, or a different
  Ollama minor or major version needs the owner's OK first. Measure `embed` on a sample of about 2,000 passages only.
- No timing run uses the full inputs. Every time is measured on the timing sample (below): the median of 3 sample runs
  on the same machine, each run's time in the note. A full ingest runs only twice in this whole spec, at the end
  (master and the finished branch, once each).
- A target is tuned to a few runs or to the sample's contents.
- A missed target is written down as a risk. It stops the part until the owner decides.

**Terms.** "The note" is `verification/ingest-speedup-2026-12-16.md` on the branch; every check writes there. "A full
ingest" is the live inputs as in the record (Javadoc 2024.0.07, samples, guides, config, picture descriptions,
approved analysis), into a new `--out` folder, ending at the expected `VECTORS_MISSING` (exit 2). The branch forks
from `741c4a3` and lacks 5.9, 8.1 and later work, so `master` is merged into it first; "master" then means the
`master` commit last merged in.

**Timing sample (owner, 2026-12-17: "only collect samples for your timing").** A fixed share of each input root, about
15%, chosen once by a hash of the relative path, not by hand: whole Javadoc package folders (so a page and its
package's links stay together), sample source folders, guide files, config files and their picture descriptions. The
file list is saved next to the note and used for every timing run and every output check before the end. The
approved analysis is included only if ingest accepts it on the sample; otherwise it is left out and the note says so.
The note gives the sample's share of each input and its ingest time on master (aim: under 90 s).

---

## Part 0: output check (do first)

**Problem.** The record says the output is identical because the build ID is the same in every run. That does not
show it: the build ID is a digest of the input files, the recipe and runtime fingerprints and the SDK version
(`BuildContext.readInputs`, `app/cli/.../pipeline/BuildContext.java:159-196`), not of what ingest writes. Code that
writes different rows gives the same build ID.

**Rule.** "Same output" means, for two ingests of the same inputs (the timing sample during the work, the full
inputs at the end):
- **Catalog:** every table of the build's SQLite file (`records`, `documentation`, `documentation_sections`,
  `knowledge_records`, `knowledge_dependencies`, `edges`, `reference_candidates`, `reference_resolutions`,
  `build_metadata`, `contract_metadata`) has the same rows. Rows are compared sorted, so insert order does not matter.
  5.9 part F did this once by hand (`verification/5-9-smaller-responses/part-c/reuse-f-compare.txt`); the script was
  not kept.
- **Keyword index:** the same stored fields per record ID, and the same terms with the same document frequency and
  total term frequency per field.
- **Hit lists:** the 20 search tasks, the 42 name queries and the 130 exact names give the same record IDs in the same
  order on a check server over each build (keyword-only, since no embed runs). Lucene breaks score ties by document
  number, so a change in document order can change hit order with the same index content.
- The ingest report: same counts, same failures.

**Tasks.**
- [ ] Merge `master` into the branch (no rebase: the 2 commits stay as they are)
- [ ] `tools/ingest-speed/compare_builds.py <staging A> <staging B>`: catalog tables and keyword index as above; prints
  one line per table or field and exits non-zero on any difference
- [ ] Hit lists with the existing `tools/compare-search/hit_lists.py` against two check servers
- [ ] Pick the timing sample and save its file list
- [ ] Run on master against the branch (both commits), on the sample. The note gives the result.

**Acceptance.** Master and the branch give the same output by every rule above. If they do not, the 2 commits are
fixed before any other part starts.

---

## Part 1: time per stage

**Problem.** The ingest report lists stages with a status only (`IngestionReport.StageEntry`,
`app/cli/.../pipeline/IngestionReport.java:58`). In the 2026-12-16 profile about half of the main thread's samples
had no stage, because the stack depth was too short. Without stage times, the next part to speed up is a guess.

**Rule.** The ingest report gives each stage's wall time in milliseconds. `EXAMPLES_WORKFLOWS` also gives its steps
(examples, config files, guides, explanation compile, sample links) and `CATALOG` and `RELATIONSHIPS` their parse and
write time where they are separate. A stage that is reused or skipped reports 0 and says so. Times are not part of any
digest or identity.

**Tasks.**
- [ ] Stage and step times in `IngestionReport` and `IngestPipelineRunner.writeReport`
- [ ] 3 sample ingests on the branch; the note gives the stage table (median per stage)

**Acceptance.** The stage times of a run add up to its total time within 5%. The note lists the stages in order of
time; parts 2 and 3 start from that list.

---

## Part 2: catalog writes

**Problem.** In the 2026-12-16 profile the single writer thread spent about 60 s in SQLite `step` and about 15 s in
`prepare_utf8`. Ingest already writes in batches of 2,000 records (`SqliteCatalogStore.BATCH_RECORDS`) through the
batched writers, but most write paths prepare their SQL again for every row:
- `SqliteCatalogStore.put` (:421, :450, :467)
- `SqliteDocumentationStore.put` (:61, :71, :77, :80; one statement per section at :80)
- `SqliteRelationshipStore.put` (:360, :386), `putResolution` (:425, :442, :454), `putRecordLink` (:279, :306)

No write PRAGMAs are set (only `user_version`, and `query_only` on readers). Indexes `edges_out`, `edges_in` and
`knowledge_by_source` are created before the bulk load.

**Rule.** Writes stay on one thread and in the same order.
- A batched writer prepares each statement once and reuses it until it closes (the `SqliteDocumentationStore` reader
  at :160 already keeps a statement cache).
- Section rows of one record are written with one statement and `executeBatch`.
- Batched writers may set `journal_mode`, `synchronous` and `cache_size` for the build. The published catalog file
  must open and validate as today: the server opens it read-only, and a WAL file must not be left next to it.
- Creating secondary indexes after the bulk load is allowed only if the stages do not read through them while writing
  (`RelationshipsStage` and the examples and guides linking read the catalog).

**Tasks.**
- [ ] Statement reuse in the three stores; tests: a batched writer writes many records and rolls back one bad record
  through its savepoint, as today
- [ ] PRAGMAs and index timing, each measured on its own (3 sample ingests each)
- [ ] Part 0 check against master

**Acceptance.**
- `prepare_utf8` samples in a profile of a sample ingest: at least 90% fewer than in the same profile before part 2.
- Time of the stages that write the catalog (part 1 times): at least 30% less than before part 2.
- Same output (part 0). The published bundle passes `cli validate` and the server serves it.

---

## Part 3: parallel work in slow stages

**Problem.** Page parsing runs on workers since `8ab3e38`. The other stages are single loops: the keyword index adds
documents one at a time (`LuceneLexicalIndex`, `app/search-lucene/.../LuceneLexicalIndex.java:81-93`), the vector
index too, then merges to one segment (`LuceneVectorIndex.java:73-97`); relationship resolution, samples and guides
parsing were not profiled one by one.

**Rule.** Take the stages from the part 1 list, largest first, while a stage is more than 10% of the total.
- Parse and project on workers (`PageWorkers` or the same pattern); write, number and add in the same order as today.
- Lucene: documents are added in today's order, or part 0's hit lists show the same order. Several threads adding to
  one `IndexWriter` give a document order that changes from run to run, so build the documents in parallel and add
  them in order unless part 0 passes.
- At most 8 workers, as `PageWorkers`. The number is an ingest option with that default.

**Tasks.**
- [ ] One commit per stage, each with its part 1 times before and after and the part 0 check
- [ ] 3 sample ingests after the last one

**Acceptance.**
- Sample ingest median at most 78% of the branch's sample median before part 2 (the full-ingest equivalent of 180 s
  against today's 232 s median; master's full runs took 302-429 s).
- Every stage changed here at least 30% faster than before.
- Same output (part 0).

---

## Part 4: rebuild after a code change (owner decides first)

**Known.** `ingest --reuse <bundle>` copies records, links and report coverage from a bundle made from the same inputs
and skips `CATALOG`, `RELATIONSHIPS` and `EXAMPLES_WORKFLOWS` (`ReusedRecords.STAGES`); the indexes are rebuilt. A
second run in the same folder took 75 s against 241 s. Code is not part of the build ID, so after an extractor change
`--reuse` copies records the new code would write differently.

**Open question for the owner.** Either (a) a recipe string per stage, so a code change that alters a stage's
output names the stages to run again and the others are copied; or (b) no change: a full ingest after a code change,
which parts 1 to 3 make faster. Nothing is built before the owner picks.

---

## Part 5: Ollama runs several texts at once (owner decides first)

**Known.** `embed` sends 4 requests of 64 texts at a time (`--workers`, default 4). Ollama ran with `n_seq_max = 1`,
so it handles one text at a time: about 33 passages a second, GPU about 50%, on the RTX 3080 Ti. `OLLAMA_NUM_PARALLEL`
is a setting of the Ollama server, not a version change.

**Risk.** Batched inference can give vectors that differ in the last bits from one-at-a-time inference. Text vectors
are reused by passage hash, so new vectors next to old ones would mix two settings in one index.

**Proposed check (needs the owner's OK).** On a sample of about 2,000 passages, embed with the setting off and with
8: passages per second, and the largest difference per vector (cosine). If any vector differs, the owner decides
whether the setting is worth a full re-embed (about 45 minutes of GPU) or is dropped.

---

## Done when

- Parts 0 to 3 pass their acceptance, written in the note. Parts 4 and 5 have the owner's decision in the note.
- One full ingest on master and one on the finished branch: same output by every part 0 rule, and both times in the
  note. These are the only full ingests.
- `app/gradlew -p app test` passes (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`).
- `docs/roadmap.md` (Open work #2) and the sprint tracker are updated in the same merge.
- The owner reviews and merges. The live server is not changed by this work; a new build is published only as part
  of Open work #1.

</frozen-after-approval>

## Code Map

- Stages: `app/cli/.../pipeline/PipelineStage.java` (`CATALOG`, `RELATIONSHIPS`, `EXAMPLES_WORKFLOWS`,
  `LEXICAL_INDEX`, `EMBEDDINGS`, `VECTOR_INDEX`, `VALIDATION`); wiring `IngestPipelineRunner.withCatalogStage`
  (:120-170); report `IngestionReport.java`, `IngestPipelineRunner.writeReport` (:367-432).
- Workers: `app/ingest-javadoc/.../javadoc/PageWorkers.java` (branch only).
- Writers: `app/catalog-sqlite/.../SqliteCatalogStore.java`, `SqliteDocumentationStore.java`,
  `SqliteRelationshipStore.java`; schema `SchemaCompatibility.java`.
- Indexes: `app/search-lucene/.../LuceneLexicalIndex.java`, `LuceneVectorIndex.java`.
- Build ID: `app/cli/.../pipeline/BuildContext.java` `readInputs`, `Inputs.digest`.
- Reuse: `app/cli/.../pipeline/ReusedRecords.java`.
- Embed: `app/cli/.../EmbedCommand.java` (`--workers`).
- Hit lists: `tools/compare-search/hit_lists.py`, `compare_search.py`; query sets as in spec 5.9's Code Map.

## Spec Change Log

- 2026-12-17: owner: "make sure you only collect samples for your timing. dont try and spend an hour each time".
  All timing and output checks during the work run on a fixed timing sample; two full ingests at the end only.
