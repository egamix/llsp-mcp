# Ingest speedup: state on 2026-12-16

Branch `claude/ingest-speedup-c1ae31` (off `master`), not merged. Scratch folder `D:/tmp/ingest-speedup`.

## The request

The owner asked for a multithreaded ingest on 2026-12-03, 2026-12-10 and 2026-12-16. Until this branch, ingest
ran on one thread, and no reason for that was recorded.

## Done (2 commits, verified)

| Commit | Change |
|---|---|
| `fab0028` | jsoup CSS selectors are parsed once instead of on every `Element.is(String)` call |
| `8ab3e38` | Javadoc discovery, type pages and narrative pages run on up to 8 workers (`PageWorkers`); results merge in relative-path order; catalog writes stay on one thread |

Full ingest of the live inputs (Javadoc 2024.0.07 plus guides). Every run stops at the end with the expected
`VECTORS_MISSING` (exit 2), because no embed was run in that folder:

| Code | Runs (s) |
|---|---|
| master | 429, 302 |
| selectors parsed once | 300, 265 |
| plus page workers | 262, 219, 222, 241 |

The build ID is `b-032ba5ca…` in every run, the same as the live build. This does not show the output is identical: the build ID is a digest of the inputs (see the spec, part 0).

## Where the remaining time goes (profile `jfr/ingest1.jfr`, threaded code, 241 s run)

Native samples on the main thread (one sample is about 20 ms):

| Where | Samples | About |
|---|---|---|
| SQLite `NativeDB.step` (row writes and reads) | 2,979 | 60 s |
| SQLite `NativeDB.prepare_utf8` (statements prepared again and again) | 757 | 15 s |
| File open and list (`CreateFile0`, `FindFirstFile0`) | 347 | 7 s |

The catalog writes on the single writer thread are now the largest cost. The likely causes are statement
preparation per row, small transactions and default PRAGMAs. None of these was changed or measured on its own.

## Embed (Ollama)

- Rate: 5,056 passages per about 2.5 minutes (about 33 a second) with `embed`'s defaults (4 requests at a time,
  64 texts each), measured on the killed runs.
- The whole model is on the GPU (Ollama log: `offloaded 25/25 layers to GPU`, RTX 3080 Ti), but Ollama ran with
  `n_seq_max = 1`: it handles one text at a time. The 4 client requests queue, and the GPU waits between small
  texts while the CPU feeds it. Observed: `llama-server` about 160 % CPU, GPU about 50 %.
- Untested: `OLLAMA_NUM_PARALLEL` (for example 8) on the Ollama server so several texts run together. Measure on a
  sample of about 2,000 passages, never a full run.

## What went wrong

- The brief asked the session to profile every stage including embed, without the vector-reuse rule. It
  embedded into an empty folder: all 126,381 passages. It was killed 5 times. It read each kill as a crash and
  restarted, at last from a 6-try loop (`embed-loop.sh`). A profiling ingest it started after the first stop was
  killed too. About 25 minutes of GPU produced nothing.
- Fixed on `master` (`8c0ba27`): `embed` refuses a run of more than 5,000 passages without `--new-text-vectors`
  (`TEXT_VECTORS_LARGE_RUN`), and `AGENTS.md` states the embed rule for every session.
- The spec was added to the session's task list while it was already running. It should have come first.

## Not done: every improvement found so far

Ingest, largest first:

1. **Catalog writes (SQLite), about 75 s on the one writer thread.** Reuse prepared statements instead of preparing
   the same SQL per row (`prepare_utf8`, about 15 s), write in large transactions, set PRAGMAs (journal_mode,
   synchronous, cache_size) for the build, create indexes after the bulk load. Writes stay on one thread.
2. **Time per stage.** About half the main thread's samples carry no stage, because the stack depth was too short.
   Rerun with stage timers or `-XX:FlightRecorderOptions=stackdepth=256` before choosing the next stage.
