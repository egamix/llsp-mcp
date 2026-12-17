# Run the luciad server

See the [roadmap](roadmap.md) for supported inputs, corpus coverage and open work.

The luciad server indexes your Luciad SDK's Javadoc, sample code, and guides for coding agents.
It serves them over MCP (Streamable HTTP, optionally stdio) at `http://127.0.0.1:8766/mcp`.
Agents connect through the [luciad plugin](../README.md#-get-started).

Serving needs no access to the original documentation folders: everything is read from the
published index. Keyword search needs no model. [Hybrid search](#hybrid-search) needs a local
embedding model and makes no network calls.

## 1. Build

Requires JDK 25 (see the [development guide](development-guide.md#prerequisites)). From the repository root:

```powershell
./app/gradlew.bat -p app :cli:installDist     # Linux/macOS: ./app/gradlew -p app :cli:installDist
```

The command is then `app/cli/build/install/cli/bin/cli.bat` (Linux/macOS: `.../bin/cli`). The
examples below call it `cli`.

## 2. Configure

Copy `application.example.yaml` to `application.yaml` and edit it:

```yaml
indexRoot: ./luciad-index        # where published builds are kept; relative to this file
sourceDefault: "2024.0"          # label of the SDK source this server serves
port: 8766                       # HTTP port; agents connect to http://127.0.0.1:<port>/mcp
stdio: false                     # also serve MCP on stdin/stdout
# embeddingModel: ./embedding-model   # only for builds with vectors; relative to this file
# lexicalFallback: false             # true: serve keyword-only when vector search is unusable
# rerankModel: ./rerank-model         # optional cross-encoder for the top hybrid hits; relative to this file
# rerankMaxTokens: 256                # tokens per query-passage pair for the reranker, 128 to 512
# rerankDevice: cpu                   # cpu (default) or gpu; gpu needs the GPU build, see deploy/gpu
# bindAddress: "127.0.0.1"            # IP address to listen on; "0.0.0.0" inside a container
```

Quote values that look like numbers (`"2024.0"`): unquoted, YAML reads them as numbers and the file
is rejected. Unknown keys, duplicate keys and malformed values are rejected too. Every command below
reads `application.yaml` from the working directory, or the file given with `--config <file>`
directly after the command name.

## 3. Ingest

Collect the local sources for one SDK release. To include training PDFs or decks,
[convert them to Markdown first](#converted-pdf-and-slide-deck-guides).

```powershell
cli ingest --javadoc "<install>/docs/reference/LuciadLightspeed" --samples "<install>/samples/src" --guides <guides-dir> --out <staging-dir> --sdk-version 2024.0
```

- `--javadoc`: the SDK's Javadoc root (the folder with `index.html` and `com/`).
- `--samples`: the SDK's sample sources. Classes and methods or constructors of three or more
  lines become searchable example records linked to the SDK symbols they use. Point it at an
  empty folder to skip samples.
- `--guides`: a folder of guide articles (`.html`) and converted decks (`.md`). Only files matching a
  glob in `guides-allowlist.txt` at its root are read, one pattern per line, paths relative to the
  folder (for example `articles/tutorial/**/*.html`). Each article section or deck `## ` section
  becomes a searchable guide record citing its path, heading anchor and section; Javadoc links and
  Luciad names in it that resolve to one catalog record become `SEE_ALSO` links. Without the
  allowlist file no guide is read; the report says so. Pass an empty folder to skip guides.
  To include the official sample descriptions, copy the SDK's `docs/samples.html` to the same
  relative path under this folder and allowlist `docs/samples.html`. Each sample card becomes a
  searchable guide with its original file and line range.
  Pictures are kept when their files sit beside the HTML as in the SDK: copy each article's
  `images` folder with it, and the SDK's `docs/img/thumbs` to `docs/img/thumbs` for the sample
  cards. Each kept picture becomes a `PICTURE` block where it appears, with its path, file hash,
  pixel size, alt text and caption; the file itself is not copied into the index. Pictures outside
  the page content (the site logo), icons whose larger side is at most 64 pixels and missing files
  are left out and counted under `pictures` in the report.
  Javadoc pictures need no copy: the `doc-files` pictures are read from the Javadoc folder by the
  same rule and counted under `javadocPictures` in the report.
- `--config` (optional): a folder of SDK configuration files under their paths in the install. Make it with
  `python -I tools/config-files/collect.py "<install>" <config-dir>`: it copies the Lucy add-on lists and `.cfg`
  files under `config/`, the sample configuration under `samples/resources/samples/`, SLD styles, files
  attached to the documentation articles, build scripts, `samples/index.xml` and the launch scripts in the
  install root (540 files for 2024.0.07); data sets are left out. Each file becomes one searchable example
  record titled with its install path, with its text verbatim and a `USES_TYPE` link to every `com.luciad`
  class it names, so `get_relationships` on an add-on class (direction `IN`) finds the add-on files and
  configuration that load it. A build without `--config` keeps its build ID.
- `--out`: a staging folder outside every input folder.
- `--sdk-version`: the version label stored with every record and shown in citations. Use the same
  label for preparation, ingestion, publication, and activation.

### Include an approved explanation batch

Review the proposed claims and their cited lines before publication. Record the authorized
owner's decision in an [analysis approval](contracts/analysis-approval.schema.json) with version
`analysis-approval/1` and the exact `owner`, `outputDigest`, `contextDigest` and `evidenceDigest`.
Supply the frozen context directory, package and approval together.

```powershell
cli ingest --javadoc "<install>/docs/reference/LuciadLightspeed" --samples "<install>/samples/src" --guides <guides-dir> --out <staging-dir> --sdk-version 2024.0 --analysis-context <frozen-context-dir> --analysis-package <package.json> --analysis-approval <approval.json>
```

Stage the SDK's HTML articles and converted Markdown decks under that one guide root, and
allowlist both sets. Preserve the decks' paths relative to the frozen guide root. The Java
citations use paths relative to `samples/src`. The compiler checks every cited range against
the frozen bytes and the staged documentation. It uses the staged Javadoc catalog for exact
API links. Ambiguous and unresolved mentions remain available as cited notes in `get_record`.
An invalid or ungrounded batch aborts staging before publication.

Add `--analysis-groups <idea-groups.json>` to link each idea to the guide sections, sample files
and pictures of the 3.12 group it was written from. `tools/idea-groups/idea_links.py` writes the
file (`idea-groups/1`) from the grouping output, a claim-to-group map and the catalog of the build
the ideas go into; it leaves out records that build lacks. Ingest stores `IDEA_MEMBER` links to
the sections and samples and `IDEA_PICTURE` links to the record that shows each picture, with the
group and the grouping reason as evidence. A record named in the file that the build lacks, or a
claim the batch lacks, aborts staging. The file is kept with the approved batch and its links are
checked again on publication and on every load.

A full LuciadLightspeed SDK (about 17,600 pages and 2,000 sample files) takes 20–30 minutes.
Problems in individual pages or samples, such as members without a description or a sample that
doesn't parse, are recorded in the report and the run continues; add
`--failure-policy fail-fast` to stop at the first one instead. If a run is interrupted, run the
same command again: completed stages are skipped.

`ingest` saves each source file's hash in `<out>/.file-hashes.json`. The next `ingest` into the same
`--out` checks every file's size and times, and hashes only new or changed files. A file edited without a
change to its size or times is missed; add `--verify-hashes` to read every file. Parsing still reads the
sources.

`--picture-descriptions <folder>` adds written picture descriptions. The folder holds `*.jsonl` files with
one picture per line: `sha256` (the picture file's hash), `kind`, `summary`, `description` and
`searchTerms`. Each description is added after the caption of the picture's block on every page that
shows the picture, so keyword and vector search find the page by what the picture shows. Pictures are
not records or a source of their own. The descriptions are part of the build's inputs: a changed file
gives a new build ID, and `--reuse` refuses a bundle made without them. The written descriptions are
in `local/picture-descriptions/`, which git ignores because deck descriptions are confidential like the
converted decks ([local inputs](../local/README.md)).

Progress goes to stderr. The build ID is the `b-...` folder created under `--out`;
`<out>/<buildId>/ingestion-report.json` lists what was stored, what was skipped and why.

## 4. Publish, activate and serve

```powershell
cli publish-staged <staging-dir> 2024.0 <buildId>
cli activate 2024.0 <buildId>
cli serve
```

- `publish-staged` checks the build and copies it into `indexRoot` as an immutable bundle. Run
  `cli validate 2024.0 <buildId>` to re-check a published bundle at any time.
- `activate` points the server at that bundle.
- The current runtime uses storage schema 5. Rebuild schema 4 bundles before serving them with
  this runtime. The active pointer changes after bundle admission succeeds.
- `serve` prints `Luciad MCP listening at http://127.0.0.1:8766/mcp` when ready. On a full SDK,
  startup takes about a minute while it validates the bundle. Logs go to stderr.
- The server runs on Micronaut 5 (Netty) with the official MCP Java SDK (code in `app/mcp`, started by
  `McpApplication`). It fetches nothing at runtime: no downloads, no model pulls. Over HTTP it answers each request with JSON, without sessions or streaming. With
  `stdio: true` the tools are served over standard input and output instead of HTTP; `/health` stays on HTTP.
- `/mcp` accepts only the host names `127.0.0.1:<port>` and `localhost:<port>` (else 421), and refuses requests
  from a web page whose origin is not `http://127.0.0.1:<port>` or `http://localhost:<port>` (403). Agents send no
  origin and pass.
- Requests to `/mcp` with a repeated field name, data after the JSON value or a request ID over 4 KB get 400;
  bodies over 8 MB get 413.
- `GET /health` answers 200 with status `UP` while a validated build can serve tool calls and 503 with status
  `DOWN` when it cannot. It accepts any host name, so container probes can call it on the pod
  address; `/mcp` keeps its host check.
- Each tool call writes one line to stderr: time, transport, tool, outcome (`OK` or the error code), milliseconds
  and response bytes, for example
  `2026-12-17T10:15:02.114Z mcp transport=http tool=search_knowledge outcome=OK ms=412 bytes=9120`.
  Request arguments are never logged. HTTP requests refused before they reach a tool (status 400 or higher, such
  as `421` for a host name that is not allowed) get a `http status=... method=... path=... host=...` line.

To update, ingest and publish a new build, then `activate` it while the server runs. The server
notices within two seconds, validates the new build (about a minute for a full SDK) and then
switches to it. Requests already running finish on the old build, and a build that fails
validation is not switched to. Old bundles stay on disk until you delete them.

The server binds to `127.0.0.1` and rejects requests whose `Host` or `Origin` header is not
`127.0.0.1:<port>` or `localhost:<port>`. In a container, set `bindAddress: "0.0.0.0"` and publish the same port
on the machine's loopback (`-p 127.0.0.1:8766:8766`); the header check stays. Run one server per port.

## Hybrid search

Hybrid search also finds text worded differently from the query, and merges those hits with keyword
hits. Exact symbol matches still come first. A build has it only if it was ingested with
`--model`; other builds stay keyword-only.

Prepare the model folder once. Download `tokenizer.json`, `onnx/model_quantized.onnx` and
`onnx/model_quantized.onnx_data` from `onnx-community/embeddinggemma-2-ONNX` at revision
`daa72c51243991dfcaf9f9137d2c573d8f7790c0`, keep their relative paths, and run:

```powershell
python tools/embedding-model/prepare_model.py <downloaded-dir> <model-dir>
```

The script checks the file hashes and makes query embedding several times faster. Do not use the
`fp16` files: the model card says they silently give wrong vectors.

Then build in three steps, using the same `ingest` command both times:

```powershell
cli ingest --javadoc ... --out <staging-dir> --sdk-version 2024.0 --model <model-dir>
cli embed --out <staging-dir> --sdk-version 2024.0 --build <buildId> --model <model-dir> --ollama-model embeddinggemma-2:270m-q8_0-text
cli ingest --javadoc ... --out <staging-dir> --sdk-version 2024.0 --model <model-dir>
```

- The first `ingest` stores the documentation and stops at the embedding stage, saying to run `embed`.
- `embed` saves the document vectors under `<staging-dir>/.vectors`. Interrupted runs and later
  builds reuse them. With `--ollama-model` it uses Ollama, on a literal loopback address only
  (`--ollama-url`, default `http://127.0.0.1:11434`). Without it, the in-app model runs on the CPU
  (`--workers` sets how many at once). Ollama is accepted only when fixed probe texts embedded both
  ways reach cosine 0.999.
- Saved text vectors belong to one model, runtime and Ollama release. A patch update (0.40.21 to
  0.40.22) reuses them: `embed` copies them under the new version and embeds only changed passages;
  picture vectors likewise. The probe still checks the new version against the in-app model. After a minor or major update
  (0.40 to 0.41), `embed` stops with `TEXT_VECTORS_NOT_REUSED`, names both, and embeds nothing,
  because it would redo every passage (about 45 minutes for the full SDK). Use the same release, or
  pass `--new-text-vectors` to embed them again.
- A run that would embed more than 5,000 passages stops with `TEXT_VECTORS_LARGE_RUN` before it saves
  anything, for example in an empty `--out` folder. Copy saved vectors into `<out>/.vectors` first, so
  only changed passages are embedded, or pass `--new-text-vectors` to embed them all.
- The second `ingest` skips finished stages and builds the vector index from the saved vectors.
  `ingest` never calls a model.

To make pictures searchable too, add a multimodal Ollama model and the folders given to `ingest`
to the `embed` command:

```powershell
cli embed ... --ollama-model embeddinggemma-2:270m-q8_0-text --picture-model embeddinggemma-2:440m-q8_0-text-vision --javadoc <javadoc-dir> --guides <guides-dir>
```

Each stored PNG, JPEG or GIF picture is read from those folders, checked against the hash stored at
ingest, and embedded once, however many pages show it. SVG pictures keep only their caption. The
picture model is accepted only when its text vectors match the in-app model on the probe texts
(cosine 0.999); text vectors already saved are reused. A missing or changed picture file stops the
run before anything is saved. A search hit on a picture returns the section that shows it.

Publish and activate as before, and set `embeddingModel` to `<model-dir>` before `serve`. Queries are
embedded inside the server process. If the model is missing, damaged or different from the one the
build was made with, startup fails and names the cause. With `lexicalFallback: true` it serves
keyword-only instead, and `index_status` reports `vectorSearch.state: FALLBACK` with the reason.
Damaged vector index files always fail validation.

Search is hybrid by default; send `"mode": "LEXICAL"` for keyword-only. The first five results also
list their linked records; see the [contract notes](contracts/CHANGELOG.md). The server answers
`read-tools/5` only (since 2026-12-16): leave `contractVersion` out or send `read-tools/5`; any other
value is refused.

### Reranking (optional)

With `rerankModel` set, the server scores the first 30 hybrid hits after fusion with the cross-encoder
`ms-marco-MiniLM-L6-v2` and fuses that order with the fused one by the same reciprocal-rank rule. Get the
model files as described in [tools/rerank-model](../tools/rerank-model/README.md). Details:

- Only `HYBRID` searches with query text are reranked. `LEXICAL`, `BROWSE` and an exact-symbol hit (always
  first) are unchanged. Responses keep the same fields; only the order of hits changes.
- Each hit is scored on the passage of its matched section that the vector index embeds. A hit with no such
  passage keeps its place. Hits after the first 30 keep their order.
- The model runs inside the server, with no network calls. Startup logs the model hash. A missing or
  unloadable model fails `serve` and names the file, unless `lexicalFallback: true`, which serves hybrid
  search without reranking. A scoring error is logged and the search returns the fused order.
- Reranking has no time limit of its own. It stops before a batch that would end in the last fifth of the
  request's time limit (5 s by default for `search_knowledge`), logs that, and the search returns the fused
  order. At fp32 and 256 tokens it adds about 0.6 s per query on 20 CPU cores, or 0.09 s on a GPU.
- Continuation tokens are bound to the model, so a token from a server with another reranker setting is refused
  with `INVALID_CONTINUATION`.
- `rerankDevice: gpu` runs the model on the first CUDA GPU. It needs the server built with
  `-PonnxGpu=true` (the GPU build of ONNX Runtime), CUDA 12 and cuDNN 9; the image in
  [deploy/gpu](../deploy/gpu/README.md) has them. If CUDA cannot load, startup fails with
  `RERANK_DEVICE_UNAVAILABLE`, or with `lexicalFallback: true` logs it and serves without reranking. It never
  falls back to the CPU on its own. On the GPU the model hash includes the device, and the startup log names
  the device (`... tokens per pair, on gpu`). The query embedder stays on the CPU.

### Reuse an earlier build's records

To add, drop or replace only the embedding model, or to load another approved explanation batch,
pass a published bundle to `--reuse` so the sources are not parsed again:

```powershell
cli ingest --javadoc ... --out <staging-dir> --sdk-version 2024.0 --model <model-dir> --reuse <index-root>/2024.0/<buildId>
```

- The records, sections, links and recorded failures are copied from the bundle. Search indexes are
  rebuilt, so a bundle whose keyword index this version can no longer open can still be reused. The
  new report names the bundle in `reusedFrom`. The bundle itself is never written.
- Use the `--out` the bundle was staged from. It has the saved file hashes, so unchanged sources are not
  opened, and the saved vectors. In another `--out`, every file is read once to hash it.
- Every input except the model must be the same: source files, guides, SDK version and tool version.
  Anything else is refused with `REUSE_REFUSED` and the cause. After a source change, run a full
  `ingest`.
- The approved explanations may differ if the new batch was made from the same `prepare-context`
  snapshot. The bundle's explanations and their links are then dropped from the copy, and the new
  batch is compiled into it. A batch from another snapshot is refused.
- The bundle must have been made by `ingest`. A bundle derived another way has no input identity to
  match and is refused.
- With `--model`, still run `embed` and then the same `ingest` again; `embed` computes only missing
  vectors.
- A resumed run keeps the copied records; pass the same arguments again.

## Check it from the command line

`cli query <tool> '<json>'` runs one tool call against the active build, the same as an agent would, except that it does not
load the embedding model and searches keyword-only:

```powershell
cli query index_status '{}'
cli query search_knowledge '{"query":"custom styler","kinds":["DERIVED_EXPLANATION"]}'
cli query resolve_symbol '{"symbol":"TLspShapeLayerBuilder"}'
cli query get_relationships '{"seed":"TLspShapeLayerBuilder","family":"CONTEXTUAL","direction":"IN","types":["EXPLAINS_API"]}'
```

Fetch an explanation ID with `get_record` and `includeContent: true` to read the explanation,
the retained source excerpts and their citations. Follow section links for individual claim
and API-mention evidence. Converted deck citations include the original slide range and
whether the cited lines contain speaker notes. Use the explanation's ID with `direction: "OUT"`
and `family: "CONTEXTUAL"` to find exact API links and cited sample records.

From an official sample description, use `family: "CONTEXTUAL"` with `direction: "OUT"` to
follow `DESCRIBES_SAMPLE` to its Java entry point or `RELATED_EXPLANATION` to an approved AI
explanation that cites the sample. Use `direction: "IN"` from either target to find the
official description. Fetch the Java record to read its authored Javadoc and source.

From an idea, `direction: "OUT"` with `types: ["IDEA_MEMBER", "IDEA_PICTURE"]` lists the guide
sections and sample files of its group and the records that show its pictures. From a guide
section or sample, `direction: "IN"` with `types: ["IDEA_MEMBER"]` finds the ideas it belongs to.
Search hits list these links among their linked records.

Ideas sit under broader topics. From a topic, `direction: "OUT"` with `types: ["IDEA_NARROWER"]`
lists what is directly under it; from an idea, `direction: "IN"` finds its topic. `IDEA_RELATED`
leads across to a related idea. The relation itself is an approved claim with its own citations,
and it links to both ideas: from an idea, `direction: "IN"` with `types: ["IDEA_RELATED"]` lists
the relation claims that name it, whose text says how the two are used together.

To see which ideas a source change affects, add `--analysis <package>` and `--groups <idea-groups.json>`
to `analysis-status`. Each idea, topic and relation is listed as `COVERED` or `STALE`: an idea when a
source it cites changed or is gone, a topic when anything under it is stale (`BELOW_STALE`), and a
relation when either end is stale (`END_STALE`).

Agents use `read-tools/5`, the only version served; it covers source records, SDK links, approved
explanations, contextual links and hybrid search.

Each `query` validates the bundle first, so on a full SDK it takes about a minute; use a connected
agent for interactive testing. In Windows PowerShell 5.1, passing JSON with double quotes to a
`.bat` file can lose the quotes; use PowerShell 7 or a `cmd` prompt if the request is rejected.

## Prepare and check an explanation batch

### Freeze the sources

```powershell
cli prepare-context --samples "<install>/samples" --out <preparation-dir> --sdk-version <version>
```

Preparation uses the enclosing `samples` directory to read the launch index and supported
configuration. Use `samples/src` for example ingestion in step 3. Add `--guides <guides-dir>`
to include allowlisted HTML and Markdown guides, or omit `--samples` for guides alone. Add
`--layout layout.json` to provide explicit application and shared roots.

The command saves a digest-named bundle containing the manifest and frozen sources. The configuration
reachability profile retains eligible XML, CFG and properties from `samples/resources/samples`.
Reprepare older bundles to retain the new per-application shared helper and configuration selection.
[Configuration verification](../_bmad-output/implementation-artifacts/verification/PRE-3-9-LUCY-CONFIGURATION.md).
See [grouping and partial coverage](contracts/contextual-preparation.md#grouping-profiles-and-partial-coverage)
for supported inputs and bounds. Use the [agent handoff](agent-analysis-instructions.md) to save
`selection.json` and `recipe.txt` and write a draft from those sources.

### Accept the draft

```powershell
cli accept-analysis `
  --context <frozen-bundle-dir> --draft draft.json --sources selection.json `
  --provider <truthful-name-or-unknown> --model <truthful-name-or-unknown> `
  --recipe recipe.txt --out <candidate-dir>
```

All seven options are required. Success prints `<candidate-dir>/<analysis-digest>.json`.
Failure exits 2 with a bounded typed reason and saves no candidate. Fix the draft or inputs and
retry; no source is rewritten. The output directory must be outside the context bundle, and
link/junction aliases and network-share paths are rejected. A conflicting existing digest file
is never overwritten. A simultaneous acceptance in the same output directory returns
`OUTPUT_BUSY`; retry after it finishes. A crash can leave `.accept-analysis.lock`; after verifying
that no acceptance is running, remove only that lock before retrying.

A saved candidate is input for offline grounding checks. After checking a batch and recording
approval, [include it during ingestion](#include-an-approved-explanation-batch). See the
[preparation contract](contracts/contextual-preparation.md#accept-an-agent-draft-story-38) for an
executable synthetic example.

### Check grounding

Grade a saved candidate offline against its bundle and a published catalog build:

```powershell
cli check-analysis `
  --context <frozen-bundle-dir> --analysis <candidate-dir>/<analysis-digest>.json `
  --catalog <index-root-with-active.json-or-build-dir>
```

It prints `<candidate-dir>/<analysis-digest>.grounding.json` and a one-line summary. Each claim is
`GROUNDED`, `WITHHELD` (an invented or blank location, a mention whose name is not in its cited
lines, mixed or misattributed applications, or a guide-sample link citing only one side) or
`INCOMPLETE` (an API-usage claim without mentions). Each mention is `EXACT`, `AMBIGUOUS`,
`UNRESOLVED`, `INCOMPLETE` (owner or signature missing) or `UNSUPPORTED`. Withheld and incomplete
claims still exit 0; a catalog for another SDK version, a stale or invalid package, or an
unavailable catalog exits 2 without a report. Opening a full published build validates it and can
take minutes. Fix withheld claims in a new draft; never edit the package or the report.

Add `--approve-if-grounded <file>` to also write `analysis-approval/1` when every claim is grounded. A refusal prints the reason and exits with code 2 (`NOT_APPROVED`).
Its owner is `grounding-check`, which `get_record` shows in each explanation's governance, so readers
can tell a machine-checked batch from one a person reviewed. Nothing is written if the batch has no
claims, if any claim is withheld or incomplete, if the package changed after it was checked, or if the
file already holds a different approval. The command prints `approved as ...` or `not approved: <reason>`
and exits 0 either way. "Grounded" means the cited lines and API names exist; it does not prove the
claim is true, so spot-check machine-checked batches.

### Find what is left to analyze

```powershell
cli analysis-status `
  --context <current-bundle-dir> --candidates <candidate-dir> `
  --recipe recipe.txt --provider <name-or-unknown> --model <name-or-unknown> [--format json]
```

Units are the bundle's applications and guide sections. An application with its own files is
covered by a grounded `application:` claim citing every member file. For an application made
entirely of shared files, cite every usable indexed launch file. A guide section is covered by
grounded claims citing its lines. `COVERED` units match the current reachable source fingerprints,
recipe bytes and labels. `STALE` names the changed input, and `MISSING` means there is no grounded
coverage. Use the unit's `sourceIds` in `--format json` to select sources for the next agent run,
including shared helpers and previously cited sources. Accept and check the new draft, then
rerun status. The report counts unchecked candidates as uncovered.

## What agents get

Six read-only tools: `search_knowledge`, `resolve_symbol`, `get_record`, `get_relationships`,
`check_symbols` and `index_status`. Every request field, response shape and limit is listed in the
skill's [tool reference](../plugins/luciad/skills/luciad-sdk/references/tools.md). The server also
sends agents usage instructions when they connect, so a client without the plugin's skill still gets
basic guidance. `get_record` lists a type's declared members, and `check_symbols` suggests
near names for an unknown member and returns the Javadoc rule sentences of each exact name; both are
built from the loaded Javadoc, so existing builds need no reingestion.

HTTP and stdio share at most 4 executing tool calls and 2 FIFO waiters. Waiting is bounded to
2 seconds and precedes execution timing. A full or expired queue returns `WORK_LIMIT`;
interruption or shutdown returns `CANCELLED` without dispatch. Omitted `executionMillis` defaults
to 5000 ms for `search_knowledge`/`check_symbols`, and 1000 ms for other tools. Explicit shorter
budgets still apply; the maximum stays 5000 ms. Request bodies are limited to 8 MiB, responses to
1 MiB, and pages to 50 items. Paging
tokens (`continuation`) are tied to the request and build, and stop working when the server restarts.

## Known limitations

- Sample-code links cover names the code proves (imports, fully qualified names) and calls on
  receivers with a declared type. Chained calls such as `X.newBuilder().label(...)` link only the
  first call. Text search still finds the rest.
- Five members of `TLspSelectController` in LuciadLightspeed 2024.0 are not stored: their overloads
  differ only in the package of a parameter type (AWT vs JavaFX `MouseEvent`), which current record
  identities can't tell apart. The ingest report lists them.
- A stored link with an empty target can't be returned by `get_record`; that record comes back
  `INAPPLICABLE` with the reason "Stored content is not representable under the current wire schema".
- No rollback, cleanup or backup commands yet; old bundles are kept on disk.
- When a new version changes the keyword index format, the build ID stays the same, but a server of
  the new version refuses older bundles with `INCOMPATIBLE_LEXICAL_INDEX`. Rebuild with `--reuse` into
  a staging folder that does not hold that build yet: resuming the old staged build fails at the
  keyword index. Copy the old folder's `.vectors` into the new one so vectors are not computed again.
- An approved explanation ranks higher in keyword search when it covers the query's topic: it
  contains at least two of the query's words, and those words carry at least half of the query's
  weight. Words that fewer explanations use weigh more. Words are stemmed, common English words are
  ignored, and so are words no explanation uses. A query worded differently from every explanation
  (for example "AIXM" when the explanation says "AIS") gets no such boost.

## Converted PDF and slide-deck guides

Run the [offline Docling converter](../tools/docling-convert/README.md#convert) separately, then allowlist its frozen `.md` files under `--guides` using `guides-allowlist.txt`. Copy each `<name>.pictures` folder with its `.md` to keep the slide pictures; without it the picture lines are reported as not found and the text is stored as before. Ingestion never opens the original PDF/PPTX or executes a provider. Converted headers must contain `source`, `sourceSha256`, `sourceKind` (`pdf` or `slide-deck`), `converter`, `worker`, and nonempty `models`; paired notes-baseline fields must appear together. Page markers for PDF and slide markers for PPTX must be positive and strictly increasing. Invalid provenance or markers fail that file recoverably. Ordinary HTML/Markdown guides use `guide`.

`search_knowledge` accepts optional `sourceKind` with values `guide`, `pdf`, or `slide-deck`, including browse mode. Search/fetch records and relationship summaries display the kind (null for non-guides). Citation locators keep Markdown `relativePath`/`lines`; `original` contains the original path, SHA-256, conversion metadata and inclusive page/slide `range`. Markdown source hashes remain in stored payloads. Informal `notes` blocks remain searchable with lower lexical weight and truthful excerpts. Reports retain Markdown paths and originalSource/sourceKind alongside the existing exact/ambiguous/unresolved name counts.

Rebuild an incompatible index from the retained frozen Markdown. Old builds stay on disk. The
[format approvals](contracts/sign-offs.json) record the versioned contracts for converted guides.
