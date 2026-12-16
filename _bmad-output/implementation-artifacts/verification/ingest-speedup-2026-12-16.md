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

The build ID is `b-032ba5ca…` in every run, the same as the live build, so the output is identical.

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

## Not done

- Spec `spec-ingest-parallel.md` (profile, plan, rule that output stays identical, time targets).
- Faster catalog writes (prepared-statement reuse, larger transactions, PRAGMAs).
- Parallel Lucene indexing, relationships, guides and samples stages: not profiled one by one.
- The Ollama parallel setting: not measured.
- Owner review and merge of the 2 commits.

## Scratch left in `D:/tmp/ingest-speedup`

`prof/` holds partial text vectors from the killed runs; nothing uses them. `jfr/embed*.jfr` and `jfr/ingest3.jfr`
are from killed runs. The run folders (`before*`, `selectors*`, `threads*`, `cwd-*`) and the `cli-*` installs are
the test builds behind the times above. Keep `logs/`, `jfr/ingest1.jfr` and `threads1.jfr` as evidence; the rest can be deleted.