3. **Lucene index build** (keyword and vector): one indexing thread; Lucene allows several writers into one index.
4. **Relationship resolution, samples and guides parsing:** single loops, not profiled one by one.
5. **Rebuild after a code change.** The same files are parsed again whenever the code changes the build ID.
   `ingest --reuse` copies records and links and rebuilds the indexes (checked equal in 5.9 part F); a second run
   in the same folder took 75 s against 241 s. Which stages a code change really invalidates is not worked out.

Embed:

6. **Ollama handles one text at a time** (`n_seq_max = 1`). Try `OLLAMA_NUM_PARALLEL` on the Ollama server and
   measure on about 2,000 passages. A correction: `embed` already sends 4 requests at once (`--workers`, default 4);
   it was wrongly said on 2026-12-16 to send one at a time, so more client requests alone will not help.

Found on the same day, outside ingest:

7. **Server catalog reads take turns:** `SqliteSymbolSource` has one connection and every method is `synchronized`.
   Fine for 5 users (about 1 ms a read); a connection per thread if load grows.
8. **`read-tools/5` page budget** is counted on the long `/4` form before compacting, so a `/5` page carries about
   half the records it could (`ReadTools.java:112`).

Process:

- Spec [`spec-ingest-parallel.md`](../spec-ingest-parallel.md) written 2026-12-17 (draft, for owner review). It covers
  items 1 to 6 and adds an output check: the build ID hashes the inputs, not what ingest writes, so the same build ID
  above does not show the output is identical. The 2 commits are checked with it first.
- Owner review and merge of the 2 commits.

## Scratch left in `D:/tmp/ingest-speedup`

`prof/` holds partial text vectors from the killed runs; nothing uses them. `jfr/embed*.jfr` and `jfr/ingest3.jfr`
are from killed runs. The run folders (`before*`, `selectors*`, `threads*`, `cwd-*`) and the `cli-*` installs are
the test builds behind the times above. Keep `logs/`, `jfr/ingest1.jfr` and `threads1.jfr` as evidence; the rest can be deleted.

## Part 0 of the spec (2026-12-17)

Spec: [`spec-ingest-parallel.md`](../spec-ingest-parallel.md). Branch at `master` `d98f87e` (merged in, `cdbe08f`).

**Tools.** `tools/ingest-speed/compare_builds.py` compares two `--out` folders: every catalog table (rows sorted), the
ingest report's counts and failures, the guide and picture reports, and the keyword index twice with
`IndexDigest.java`: by record ID (content) and in document order (search ties follow it). `make_sample.py` builds the
timing sample, `run_sample.sh` times one sample ingest.

**The 2 commits, full inputs, no new run.** The full runs of 2026-12-16 were still in `D:/tmp/ingest-speedup`
(`before`, `before2` on the old `master` base `741c4a3`; `threads1`, `threads2` with both commits):

| Pair | Catalog | Index content | Index document order |
|---|---|---|---|
| `before2` vs `threads1`, `threads2` | identical (file bytes equal) | identical | identical |
| `before` vs `threads1` | identical (file bytes equal) | identical | **differs** |
| `before` vs `before2` (both `master`) | identical | identical | **differs** |
| `threads1` vs `threads2` | identical | identical | identical |

The 2 commits give the same output. Hit lists on check servers were not run: both builds have the same index content
in the same document order and the same server code, so keyword hits cannot differ.

**Found: the keyword index's document order is not repeatable on `master`.** Two `master` runs of the same inputs
gave the same index content in a different document order (`before`: 3 segments, `before2`: 10).

Effect (corrected 2026-12-17; first written as "tied hits can swap"): ordinary keyword search breaks score ties by
record ID (`LuceneLexicalIndex.ORDER`), so its hits do not depend on document order. Document order matters only when a
search reaches its work or time limit: the top hits are then taken with Lucene's own top-k, which breaks ties by
document number. It also makes two builds of the same inputs differ in bytes, which the output checks must allow for.

Cause, checked: ingest adds documents in record-ID order. `before` has 5 places where the stored order breaks that
order; `before2`, `threads1` and a keyword index built twice more from the `before2` catalog have none. Lucene's
default merge policy (no setting in `app/search-lucene`) may merge segments that are not next to each other; which
merges finish before the commit depends on timing. With the default policy, 5,000 tiny documents (2 per segment)
broke the order in 5 of 5 runs, with 2 to 6 segments.

