---
title: 'Fast rebuild after a small ingest change'
type: 'feature'
created: '2026-12-17'
status: approved
baseline_commit: 'f4692e3'
context: ['{project-root}/_bmad-output/implementation-artifacts/verification/ingest-speedup-2026-12-16.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Goal

Owner, 2026-12-17: every time ingest changes slightly, the agent spends a long time rebuilding. **Ingest here means
everything between the raw files and the running server**, as in the [system diagram](../../docs/design/architecture.svg):
PDF and deck conversion (Docling), extraction of each source, the SQLite catalog and links, the keyword index,
embedding, the vector index, validation, publish and activate.

**The goal, all three (owner, 2026-12-17: "i want it all"):**
1. **Every step is fast when it runs in full.** Each step of the chain uses the threads and the GPU the machine has,
   embedding included (parts 3, 4, 5). The owner asked for a multithreaded ingest on 2026-12-03, 12-10 and 12-16.
2. **Nothing is redone without a reason.** Work whose inputs and code did not change is reused, anywhere in the chain;
   only the affected work is redone (part 2). Owner: "previously for whatever reason, you would start ingesting
   everything again for some stupid test and waste all my time".
3. **Tests never run the whole chain.** Every test and timing uses the sample (Never rules, below).

Every part keeps the output the same as building everything again (part 0). Writing and approving AI explanations is
not redone: those are frozen inputs. Branch
`claude/ingest-speedup-c1ae31` already has `fab0028` (selectors parsed once) and `8ab3e38` (Javadoc pages on up to 8
workers). Everything happens on that branch.

| # | Work | State |
|---|---|---|
| 0 | Output check, timing sample, check the 2 existing commits | Done 2026-12-17, pass |
| 1 | Time per step, for the whole chain | Not done |
| 2 | Reuse: redo only what a change affects, embedding included | Not done |
| 3 | Catalog writes (SQLite) | Not done |
| 4 | Parallel work in every step of the chain | Not done |
| 5 | Embedding speed (Ollama several texts at once) | Not done; a full re-embed needs the owner's OK |

Out of scope: the two server findings in the record (`SqliteSymbolSource` reads take turns, `/5` page budget).

**Never (all parts).**
- The output changes. Part 0 defines "same output"; every part passes it.
- A full ingest or a full ingest-embed-publish cycle is run to test or time anything. All timing and every output
  check use the timing sample (below). Owner, 2026-12-17: "dont fucking do a full cycle to test".
- `cli embed` runs without the vector-reuse rule in `AGENTS.md`: seed `--out` with the saved `.vectors` folder first.
  More than a few thousand new passages, `--new-text-vectors`, a different embedding model, or a different Ollama
  minor or major version needs the owner's OK first.
- A target is tuned to a few runs or to the sample's contents. Every time is the median of 3 sample runs on the same
  machine, each run's time in the note.
- A missed target is written down as a risk. It stops the part until the owner decides.

**Terms.** "The note" is `verification/ingest-speedup-2026-12-16.md` on the branch; every check writes there. The
branch forks from `741c4a3` and lacks 5.9, 8.1 and later work, so `master` is merged into it first; "master" then means
the `master` commit last merged in.

**Timing sample.** A fixed share of each input root, about 15%, chosen once by a hash of the relative path, not by
hand: whole Javadoc package folders (so a page and its package's links stay together), sample source folders, guide
files, config files and their picture descriptions. The file list is saved next to the note and used for every run.
The approved analysis is included only if ingest accepts it on the sample; otherwise the note says it is left out.
Aim: a sample ingest under 90 s on master.

---

## Part 0: output check (do first)

**Problem.** The record says the output is identical because the build ID is the same in every run. That does not
show it: the build ID is a digest of the input files, the recipe and runtime fingerprints and the SDK version
(`BuildContext.readInputs`, `app/cli/.../pipeline/BuildContext.java:159-197`), not of what ingest writes. Code that
writes different rows gives the same build ID. Part 2 needs this check anyway: a copied stage must give what a run
stage gives.

**Rule.** "Same output" means, for two ingests of the same sample:
- **Catalog:** every table of the build's SQLite file (`records`, `documentation`, `documentation_sections`,
  `knowledge_records`, `knowledge_dependencies`, `edges`, `reference_candidates`, `reference_resolutions`,
  `build_metadata`, `contract_metadata`) has the same rows, compared sorted. 5.9 part F did this once by hand
  (`verification/5-9-smaller-responses/part-c/reuse-f-compare.txt`); the script was not kept.
- **Keyword index:** the same stored fields per record ID, and the same terms with the same document frequency and
  total term frequency per field.
- **Hit lists:** the 20 search tasks, the 42 name queries and the 130 exact names give the same record IDs in the same
  order on a check server over each build (keyword only). Lucene breaks score ties by document number, so a change in
  document order can change hit order with the same index content.
- The ingest report: same counts, same failures.

**Tasks.**
- [x] Merge `master` into the branch (no rebase: the 2 commits stay as they are)
- [x] Pick the timing sample and save its file list
- [x] `tools/ingest-speed/compare_builds.py <staging A> <staging B>`: catalog and keyword index as above; one line per
  table or field; non-zero exit on any difference
- [x] Hit lists with `tools/compare-search/hit_lists.py` against two check servers (not needed: same index content and order, see the note)
- [x] Master against the branch, on the sample. The note gives the result.

**Acceptance.** Same output by every rule. If not, the 2 commits are fixed before any other part.

---

## Part 1: time per step, for the whole chain

**Problem.** The ingest report gives each stage a status only (`IngestionReport.StageEntry`,
`app/cli/.../pipeline/IngestionReport.java:58`). Part 2 needs to know what each stage costs; parts 3 and 4 need to
know which stage to speed up.

**Rule.** Every step of the chain reports its wall time in milliseconds: Docling conversion, each ingest stage and
the steps of `EXAMPLES_WORKFLOWS` (examples, config files, guides, explanation compile, sample links), embedding,
the keyword and vector index, validate, publish and activate. A step that is reused or skipped reports 0 and says so.
Times are not part of any digest.

**Tasks.**
- [ ] Step times in `IngestionReport` and `IngestPipelineRunner.writeReport`, and in `embed`, publish, activate and the
  Docling conversion
- [ ] 3 sample runs; the note gives the step table for the whole chain

**Acceptance.** A run's stage times add up to its total within 5%.

---

## Part 2: rebuild only what a change affects, embedding included (main part)

**Problem.** `ingest --reuse <bundle>` copies records, links and report coverage from a bundle made from the same
inputs and skips `CATALOG`, `RELATIONSHIPS` and `EXAMPLES_WORKFLOWS` (`ReusedRecords.STAGES`); the indexes are
rebuilt. A second run in the same folder took 75 s against 241 s. But code is not part of the build ID, so after an
extractor change `--reuse` copies records the new code would write differently, and the only safe choice today is a
full ingest. All three record stages write into one SQLite file, so `--reuse` copies all of them or none.

Embedding is part of every rebuild and today takes three manual steps: ingest stops with `VECTORS_MISSING` ("run the
embed command for build …, then repeat ingest", `EmbeddingsStage.java:29`), then `cli embed`, then ingest again.
`embed` reuses saved vectors by passage only inside its `--out` folder (`VectorCache`, `out/.vectors/<digest>/`), so a
new folder embeds everything unless someone first copies the `.vectors` folder by hand (the `AGENTS.md` rule). On
2026-12-16 that copy was skipped and all 126,381 passages were embedded.

**Rule.** Prior art: build tools such as Gradle and Bazel run a step again only when its inputs, its code or the
output of a step it reads have changed.
- Each stage has a key: its input files, its code, and the keys of the stages whose output it reads.
- Code is identified automatically. A developer does not have to bump a version string by hand for a rebuild to be
  correct. A change to code that a stage does not run does not change that stage's key.
- A stage whose key matches the previous build of the same `--out` folder is copied from it. The others run, in
  today's order.
- A copied stage plus run stages give the same output as a full ingest with the new code (part 0).
- **Every step reuses.** PDF and deck conversion converts only changed files; embedding embeds only passages whose
  text changed; the same rule for each step through activate. During the work, builds go to a check server only,
  never the live one.
- **Vectors are found, not copied by hand.** A rebuild uses the saved vectors of the previous build (same `--out`
  folder, or the build named by `--reuse`) without a manual `.vectors` copy. A passage whose text did not change
  keeps its vector.
- The embed guards stay: `TEXT_VECTORS_LARGE_RUN` above 5,000 passages, `TEXT_VECTORS_NOT_REUSED` for another model or
  Ollama version. A rebuild that would embed more than that stops and says how many passages changed and why.
- When in doubt, a stage runs. A wrong copy is worse than a slow rebuild.

**Tasks.**
- [ ] Map the whole chain in the note before any code: every step from Docling to activate, what each reads and
  writes, what it costs on the sample (part 1), and what it reuses today
- [ ] Stage keys and per-stage copying
- [ ] Reuse in conversion, embedding and the index steps; vectors and converted files found from the previous build
- [ ] Tests: a change to one stage's code runs that stage and the stages that read it, and copies the rest; a changed
  input file runs the stages that read it; no previous build runs everything; a change that alters 10 passages
  embeds 10, in one `ingest` command

**Acceptance**, on the sample, each case against a full sample ingest with the same code. Times include embedding.
The sample's vectors come from the saved live vectors (same passage text), so only changed passages are embedded:
- Change to guide extraction code, rebuilt through to a check server serving it: same output; only the passages whose text changed are embedded (the
  note gives the count); rebuild time at most 40% of the full sample ingest.
- Change to Javadoc extraction code: same output (most stages run; the note gives the time).
- No code or input change: same output; at most 15% of the full sample ingest.

---

## Part 3: catalog writes

**Problem.** In the 2026-12-16 profile the single writer thread spent about 60 s in SQLite `step` and about 15 s in
`prepare_utf8`. Ingest writes in batches of 2,000 records (`SqliteCatalogStore.BATCH_RECORDS`), but most write paths
prepare their SQL again for every row:
- `SqliteCatalogStore.put` (:421, :450, :467)
- `SqliteDocumentationStore.put` (:61, :71, :77, :80; one statement per section at :80)
- `SqliteRelationshipStore.put` (:360, :386), `putResolution` (:425, :442, :454), `putRecordLink` (:279, :306)

No write PRAGMAs are set. Indexes `edges_out`, `edges_in` and `knowledge_by_source` exist before the bulk load.

**Rule.** Writes stay on one thread and in the same order. A batched writer prepares each statement once and reuses
it until it closes. Section rows of one record go through one statement with `executeBatch`. Batched writers may set
`journal_mode`, `synchronous` and `cache_size` for the build; the published file opens and validates as today, with no
WAL file left next to it. Indexes may be created after the bulk load only if no stage reads through them while
writing.

**Tasks.**
- [ ] Statement reuse in the three stores; test: a bad record in a batch rolls back through its savepoint, as today
- [ ] PRAGMAs and index timing, each measured on its own

**Acceptance.** In a profile of a sample ingest, `prepare_utf8` samples at least 90% fewer than before this part; the
catalog-writing stages (part 1 times) at least 30% faster; same output.

---

## Part 4: parallel work in every step of the chain

**Rule.** Every step of the chain over 5% of the sample's chain time (part 1), largest first, Docling conversion
included. Independent work (files, pages, records, passages) runs on workers (`PageWorkers` or the same pattern;
the number of workers is an option, default the machine's cores, at most 8 for page parsing as today); writes,
numbering and Lucene adds happen in today's order. Lucene documents are
added in today's order (several threads adding to one `IndexWriter` give a document order that changes per run), or
part 0's hit lists show the same order.

**Acceptance.** Every step changed here at least 30% faster on the sample; the note lists every step over 5% and why
any of them was not changed; same output.

---

## Part 5: embedding speed

**Known.** `embed` sends 4 requests of 64 texts at a time (`--workers`, default 4). Ollama ran with `n_seq_max = 1`:
about 33 passages a second, GPU about 50%, RTX 3080 Ti. `OLLAMA_NUM_PARALLEL` is a server setting, not a version
change. Batched inference can give vectors that differ in the last bits, and text vectors are reused by passage hash,
so old and new vectors would mix in one index.

**Rule.** Measure on about 2,000 passages (allowed by the embed rule), setting off and at 2, 4 and 8, with `--workers`
matched: passages per second, GPU use, and the largest cosine difference per vector against the saved vectors.
Use the fastest setting whose vectors equal the saved ones. If the fastest setting gives different vectors, the owner
decides between a full re-embed (about 45 minutes of GPU today) and the fastest equal setting.

**Acceptance.** Passages per second at least 2× today's 33, with vectors equal to the saved ones; or the owner's
decision in the note.

---

## Done when

- Parts 0 to 5 pass on the sample, written in the note.
- `app/gradlew -p app test` passes (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`).
- `docs/roadmap.md` (Open work #2) and the sprint tracker are updated in the same merge.
- The owner reviews and merges. The first full ingest with this code is the next real build (Open work #1); the part 0
  check runs on it then, against the live build's catalog.

</frozen-after-approval>

## Code Map

- Stages: `app/cli/.../pipeline/PipelineStage.java` (`CATALOG`, `RELATIONSHIPS`, `EXAMPLES_WORKFLOWS`,
  `LEXICAL_INDEX`, `EMBEDDINGS`, `VECTOR_INDEX`, `VALIDATION`); wiring `IngestPipelineRunner.withCatalogStage`
  (:120-170); report `IngestionReport.java`, `IngestPipelineRunner.writeReport` (:367-432).
- Reuse: `app/cli/.../pipeline/ReusedRecords.java` (`STAGES`, `copy`, `restore`); used at
  `IngestPipelineRunner.java:225-264`.
- Build ID: `app/cli/.../pipeline/BuildContext.java` `readInputs`, `Inputs.digest`.
- Workers: `app/ingest-javadoc/.../javadoc/PageWorkers.java` (branch only).
- Writers: `app/catalog-sqlite/.../SqliteCatalogStore.java`, `SqliteDocumentationStore.java`,
  `SqliteRelationshipStore.java`; schema `SchemaCompatibility.java`.
- Indexes: `app/search-lucene/.../LuceneLexicalIndex.java` (:81-93), `LuceneVectorIndex.java` (:73-97).
- Embed: `app/cli/.../EmbedCommand.java` (`--workers`).
- Hit lists: `tools/compare-search/hit_lists.py` (on `master`); query sets as in spec 5.9's Code Map.

## Design Notes

Not owner intent; choices for the build:
- Code identity for a stage key: a hash of the class files the stage loads from its modules (not jar bytes, which carry
  timestamps). Per module is coarse but safe: a change in `ingest-guides` runs `EXAMPLES_WORKFLOWS` and the stages
  after it but copies `CATALOG` and `RELATIONSHIPS`; a change in `domain` runs everything.

## Spec Change Log

- 2026-12-17: owner: "make sure you only collect samples for your timing. dont try and spend an hour each time". All
  timing and output checks run on a fixed timing sample.
- 2026-12-17: owner: the reason for the work is the long rebuild after every small ingest change, not threading as
  such. Goal changed to rebuilding only the affected stages (new part 2); catalog writes and parallel stages follow.
  No full ingest or full cycle to test anything (owner).
- 2026-12-17: owner: the rebuild includes embedding. Part 2 now runs embedding inside `ingest` and finds the previous
  build's vectors itself.
- 2026-12-17: owner: "everything in between the raw file and the final api is called ingest". Part 2 covers the whole
  chain in the system diagram, Docling to activate.
- 2026-12-17: owner: the point is that tests and changes never redo everything; "one command" is not asked for and
  was removed.
- 2026-12-17: owner: "i want it all": every step fast in full, reuse, and tests on samples are all goals. Parts 1, 4
  and 5 widened to the whole chain; part 5 measures without waiting for the owner.
