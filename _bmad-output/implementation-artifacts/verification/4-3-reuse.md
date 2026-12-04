# Reusing stored records (`ingest --reuse`)

Measured 2026-12-04 on the full 2024.0 inputs of the hybrid test build `b-f18b8d9f…`. Outputs went to a
scratch folder; the configured server and its builds were not touched.

| Run | Result | Time |
| --- | --- | --- |
| 1. Reuse `b-f18b8d9f…` without a model | Keyword-only build `b-8cb4ef60…`, published | 13 min 25 s |
| 2. Reuse `b-8cb4ef60…` with the model, saved vectors copied | Records copied, then stopped for `embed` as documented | 11 min 26 s |
| 3. `embed` | 0 of 124,217 passages to embed | 1 min 13 s |
| 4. Repeat run 2 | Same build ID as the original, `b-f18b8d9f…`, published | 14 min 55 s |

- All nine compared tables equal the ingested build after runs 1, 2 and 4: 139,494 records, 142,063
  sections, 183,116 edges.
- The final report differs from the original's only by `reusedFrom`. Run 1 differs only in build and
  model fields, `reusedFrom` and stage statuses. All 31,158 recorded failures are carried over.
- Both source bundles keep every file checksum.
- Lexical index files differ in how Lucene split them. Search was not compared; both bundles
  passed publication checks.

## Where the time goes

The first ingest of this build took 34 minutes: about 19 reading every source file to check its hash and
15 for the rest. With `--reuse`, hashing took about 10 to 11 minutes and the rest about 2.5 (run 1). Hash time
depends on the file cache: an earlier run took 17 minutes and one resumed run about 1. So `--reuse`
saves about 13 minutes per ingest of the full SDK. It does not shorten hashing, which is how it proves the
inputs are unchanged. The 47-minute embedding is saved by the vector cache, not by `--reuse`.

## The live build is refused

The approved task named `b-a8f8520e…` as the source. It is refused with `REUSE_REFUSED: INPUTS`
(found after 18 minutes of hashing). That build was not made by `ingest`: a one-off script made it from an
earlier build and derived its ID from that build, not from its source files. Nothing in it
shows which inputs it came from. Its records equal the ingested test build's in every compared table. The
ingested test build stands in for it above. The copy of the live build kept its checksums.