Fix (`AddOrder.keep`, used by `LuceneLexicalIndex` and `LuceneVectorIndex`): `LogByteSizeMergePolicy`, which merges
neighbouring segments only, so the stored order is always the order documents were added. Checked: `AddOrderTest`
(same 5,000-document case, and after `forceMerge(1)`); the keyword index built from the full `before2` catalog with
the fix has no order breaks and equals a normal build in content and order (54.6 s); a sample ingest with the fix is
identical to the branch sample run (21.2 s). Not checked on real vectors: the vector index uses the same setting before
its `forceMerge(1)`, but no embedding was run.

**Timing sample.** `make_sample.py --share 15` (list in [`ingest-speedup/sample-files.txt`](ingest-speedup/sample-files.txt),
4,200 files): 256 of 1,763 Javadoc package folders, 68 of 508 sample package folders, 137 of 931 guide pages and decks
(plus `docs/samples.html` and the allowlist), 77 of 540 config files; all picture descriptions. The approved analysis is
left out: on the sample it fails with `EXPLANATION_COMPILATION_FAILED: STALE_OR_MISSING_STAGED_EVIDENCE` (its cited
sources are not all in the sample). Every run ends at the expected `VECTORS_MISSING` (exit 2).

| Code | Sample runs (s) | Median |
|---|---|---|
| `master` `d98f87e` | 29.8, 29.1, 29.9 | 29.8 |
| branch `e3f2985` (both commits) | 23.3, 21.2, 22.2 | 22.2 |

Output on the sample: `master` vs `master`, branch vs branch and `master` vs branch are identical (catalog, reports,
index content and document order). JDK 25 (`master` now builds with it).

Part 0 acceptance: pass.

## Part 1 of the spec (2026-12-17): time per step

Each ingest run writes `ingestion-times.json` next to `ingestion-report.json`. It is a separate file so that equal
inputs still give a byte-equal report. embed, publish-staged, activate and the Docling converter print `TIME` lines.
`tools/ingest-speed/run_sample_chain.sh <cli> <name>` runs the whole chain on the timing sample into a check index
(`D:/tmp/ingest-speedup/check-<name>`, port 8768, never the live index):

1. ingest (stops at `VECTORS_MISSING`)
2. embed, seeded from `D:/tmp/5-9-f/staging/.vectors` (same model and Ollama 0.40.22; 1 new passage)
3. ingest again
4. publish-staged
5. activate

Docling is not in the chain: the sample uses converted guides. The converter prints a `TIME` line per file and in total.

Median of 3 runs (e1–e3, commit after 99d9503). Logs are `D:/tmp/ingest-speedup/logs/e*-chain.log`, `e*-ingest*-times.json`.

| Chain step | Seconds |
|---|---|
| ingest 1 | 22.5 |
| seed vectors (copy) | 0.6 |
| embed | 28.0 |
| ingest 2 | 26.2 |
| publish | 4.6 |
| activate | 3.7 |
| **chain** | **86.3** |

Ingest steps (in seconds). An empty cell means the step did not run in that ingest. Steps named "EXAMPLES_WORKFLOWS: …"
are parts of EXAMPLES_WORKFLOWS. A resumed stage's time is its resume check.

| Step | ingest 1 | ingest 2 |
|---|---|---|
| read inputs | 0.5 | 0.4 |
| prepare | 0.3 | 0.3 |
| CATALOG | 5.2 | 4.4 (runs again on resume) |
| RELATIONSHIPS | 3.3 | 0.0 resumed |
| EXAMPLES_WORKFLOWS | 5.6 | 5.6 (runs again on resume) |
| · examples | 2.4 | 2.2 |
| · config files | 0.2 | 0.2 |
| · guides | 1.2 | 1.3 |
| · sample links | 1.8 | 1.9 |
| LEXICAL_INDEX | 5.8 | 1.8 resumed (check only) |
| EMBEDDINGS | | 3.1 |
| VECTOR_INDEX | | 7.8 |
| VALIDATION | | 1.7 |
| write report | 0.6 | 0.5 |
| **total** | **21.2** | **25.5** |

Embed steps (run e1; e2 and e3 are within 0.5 s):

| Embed step | Seconds |
|---|---|
| open models (ONNX reference, catalog) | 6.2 |
| text probe (25 texts, ONNX and Ollama) | 10.4 |
| saved-vector check (17,321 passages) | 2.0 |
| embed passages (1 new) | 0.1 |
| picture probe | 7.0 |
| saved-picture check (371 files) | 1.5 |
| **embed total** | **27.7** |

Acceptance: the top-level steps add up to 100.0% of the ingest total in all 3 runs, and to 98% for embed (27.2 of
27.7 s). The 5% rule is met.

What the times show, for parts 2–5 (facts only, not yet changed):

- The resume run does CATALOG and EXAMPLES_WORKFLOWS again (10 s of 25.5 s), even though their inputs did not change.
  This is reuse work (part 2).
- With nothing to embed, embed takes 28 s. The probes and opening the models take 24 s of that. This is reuse work
  (part 2), because the probe results depend only on the model and runtime.
- VECTOR_INDEX (7.8 s) is the largest stage of the second ingest.
- The first chain run (c1) took 222 s instead of 86 s because it started right after a Gradle build while the machine
  was busy. It was not used.

## Part 2 of the spec (2026-12-17): reuse

### The chain today

Times are part 1 medians on the sample (first ingest / second ingest).

| Step | Reads | Writes | Sample s | Reuse today |
|---|---|---|---|---|
| Docling convert | PDF, PPTX, notes baselines | guide `.md` with source and converter hashes in the header | not in sample | Per file: `UNCHANGED` when the source, baseline, converter and worker hashes match |
| read inputs | every input root | build ID | 0.5 | File hashes are cached in `out/.file-hashes.json` |
| CATALOG | Javadoc, picture descriptions | API records and documentation in `catalog.sqlite`, `ingestion-coverage.bin`, `javadoc-pictures.json` | 5.2 / 4.4 | Same build folder only, and only when the stage had no recoverable failure. `--reuse <bundle>`: only for the same inputs and the same toolchain |
| RELATIONSHIPS | Javadoc, API records | `edges`, `reference_resolutions`, `reference_candidates` | 3.3 / 0 | Same as CATALOG |
| EXAMPLES_WORKFLOWS | samples, config, guides, approved analysis, picture descriptions, API records | EXAMPLE, GUIDE and NARRATIVE records, documentation, edges, `guides-report.json` | 5.6 / 5.6 | Same as CATALOG |
| LEXICAL_INDEX | catalog | `lexical-index` (commit data names the build) | 5.8 / 1.8 (check) | Same build folder only |
| `cli embed` (separate command) | catalog, Ollama, ONNX reference model | `out/.vectors/<identity>/`, `embedding.json` | 28 (24 of it: opening the models and the two probes) | A passage with saved vector text is not embedded again, but only inside the same `--out` folder |
| EMBEDDINGS | catalog, saved vectors | `embeddings-report.json` | 3.1 | Same build folder; checked again on resume |
| VECTOR_INDEX | catalog, saved vectors | `vector-index` (commit data names the build) | 7.8 | Same build folder; checked again on resume |
| VALIDATION | catalog, indexes | report | 1.7 | Always runs |
| publish-staged | staging folder | copy in the index root | 4.6 | None |
| activate | index root | active build | 3.7 | None |

Two faults in today's reuse:
- The code is not part of the build ID. After a code change with the same inputs, ingest resumes the same build folder
  and skips the stages the old code finished. The output can then differ from a full ingest with the new code.
- The second ingest runs CATALOG and EXAMPLES_WORKFLOWS again (10 s of 25.5 s): a stage with a recoverable failure is
  not checkpointed, so every resume runs it again.

### Design

- **Code identity.** The digest of every class and resource file in the app's own jars (`*-0.1.0-SNAPSHOT.jar`, or
  the class folders in tests), per module, plus the names of the other jars (names carry versions). Jar bytes are
  not used, because a jar carries timestamps. It becomes part of the build ID, so a build folder always holds the work
  of one input set and one code.
- **Stage keys,** a chain in stage order:
  - Javadoc key (CATALOG, RELATIONSHIPS): SDK version, profile, recipe and runtime; Javadoc files; picture
    descriptions; the code of every module except `ingest-examples`, `ingest-guides` and `ingest-trainings`.
  - Examples key (EXAMPLES_WORKFLOWS): Javadoc key; samples, config, guides, trainings, approved analysis; the code of
    those three modules.
  - LEXICAL_INDEX: Examples key. VECTOR_INDEX: Examples key and the identity of the selected vectors.
- **Copy from the newest earlier build of the same `--out`** with matching keys:
  - Javadoc key matches: copy that build's catalog as it was after RELATIONSHIPS (a snapshot each build keeps), with
    coverage, Javadoc pictures and the recorded failures. Then run the rest.
  - Examples key matches too: copy the final catalog, guides report and failures, and the indexes whose keys match.
    The index files are hard-linked, then committed again with the new build in the commit data.
  - Nothing matches, or a copy fails: the stage runs (when in doubt, run).
- **A stage with a recoverable failure** is checkpointed together with its failures. Resume and copies carry the
  failures, as `--reuse` already does.
- **Embedding inside ingest:** `ingest --ollama-model …` embeds the passages with no saved vector, keeping the
  5,000-passage and same-producer guards. The probe result is saved with the vectors, keyed by the model digest and
  Ollama version, so an unchanged model is not probed again.

Estimate before any code (part 1 times, to check against measurements): a guide-code change runs read inputs, a
catalog copy, EXAMPLES_WORKFLOWS, LEXICAL_INDEX, the embed checks, VECTOR_INDEX and VALIDATION, about 27 s. A full
sample ingest with embedding in one command is about 52 s. 27 s is about 52%, more than the 40% target. Reaching
40% needs faster index stages (part 4) or indexes that update only the changed records. Measured times decide.

### Results (2026-12-17)

Done (commits 31ea60e, 4bfe9c6):
- The code is part of the build ID (`CodeIdentity`).
- CATALOG and RELATIONSHIPS are copied from an earlier build of the same `--out` with the same Javadoc key
  (`EarlierBuild`, `EarlierBuildTest`).
- A stage with only recoverable failures is checkpointed with its failures, so a resume does not run it again.
- `embed` reuses the probe result of the same model and producer, and opens the ONNX model only when needed.

Not done: embedding inside `ingest`. AD-9 forbids network calls in ingest, and Ollama is "the only network client
in the app, and only for embed". The owner decides.

Script: `tools/ingest-speed/run_reuse_cases.sh <base cli> <guide-change cli> <javadoc-change cli>`. Every case
runs in one `--out` folder (`D:/tmp/ingest-speedup/reuse`) as ingest, then embed, then ingest again when ingest stops
for vectors. Log and times: `D:/tmp/ingest-speedup/logs/reuse.log`, `reuse.time`. The test code changes were
built into separate CLIs and are not committed:
- Guide code: in `HtmlGuideExtractor.admonition`, a `caution` admonition becomes `warning` (3 admonitions in the
  sample; 0 passages changed text, so 0 were embedded).
- Javadoc code: an unused constant in `JavadocCatalogSource` (class bytes change, output does not).

| Case | Run 1 | Run 2 | Run 3 | Median s | Share of full | Target | Result |
|---|---|---|---|---|---|---|---|
| Full sample ingest (saved vectors and probe results) | 47.8 | 47.9 | 46.9 | 47.8 | 100% | | |
| No change | 7.6 | 7.7 | 7.5 | 7.6 | 16% | ≤ 15% | **missed** |
| Guide-code change | 43.2 | 40.5 | 40.1 | 40.5 | 85% | ≤ 40% | **missed** |
| Javadoc-code change | 50.2 | 47.8 | 48.4 | 48.4 | 101% | time only | |

Output: the guide-change rebuild against a full ingest with the same code in a fresh folder (`compare_builds.py`):
**IDENTICAL**. Catalog tables, report coverage and failures, guides and Javadoc picture reports, and the keyword index
content and document order are the same. The vector index is not compared by the script.

Where the guide-change time goes (run 3): first ingest about 17 s (read inputs 1.7, copy 0.1, EXAMPLES_WORKFLOWS
5.6, LEXICAL_INDEX 5.8, then the stop for vectors); embed 6.2 s for 0 passages (opening models 2.8, saved-vector
checks 2.9); second ingest 17.7 s (read inputs 1.7, keyword index check 2.3, EMBEDDINGS 3.3, VECTOR_INDEX 7.6,
VALIDATION 1.8, report 0.5). About 2 s per command is JVM start and model hashing.

Where the no-change time goes: read inputs 1.7, keyword index check 2.3, VALIDATION 1.8, report 0.7, JVM start.

Why the guide target is missed: copying stops at the Javadoc stages. Everything after EXAMPLES_WORKFLOWS reads the
whole catalog, so a changed guide rebuilds both indexes in full, and three commands do read inputs, the vector checks
and the start-up three times. What would close the gap, for the owner to choose:
1. Embedding inside `ingest` (one command): saves one JVM start, one read of the inputs, and one of the two vector
   checks, about 10 s. Needs an AD-9 change.
2. Indexes updated in place: copy the earlier build's keyword and vector index and replace only the records whose
   text changed. Saves most of 13 s. A full build adds documents in ID order, so the document order would differ;
   search ties are broken by record ID, so results stay the same, but the part 0 check would show ORDER.
3. Part 4 (parallel index building) first, then measure again.

## Threads and SQL (2026-12-17)

One sample ingest per change; `compare_builds.py` gave IDENTICAL output each time (the build ID is ignored).

- Keyword index: up to 8 consecutive slices built on their own threads and catalog connections, joined in ID order.
  5.7 → 4.4 s.
- Catalog stores compile each SQL statement once per connection (`StatementCache`). RELATIONSHIPS 3.3 → 2.4 s,
  CATALOG 5.0 → 4.6 s.
- Code identity unpacks only the app's own jars. read inputs 1.8 → 0.5 s.
- Examples: sample files parsed on several threads, stored in file order. 2.1 → 1.15 s.
- Sample ingest in total: 22.0 → 16.8 s.

Not changed:

- "sample links" (1.7 s on the sample) is mostly the first catalog reader opened in the process: JVM warm-up of
  the open check. Later opens take about 0.06 s.
- Vector index, first try: Lucene's merge workers on many small flushed segments were slower (7.5 s against 6.3 s):
  each segment built its graph on the main thread, then the merge built it again.

Vector index on threads (owner: use Lucene's own multi-threading):

- Up to 8 slices are indexed on their own threads and catalog readers, joined in ID order, then merged into one
  segment by Lucene's HNSW merge workers (default format and graph settings).
- Build alone 6.3 → 3.2 s; VECTOR_INDEX in the sample chain 7.9 → 5.0 s; the whole sample chain 86 → 73 s.
- The merged graph depends on thread timing. On the sample, 300 queries (stored vectors): recall@10 against exact
  search 0.986 for both the one-thread and the threaded index; 281 of 300 top-10 lists are equal, 296 first hits.

Bulk-load settings (2026-12-17): the build's batched writers set `synchronous=OFF`, a 256 MB page cache and
in-memory temp storage; the rollback journal stays, so savepoints and a killed process roll back as before, and no
journal or WAL file is left. Sample: CATALOG 4.5 → 3.9 s, RELATIONSHIPS 2.4 → 2.2 s; same output. A profile after
this shows about 1 s of SQLite work in CATALOG; the rest is HTML page parsing on the 8 page workers.

Catalog readers checked once (2026-12-17): ingest stages get readers from `SqliteSymbolSource.Readers`. The first
reader checks the file in full; later readers are plain read-only connections that confirm the file is unchanged
(size, modification time, SQLite file change counter, build identity). After a write the next reader is checked in
full again. No connection is held between readers, so writers are not blocked. Full-SDK catalog file (read only, no
ingest): full check 16 s cold, 0.44 s warm; a shared reader 0.001 s. About 20 reader opens per chain read from the
code. Sample: no visible change (a check there takes 0.06 s); sample chain output IDENTICAL.
