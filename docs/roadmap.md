# Luciad Knowledge roadmap

This is the shared status page for Codex and Claude. It covers supported inputs, the configured
development index, and delivery order. The support and Work Item status below refer to `master`. The [sprint tracker](../_bmad-output/implementation-artifacts/sprint-status.yaml)
holds individual Work Item states. If a decision is missing, check the relevant chats and saved
notes from both agents and add the confirmed decision here. Last refreshed 2026-12-03.

## Open work (read this first)

**These tasks are important and unfinished. The owner wants them picked up and finished; take them before starting
anything new.** Each line names its state, where the work is and the next step. Branches named here hold work that
is not on `master` yet: do not delete them. When an item is finished or dropped, update this list in the same merge.
Last updated 2026-12-16.

| # | Task | Why it matters | State | Where | Next step |
|---|---|---|---|---|---|
| 1 | **Show the server beats plain file reading** | The project rule: every piece of work must show luciad-mcp beats reading the SDK files; the last comparison (2026-12-14) lost on time and design | 5.9 (smaller responses, read-tools/5 only) merged 2026-12-16, **not deployed**: the live server still runs image `41438fe` | `master`; [last comparison](../_bmad-output/implementation-artifacts/verification/rerun-2026-12-14/report.md); [server guide](server-guide.md) | Ingest a new build, then deploy 5.9 to the live container (checked 2026-12-17: `master` rejects the live build `b-032ba5ca` with `INCOMPATIBLE_OR_CORRUPT_BUNDLE`; image `41438fe` validates it), then a comparison run on a task the server was not tuned on (owner: later) |
| 2 | **Multithreaded ingest** | Asked by the owner on 2026-12-03, 12-10 and 12-16 | Two changes verified, not merged: page parsing on 8 workers, CSS selectors parsed once; full ingest 302-429 s to 219-262 s, same build ID. The largest remaining cost is SQLite writes on one thread (about 60 s) | Branch `claude/ingest-speedup-c1ae31`; record `verification/ingest-speedup-2026-12-16.md` on that branch | Speed up the catalog writes (statement reuse, transaction size), measure, then owner review and merge |
| 3 | **Ideas for the rest of the corpus (3.11)** | Approved explanations are how agents find a topic's docs, samples and pictures; 119 of 159 groups have them | 40 groups left | Sprint tracker 3.11; [idea pilot](../_bmad-output/implementation-artifacts/verification/3-9-idea-pilot.md) | Owner go-ahead for the batch run |

### Left for a stronger model

**Do not start these in an ordinary session.** Opus 5.5 sessions tried them and failed. Take one only when the owner asks
for it by name, or when you are a model newer than Claude Opus 5.5 and the owner agrees. Read its problem statement,
including the lessons, before proposing anything.

| Task | Why it matters | State | Where |
|---|---|---|---|
| **Search in everyday task words** | The biggest search gap: on 20 plain-word queries the live search has 1.4 directly answering records in its top 10, none for 4 of them; agents then build by hand what the SDK already offers | Five fixes by Opus 5.5 failed (reranking more hits, two bigger rerankers, longer passages, parent text). Untried idea with a reviewed draft spec: doc2query, generated task questions in the keyword index | [Problem statement](../_bmad-output/planning-artifacts/problem-everyday-words-search-2026-12-16.md); doc2query spec `spec-4-9-task-questions.md` on branch `4-9-task-questions` |
| **Usage rules that do not apply to the checked name** | `check_symbols` gives agents unrelated rule sentences (e.g. a `TLcyXMLAddOnLoader` sentence on `ALcyAddOn#unplugFrom`); the `ILcdModel` lock rules must keep arriving | Three fixes by Opus 5.5 tried and dropped 2026-12-16 (lost needed rules, or 11% larger responses and the wrong sentence still shown); no run has shown harm yet | [Problem statement](../_bmad-output/planning-artifacts/problem-usage-rule-attribution-2026-12-16.md); spec and results on `master`; attempts' code on branch `5-10-usage-rule-scope` |

## What it is

A local server that helps a coding agent write correct Luciad code. The goal agreed on 2026-11-06
is to cover the whole SDK and its related documentation, then use a model to explain how the SDK
works. Serve those explanations through MCP with citations to the original files, lines, sections
or slides. Serving runs offline.

## Goals and their Features

Stated by the owner on 2026-12-03.

| Goal | Features | Where it stands |
|---|---|---|
| Correct API use, nothing invented | 2 (Javadoc), 5 (tools), 7 (agent guidance) | The catalogue matches the 2024.0.07 jars, apart from 720 JavaFX-dependent records not checked. An agent can still ignore a failed check. [Result](../_bmad-output/implementation-artifacts/verification/api-catalogue-vs-jars/result.md) |
| Ideas linked to their docs, code and pictures | 3 (knowledge), 4 (search), 9 (decks) | Links are by class and method name. There are no idea links or pictures. [Change proposal](../_bmad-output/planning-artifacts/sprint-change-proposal-2026-12-03.md) |

## What can be ingested

### Ingest now

- **Luciad Javadoc HTML** goes in directly.
- **Java sample code and training exercises** go in as Java examples.
- **HTML guides and tutorials** go in through the guide allowlist. This includes all 929 Lightspeed
  articles.
- **Markdown guides** go in through the guide allowlist.
- **Official sample descriptions** from `docs/samples.html` are searchable and linked to their
  Java entry points and approved explanations that cite them.
- **Approved AI-written explanations** go in with their frozen sources and approval record.
  Coding agents can search them and follow citations and two-way links to the exact APIs.
- **SDK configuration files** (owner, 2026-12-14) go in with `--config` as example records, one per file,
  linked to the classes they name: Lucy add-on lists and `.cfg` files (`config/`), sample configuration,
  properties, schemas, SLD styles, build and launch scripts (540 files for 2024.0.07). The Observer sites
  re-run showed the gap: without `addons_data.xml` and `TLcyLOSAddOn.cfg` the agent could not confirm which
  add-ons load or replace one. Sample preparation also still reads the sample configuration to group samples.
  **Live 2026-12-14 in b-032ba5ca** (519 records, 679 class links); search tasks, exact names and idea
  questions unchanged. [Check](../_bmad-output/implementation-artifacts/verification/config-files-2026-12-14.md)

### Convert first

- **PDFs and PowerPoint decks** go in as guides after Docling converts them to Markdown. Add the
  converted files to the guide allowlist.

### Still to build

- **Team workflow recipes and engineering practices.** Their text can already go in as Markdown
  guides. Import as approved recipes or practices is still pending (3.3, 3.4). Practices (3.6) were
  reactivated 2026-12-11 and are blocked; see Agreed order.
- **Images** (added by the owner, 2026-12-03). Article pictures and sample thumbnails (3.13) are
  merged to `master` on 2026-12-08 and in the configured build since 2026-12-09 (`b-65e0e2254119`, sprint tracker 3.13, 4.7, 9.4): on the 2024.0.07 install they give 767 pictures
  in 347 article sections and 195 sample thumbnails, all named after their sample. The general rule
  leaves out 929 site logos, 97 icons (larger side at most 64 px) and the 9 featured-sample copies.
  The index keeps each picture's path and file hash, not the file. The configured guides folder holds
  only HTML, so copy the picture folders in before each ingest ([setup](server-guide.md#3-ingest)).
  Training slide pictures (9.4) were added on 2026-12-08: the Docling converter now keeps 130 pictures
  from the Lightspeed deck and 47 from the Lucy deck. It leaves out 425 copies of the repeated logo and
  one icon. With the picture lines removed, the converted markdown is byte-identical to the current
  decks. The reconverted decks are in the guide root `local/guides/` (ignored by git; see `local/README.md`).
  Javadoc pictures were added on 2026-12-08 (owner: in the MVP). They use the same rule. On the
  2024.0.07 Javadoc, 567 are kept. Also on that Javadoc: 1,399 icons, 224 outside the content (copy
  buttons, summary icons) and 0 missing. Pictures in tables, lists and code follow their evidence block,
  with the row text as caption. Partial-page issues drop from 3,647 to 3,055. Not ingested yet.
  Picture vectors (4.7) were added on 2026-12-08. Dev and build use the Ollama model
  `embeddinggemma-2:440m-q8_0-text-vision` (owner: Ollama for dev). Its text vectors equal those of
  the 270m text model (cosine 1.0), so the 124,025 saved text vectors are reused (owner chose option A:
  a separate picture model, not re-embedding all text). Embedding takes about 0.7 s per picture. In a
  sample run, text queries found the right picture, for example "data model class diagram" found
  Metamodel.png. SVG cannot be embedded; there are only 4. Queries are still embedded in the server by
  the in-app text model.
  Comparison, 2026-12-08: build `b-8dac9c8f…` from the same inputs without (A) and with (B) 1,506
  picture files (1,699 picture passages) (`D:/tmp/pictures`, `compare.py`, `compare.json`). Of 12
  picture-type queries, 9 were unchanged, 1 improved, 1 was mixed and 1 swapped one API hit. "Class diagram of the
  data model" gained the meta-model and ILcdDataObject figures in place of unrelated DWG and MS2525b
  hits. "Map with labeled roads" gained road pictures but lost the street-labels sample. All 4 control
  queries were unchanged. Reason: picture scores are in the same range as text scores (median 0.61
  against 0.59), but a text passage on the same subject usually scores slightly higher, so a picture
  ranks only where it beats the text. Picture vectors are safe to keep, and they help a little for
  diagram-type queries. An agent mostly gains from the picture blocks themselves (path and caption in
  `get_record`). The run re-embedded all text vectors because Ollama had moved from 0.40.16 to
  0.40.21. `embed` now refuses this without `--new-text-vectors`.
  Enriched passages, 2026-12-08 (not adopted): each of the 1,202 text passages that show pictures was
  embedded together with them (mean of text+picture vectors), replacing its text vector. Build C
  (`compare-enriched.json`) was better than A for the data-model diagram, the vertical profile, radar
  coverage and arc band, mixed for labeled roads and military symbols, and worse for the balloon popup
  (lost TLcdModelElementBalloonDescriptor) and 2 of 4 controls ("load a GeoJSON file" lost
  TLcyGeoJsonAddOn). Replacing 1,197 vectors shifts the ranking for every query. The branch
  `codex/enriched-passages` was deleted 2026-12-09; the review is in `D:/tmp/branch-review/REVIEW.md`.
  Picture descriptions (owner, 2026-12-08, corrected 2026-12-09): each picture gets a written description of
  what it shows (Sonnet, from the picture and its caption). Pictures are not a source of their own: the
  description belongs to the original source (Javadoc, guide, sample or deck) and is stored in the
  picture's block on the page that shows it (`cli ingest --picture-descriptions`), so no new record type
  was needed. All 1,506 descriptions are written and kept in `local/picture-descriptions/` (ignored by git;
  see `local/README.md`). 16 class names in them are not in the Javadoc (stale diagram names or misreads); they
  stay plain text and make no links. Deck descriptions stay out of git.
- **A resumable analysis run across the full corpus.** Commands prepare sources, accept drafts,
  check grounding, and report coverage. Work Item 3.11 coordinates the full workflow.
- **SDK JARs and decompiled classes.** Ingestion is unsupported. Decompiled output is parked as a
  future debugging source.

[Ingest and conversion instructions](server-guide.md)

## Local development index snapshot

The LuciadLightspeed 2024.0.07 development index was checked on 2026-12-03 against build
`b-a8f8520e8e41…`. The server moved to build `b-f18b8d9f6aa3…` on 2026-12-04, which holds the same
records plus search vectors. On 2026-12-09 it moved to build `b-65e0e2254119…`, which adds article
pictures, sample thumbnails, training slide pictures and Javadoc pictures with their written
descriptions, and picture vectors, and then to `b-981fd07b7e95…`, which adds the 228 approved explanations
(224 earlier ones and four ideas). Its inputs are in `local/` ([local inputs](../local/README.md)). For the
commands used to publish sample cards and explanations, see the [server guide](server-guide.md).

| Material | What the configured build contains |
|---|---|
| Javadoc | 118,012 API records and 858 narrative records. The report lists 4,003 partial and 45 failed pages. |
| Java samples | 17,663 example records from 2,028 Java files. The other 10 files in the installed tree are `package-info.java` files. The application catalogue covers all 2,038 files. |
| HTML developer articles | All 929 articles in `docs/articles`, stored as 2,095 guide sections. |
| Official sample descriptions | 218 cards from `docs/samples.html`, linked to their Java entry points. |
| Training PDFs and decks | 424 guide sections from the Lightspeed and Lucy training PDFs with notes. The matching plain PDFs helped identify speaker notes. |
| Pictures | 1,706 pictures kept: 1,139 in articles, sample cards and decks, and 567 in Javadoc. The 1,699 PNG, JPEG and GIF pictures (1,506 unique files) each have a written description (`local/picture-descriptions/`, not in git) and a picture vector. On 16 test queries, descriptions found the matching figures, thumbnails and slides; control queries barely changed. |
| Model-written explanations | 224 approved records, including 218 sample application summaries and six claims from the Lightspeed training guide. Broader capability-guide coverage remains open. |

The two small training exercise projects were inventoried as low-value examples. Docling runs
before ingestion and converts training PDFs and PPTX to Markdown. Guide records retain citations
to the original page or slide. [Source inventory](../_bmad-output/implementation-artifacts/spike-9-1-docling-conversion.md) · [Deck verification](../_bmad-output/implementation-artifacts/verification/STORY-9-2-REAL-DECK-VERIFICATION.md) · [Guide input setup](server-guide.md)

The Claude Code and Codex plugin uses six read-only MCP tools over HTTP or stdio. Exact and
keyword search, record fetch, API checks and relationship lookup work on the active build. New
builds are validated before switching the active pointer. [Plugin setup](../README.md)

## What the app should produce

- **Capability guides** for things such as clustering, expression styling and editing. Explain when
  to use the capability, which classes and methods to call, the order of operations, common
  pitfalls, and which articles and samples show it. Cite the evidence for each explanation.
- **Detailed pages for all 218 sample applications.** Build on the published summaries to explain
  which files work together and which helpers or configuration an app borrows from elsewhere.
  For example, the Lightspeed clustering sample uses `CountryClassifier` from the GXY clustering sample.
- **A browsable SDK capability map.** Let someone find a capability using their own terms and
  follow it to a guide, a working sample and the exact Javadoc. Links work both ways. Starting from
  an API class or method also finds the explanations and sample implementations that use it.

### Idea links

Added by the owner on 2026-12-03. Embedding gives each piece a position by meaning. It does not group
pieces, name ideas or say how pieces relate. This is the missing step. RAPTOR and GraphRAG are known
examples of the method.

1. **Group** related article sections, training sections, samples and pictures, using their vectors and the stored
   class and method links. Represent whole samples as well as single methods.
2. **Name each idea** with a model, and have it say what each piece does in the idea, with a citation.
3. **Check** each link against the exact code links. A batch whose claims all pass the 3.9 check goes in without owner review, under owner `grounding-check`, so results show it as machine-checked (owner decision 2026-12-04, confirmed 2026-12-09 after review: reviewing every claim does not scale). The owner spot-checks. Grounded means the cited lines and names exist, not that the claim is true.
4. **Store the links both ways** and return them with search results. In the labelling test neither
   app run called `get_relationships`; the test told them not to use skills, so neither saw the Luciad skill.

**First end-to-end test (2026-12-04, branch `codex/idea-links`, deleted 2026-12-09):** two ideas built into a test copy
with guide citation links. On the shape-editing, WMS and snapping-and-undo tasks, Opus and Sonnet wrote the
same code with or without ideas; Opus barely opened the idea records, Sonnet did. Inconclusive: one or two
runs per arm, compile only, tasks chosen to suit the ideas. [Result](../_bmad-output/implementation-artifacts/verification/idea-links/result.md)

**3.9 idea pilot (2026-12-09):** four ideas from the 3.12 third-run groups (line of sight, GXY labelling, WMS
client, real-time tracks) written as cited claims; with the 224 earlier approved claims, 228 of 228 grounded and
approved as `grounding-check`. Live since 2026-12-09 in build `b-981fd07b7e95…`, which also restores the 224 earlier
explanations that the picture build `b-65e0e2254119…` had dropped (it was ingested without the analysis batch).
Each idea is the top search hit for its topic. Two more batches add 21 ideas (25 in all); 249 of 249 claims are grounded and approved, and live since 2026-12-09 in build b-a04c5061 (249 explanations). It resumed the stopped full ingest; `ingest --reuse` of b-981 with the same batch, checked afterwards, gives a catalog identical to b-a04c5061 in every table, in 13.5 min keyword-only (4 min of it hashing files in a new `--out`). [Pilot](../_bmad-output/implementation-artifacts/verification/3-9-idea-pilot.md)

Work Items 3.12, 3.9, 3.10, 4.4 and 3.14, starting with a small 3.12 test the owner reviews. The groups also supply the evidence for capability guides and the browsable map.

### Path to capability guides

Recorded 2026-12-03 at the owner's request. The sources and links are loaded; there are no
capability guides yet. Existing explanations are 218 sample summaries and six training claims.

1. **List the capabilities** (labelling, editing, tracks, terrain and so on) from the article folders
   and sample groups.
2. **Gather evidence for each one.** Search finds starting points; stored links lead to the related
   classes and samples. Hybrid search (4.3–4.5) is meant to help here. It does not write guides.
3. **Have a model write one page per capability** with a citation for each claim.
4. **Check.** The 3.9 check withholds unsupported claims; a fully grounded batch goes in as machine-checked (`check-analysis --approve-if-grounded`), and the owner spot-checks (decision 2026-12-04).
5. **Publish with two-way links** (3.10), so a capability leads to its classes and a class leads back.
6. **Join the pages into a browsable map and refresh stale pages.** The map is not built. 3.11 covers refresh.

Commands for steps 3–5 exist but have not been run on a full capability guide. The proposed first
pilot is one labelling guide, then a real coding task to see whether it helps. Guides can only
explain what the sources say: the 3.9 pilot withheld 15 of 41 claims for lack of evidence.

The Lightspeed [sample catalogue](../_bmad-output/implementation-artifacts/analysis/lightspeed-2024.0.07-catalogue/catalogue.md)
is preparation data for those pages. It lists 218 applications, 34 feature/helper groups and 62
shared-helper groups. All 2,038 Java files appear in named groups. Of these, 175 have no assigned
launcher and remain marked accordingly. Launchers, imports and supported Lucy configuration
establish membership before analysis. [Grouping evidence](../_bmad-output/implementation-artifacts/verification/PRE-3-9-LUCY-CONFIGURATION.md) · [Two-way linking requirement](../_bmad-output/planning-artifacts/epics.md#story-310-store-and-retrieve-contextual-knowledge-through-the-six-tools)

## Agreed order

The first batch is live in the configured development index. This order describes the MVP
milestones from loading the source material to measuring the benefit for coding agents.

**The MVP needs to help a coding agent complete a real Luciad task using the configured app.**
Load the source material and publish the first batch of AI-written explanations before testing
that coding workflow end to end.

1. **Load the material the coding agent needs.** Use the completed example and guide importers
   (3.2 and 3.5) to add the installed Java samples and HTML developer articles to the configured
   index alongside Javadoc and converted decks. Validate the build before activation and use the
   ingestion report to confirm coverage and record failures. Run a few searches to check that the
   new sources can be retrieved and cited. [Corpus inventory](#local-development-index-snapshot)
2. **Publish the first batch of approved AI-written explanations.** Finish review of the existing
   evidence checks (3.9), record human approval (3.3), and publish through the existing MCP tools
   (3.10). Verify that a coding agent can find an explanation by topic, follow it to the source and
   exact APIs, and find it again starting from one of those APIs. The pilot checked eight apps and
   one deck and grounded 26 of 41 claims. The follow-up fixes cover shared-only applications
   and keep status fresh when indirect helpers or configuration change. [Pilot results](../_bmad-output/implementation-artifacts/verification/STORY-3-9-VERIFICATION.md) · [Follow-up verification](../_bmad-output/implementation-artifacts/spec-3-9-analysis-status-fixes.md)
3. **Build the idea links and pictures.** All of it is in the MVP (owner, 2026-12-04). Work Item numbers are not the order.

   | Work | Result |
   |---|---|
   | 3.12 test | Groups for a few topics, reviewed by the owner |
   | 3.13, 9.4, 4.7 | Article, thumbnail and slide pictures kept and embedded |
   | 3.12, 3.9, 3.3 | Groups with pictures, then ideas named, cited, checked and approved |
   | 3.10 | Idea links published both ways, with stored relation types that 4.4 search results include. **Live 2026-12-10 in build b-9ad17ae0**: 25 ideas link to 707 group sections and sample files (`IDEA_MEMBER`) and to the records showing 224 group pictures (`IDEA_PICTURE`). [Check](../_bmad-output/implementation-artifacts/verification/3-9-idea-pilot.md#idea-links-310-2026-12-10) |
   | 3.14 | Idea hierarchy and relations between ideas. **Built 2026-12-10 in build b-c0eb6cae; live 2026-12-11 through b-832fc279 (25 topics)**: 10 topics over the 25 ideas and 7 cited relations (`IDEA_NARROWER`, `IDEA_RELATED`); stale marking through `analysis-status --groups`. On 8 broad questions, search plus one topic hop reached 25 of 25 wanted ideas, against 2 with ideas alone; specific questions unchanged. [Check](../_bmad-output/implementation-artifacts/verification/3-9-idea-pilot.md#idea-hierarchy-314-2026-12-10) |
   | 3.11 | The whole corpus, resumable. **119 of 159 groups have ideas** (batches 11-13 built 2026-12-11 in b-832fc279 with 25 topics; **live 2026-12-11** in the container server); all 30 new ideas are in the first 10 hits for their own question, 24 first. The keyword topic boost is now graded instead of cut off at half the word weight, which brought back the reference systems idea (36th to 5th). [Graded boost](../_bmad-output/implementation-artifacts/verification/3-9-idea-pilot.md#graded-topic-boost-2026-12-11) [Check](../_bmad-output/implementation-artifacts/verification/3-9-idea-pilot.md#idea-batches-11-13-311-2026-12-11) |

   New full ingestion or embedding runs need the owner's go-ahead.
4. **Try a real development task through the configured MCP app.** Pick a task covered by the
   published batch. Check that the agent can find and use an approved explanation, follow its links
   to the API docs, tutorial and sample, and produce code that passes the SDK project's build and
   available runtime checks. This is the MVP check.
5. **Measure the benefit (parked 2026-12-09).** Use 10.2–10.4 to compare plain file lookup, source-only
   MCP and MCP with approved explanations under the 10.1 protocol. Keep clustering and expression
   styling as held-out cases and verify the shipped solutions are inaccessible. Record correctness,
   actual behavior, effort and time. The November 6 comparison
   found a missing HTML tutorial and some exposed held-out snippets. Its results are saved in
   `D:/tmp/clustering-compare`. The next comparison test adds a Grounded Docs arm (owner, 2026-12-12), a
   generic local docs MCP server. [Comparison setup and earlier pilots](compare-luciad-approaches.md)

**Hybrid keyword and vector search (4.3–4.5) is active.** The owner reactivated it on 2026-12-03 as
one task, after keyword search missed guidance such as `labelling data`. It is built and was
merged to `master` on 2026-12-04 with the owner's approval. The configured server
has used it since then, with build `b-f18b8d9f…`. Search results also return the links already stored
(4.4). 46 of the top 100 hits on the test tasks have none, and no link joins a guide section to a sample;
3.12 and 3.9 supply those. On 20
committed tasks it found sources better than keyword search on 9, the same on 10 and worse on 1; on 5
tasks neither found an expected source. This is search quality, not coding benefit. `ingest --reuse`
(built 2026-12-04) copies stored records when only the model changes; ingesting each source
separately is still undecided. On 2026-12-10 the keyword test for an approved explanation that covers the
query's topic was changed to weigh rare words more, compare stemmed words and ignore filler words; on the same build,
17 of 18 ideas rank in the first 10 for their own question against 16; of the 20 tasks one improved, two moved slightly
and the rest are unchanged. Older keyword indexes must be rebuilt.
**Reranking (4.8, done 2026-12-11).** An offline trial on 2026-12-11 rescored the top 30 hybrid hits with the
cross-encoder `ms-marco-MiniLM-L6-v2` and fused that order with the current one: 10 of the 20 tasks better, none
worse. The server code is built and tested (off unless `rerankModel` is set). Through the server on build b-9ad17ae0:
9 of 20 tasks better, none worse, all 130 exact names first, but one of 10 found ideas drops from rank 10 to 12. It
adds about 1.4 s per query; with 4 queries at once most requests run out of time and return the un-reranked order.
With pairs cut to 256 tokens (fp32) it meets every criterion: 10 better, none worse, no idea lost. It adds 0.62 s
per query, and 4 clients at once still get the reranked order. The int8 file is not better. The owner picked fp32 at 256 tokens
(the default). Since 2026-12-11 the live server reranks on the GPU (see below). Planned
deployment is OpenShift, probably with a GPU.
[Server check](../_bmad-output/implementation-artifacts/verification/4-8-reranker.md) · [Trial](../_bmad-output/implementation-artifacts/verification/reranker-trial.md) · [Spec](../_bmad-output/implementation-artifacts/spec-4-8-rerank-hybrid-hits.md)
**Code names inside a query (live 2026-12-14, image `41438fe`).** Owner request after the Observer sites re-run:
search now looks up names such as `ALcyLspFormat` inside a sentence and puts up to 3 exact records first, as it
already did for a one-name query. On 42 real agent queries with names, 35 now show the named records first; 11
records that agents had opened with a separate call are now in the top 10, 1 opened record dropped out. The 20
committed tasks and the 130 exact names are unchanged.
[Check](../_bmad-output/implementation-artifacts/verification/search-names-in-query-2026-12-14/report.md)

[Topic match check](../_bmad-output/implementation-artifacts/verification/3-9-idea-pilot.md#topic-match-for-explanations-2026-12-10) · [Results](../_bmad-output/implementation-artifacts/verification/4-3-search-comparison.md) · [Setup](server-guide.md#hybrid-search) [Spec](../_bmad-output/implementation-artifacts/spec-4-3-hybrid-search.md)

**GPU reranking (merged 2026-12-11).** `rerankDevice: gpu` runs the reranker on a CUDA GPU.
It needs the server built with `-PonnxGpu=true`; the CPU build stays the default. If CUDA cannot load, the server
follows the missing-model rule and never falls back to the CPU on its own. In a container on the laptop's RTX 3080 Ti
(fp32/256, build b-9ad17ae0) it gave the same top 10 as the CPU for all 36 queries. It added 0.09 s per query
instead of 0.69 s, and with 4 clients p50 was 0.25 s instead of 1.8 s. TF32 is off, so GPU scores match the CPU.
The image is [deploy/gpu](../deploy/gpu/README.md). OpenShift needs the GPU Operator, `nvidia.com/gpu: 1`, a review
of the NVIDIA Deep Learning Container License, and a way to reach a server that binds 127.0.0.1 only (open).
[GPU check](../_bmad-output/implementation-artifacts/verification/gpu-reranker.md)

**Live server is the GPU container (owner, 2026-12-11).** The server on `127.0.0.1:8766` is the Docker container
`luciad-mcp` (image `luciad-mcp-gpu`, master's code with `bindAddress`), with GPU reranking on (fp32/256) and build
b-032ba5ca (b-832fc279 plus SDK configuration files, 2026-12-14; rollback: activate b-832fc279 and sync). It is defined in `deploy/gpu/compose.yaml` and restarts with Docker Desktop. The index is in the Docker volume `luciad-mcp-index`: publish and
activate on the host into `build/container-index`, then run `deploy/gpu/sync-index.sh`. A bind mount of the
index was 2.8 times slower per query (394 vs 143 ms median) and took 6 minutes to start instead of 30 s. The
container uses Docker's default network for the published port; the server itself makes no network calls.
Rollback: `docker compose -f deploy/gpu/compose.yaml down`, then `build/hybrid-runtime/serve.cmd` (b-9ad17ae0, old runtime).
Moving the server into the container reactivated Work Item 8.1 (serving image and compose layout), now in
progress. `GET /health` for container probes and one stderr line per tool call and per refused request were added
on 2026-12-17 ([server guide](server-guide.md#4-publish-activate-and-serve)). Still open: a one-shot ingest service
from the same image, building the image inside Docker (multi-stage) for OpenShift, team access on the internal
network, and egress blocked by the network.

**MVP only (owner, 2026-12-09).** The MVP is the product an agent uses: the six tools over the
ingested sources, pictures, idea groups and approved explanations, checked by one real development
task through the app. Build validation, activation and reload are done (5.6, 6.1, 6.2). Formal
evaluation (10.1–10.4), rollback and backups (6.3, 6.4), the conformance test matrix (6.5), citation
guarantees (7.2), packaging (8.2, 8.3, 9.3) and team workflows (3.4) are parked. 8.1 and 3.6 were
reactivated on 2026-12-11 (see below and above).
[Change proposal](../_bmad-output/planning-artifacts/sprint-change-proposal-2026-12-09.md)

**Contract versions (owner, 2026-12-11).** New fields may be added inside the current contract
version (`read-tools/4`); clients ignore fields they do not know. Removing, renaming or changing
the meaning of a field needs a new version (`read-tools/5`, built for 5.9 on 2026-12-14). 5.10 is additive
and stays in `/4`. The `/4` response schemas set `additionalProperties: false` and are updated with
the server, so a client must not validate responses against an older copy of them.

**Only `read-tools/5` (owner, 2026-12-16).** "This is all still in Dev. Stop holding on to the versions and just
upgrade." The server answers `read-tools/5` only; `/2`, `/3` and `/4` are refused with `INVALID_REQUEST`, and a
request without a version is served as `/5`. Merged into `master` 2026-12-16 (live server not yet changed); the schemas describe the long
form the server checks before compacting ([contract notes](contracts/CHANGELOG.md)).

**No backwards compatibility in dev (owner, 2026-12-16).** "Going forward, whatever changes are just the latest
version. Don't need to care about backwards compatibility. For DEV!" and "You can still have versions. But don't hold
on to them as if it were prod." While in development, a breaking change may still get a new version number, but the
server serves only the newest: the previous version is dropped in the same change, with no compatibility branch, and
tests, scripts and docs move to the new one. Keeping old versions served returns with a production release.

**Coding rules, one plan (owner, 2026-12-11).** The server returns the rules an API's Javadoc states
with each confirmed name (5.10). Rules that no single API states would become approved practices,
tagged by SDK area and linked to the APIs they govern (3.6). The August technique tags and concept
search tool are merged into 3.6: a tag filter on `search_knowledge`, no seventh tool. **3.6 is blocked
(plan review, 2026-12-14):** the case it was reactivated for (`unplugFrom` must undo `plugInto`) is stated
in the Javadoc, so no run has yet shown a rule only a practice can supply; and B4 (who approves
practices) is open. [Fixes plan](../_bmad-output/planning-artifacts/mvp-check-2026-12-11-fixes.md)

## Parked on purpose

- **Decompiled SDK classes for debugging.** Import externally decompiled files alongside a manifest
  identifying the original JAR. Retrieve them as secondary evidence for stack traces and behavior
  the docs leave unclear. Use the documented API catalogue to choose APIs for generated code.
  Parked pending a licence check, an AD-10 amendment, an evidence format and a small pilot.
- **Clickable source citations.** Keep imported original documents and their assets so a citation
  can open the exact original page or section, even after the input folder moves. A different, lighter form
  (an operator-run static web server and a base URL per input folder) was drafted on 2026-12-11 and is also
  parked: [spec](../_bmad-output/implementation-artifacts/spec-citation-doc-urls.md).
- **Feature 11 — Local ingestion console and knowledge viewer.** A separate webpage for choosing
  source folders, running conversion and ingestion, seeing progress and failures, and browsing
  stored knowledge in a searchable list and expandable relationship graph.
- **Automated analysis providers.** Paid-agent execution and local LiteLLM/Ollama adapters are
  deferred. The current agent writes drafts through the 3.8 handoff.
- **Other Java libraries (multi-SDK).** Javadoc parsing and search are generic, but the product name
  `LuciadLightspeed` is hard-coded in symbol keys, record ID digests, build validation (any other product
  is `INVALID_SCOPE`), the catalog store and the record applicability set by every importer (corrected
  2026-12-14; the 2026-12-12 note listed three places). Sample-to-API links, guide-to-API links and sample
  grouping also assume Luciad names and the Lucy launch format. The product would become a build setting.
  Check by ingesting one other library (for example JTS). Resume only on a diagnosed need and owner
  approval. File locations are in the [deferred-work log](../_bmad-output/implementation-artifacts/deferred-work.md).
- **JDK Swing and AWT Javadoc (parked 2026-12-16, owner).** The index has Swing usage but no Swing API
  reference. 193 of 218 sample apps use Swing in their own files or the helpers they use (the other 25 are
  headless exporters, converters and servers); 626 of 2,038 sample files import `javax.swing`, and only 4 apps
  use JavaFX. Luciad's own Swing types (87, such as `TLspSwingView` and `com.luciad.gui.swing`) and its
  threading rules are indexed. There are no `javax.swing` or `java.awt` records, so `check_symbols` cannot
  verify those names. Not added because Swing is stable and models know it well, and the 2026-12-14 to
  2026-12-16 Haiku and re-run transcripts show no compile error naming a Swing or AWT class. Resume when a
  test run shows an agent getting a Swing call wrong; then ingest only `javax.swing` and `java.awt` through
  the Javadoc importer as a second source. That hits the hard-coded product name described in the item above.
- **7.3 hook for IntelliJ MCP edits (deferred 2026-12-14, owner).** The `.java` edit hook matches only
  Claude Code's Edit/Write/MultiEdit and reads `file_path`, so edits made through the IntelliJ MCP server
  (`replace_text_in_file`, `create_new_file`) do not trigger it. There the IDE already flags wrong names, but
  not the Javadoc usage rules (for example model locking), which only `check_symbols` returns. Possible fix:
  match the JetBrains edit tools and word the reminder around the rules. Check the tool names and input
  fields on a live IntelliJ server first.
- **Fusion weighted by measured reliability (parked 2026-12-16, owner).** Replace the fixed reciprocal-rank
  fusion (keyword, vector, reranker) with a probabilistic one: estimate P(relevant | rank) for each search from
  judged data and add the log-odds, like a sensor-fusion measurement update. Prior art: Bayes-fuse (Aslam and
  Montague, 2001). The reranker's score is already close to a log-odds of relevance. Blocked on judged data: a few
  hundred judged query–result pairs, against the 20 judged search tasks today. Resume once that judged set
  exists; compare with the live fusion on the same gate as 5.9 part E.
- **Other ideas.** Tags on records other than practices, a separate concept tool, cross-version lookup
  and migration, conversation mining and automatic promotion of
  learnings remain deferred. Reviewed corrections from failed coding tasks belong to 10.4.
- **Retired training design.** The separate `Training` record type, dedicated training tools
  (5.3c) and network-enabled ingest image (8.4) were replaced by conversion into guides.

[Deferred-work log](../_bmad-output/implementation-artifacts/deferred-work.md)

## Known gaps

- **Ingest speed (owner asked for multithreading 2026-12-03, 12-10 and 12-16; not a Work Item yet).** On
  `claude/ingest-speedup-c1ae31`, not merged: selectors parsed once and Javadoc pages read on up to 8 workers
  cut a full ingest from 302–429 s to 219–262 s with the same build ID. The largest remaining cost is catalog
  writes on one thread (about 75 s of SQLite). Embed runs at about 33 passages a second because Ollama handles one
  text at a time (`n_seq_max = 1`). Still open: catalog writes, time per stage, Lucene indexing, relationships/samples/guides loops, rebuild after a code change, the Ollama setting; then a spec and owner review.
  [State and evidence](../_bmad-output/implementation-artifacts/verification/ingest-speedup-2026-12-16.md)
- The November review recorded short PDFs losing text, invalid converter paths reporting success,
  qualified guide-to-Javadoc links losing the exact overload, and a test that misses periodic
  database commits.
- Older extraction findings are in the deferred-work log. The current coverage baseline comes
  from the saved index report above. Real-corpus performance, complete citations and consistent
  CLI exit codes remain open.
- Fixed on `codex/check-symbols-fixes`, merged to `master` 2026-12-05: `check_symbols` now returns
  the package, finds inherited members and accepts `Type#<init>(...)` constructors. Sonnet runs
  that follow the skill went from 2–3 compiles to 1. [Verification](../_bmad-output/implementation-artifacts/verification/CHECK-SYMBOLS-FIXES-VERIFICATION.md)

- **check_symbols returns usage rules that do not apply to the checked name (open, 2026-12-16).** Class-description
  rules go to every member, and some sentences only look like rules. Three fixes were built on branch
  `5-10-usage-rule-scope` and dropped (owner, 2026-12-16): filtering lost the `ILcdModel` lock rules, labelling made
  `check_symbols` 11% larger and still showed the wrong sentence. No run has shown it causing a mistake. Left for a later
  agent: [problem statement](../_bmad-output/planning-artifacts/problem-usage-rule-attribution-2026-12-16.md).

- **Searches in everyday task words miss the right records (open, 2026-12-16).** Without API names, search ranks the
  records that solve a task low; for 4 of 20 judged queries no tested setup has a directly answering record in its top
  10. Part E, bigger rerankers and 512-token passages did not help. Problem, evidence, failed attempts and how to
  measure a fix: [problem statement](../_bmad-output/planning-artifacts/problem-everyday-words-search-2026-12-16.md).

- **Response size (5.9, built and live 2026-12-14; follow-up accepted by the owner and merged 2026-12-16, not yet live).** `read-tools/5` answers as `/4`
  without null, empty and repeated fields, with 16-character record IDs where unique and readable symbol
  names; search lists linked records once, without citations; implied defaults and `trace` left out; check_symbols
  leaves out what an `EXACT` verdict repeats (30% smaller on the re-run's responses; live in image `41438fe`). Search
  responses 55% smaller (18.3 to 8.3 KB on the 20 search tasks, same hits). The plugin (0.2.6) uses `/5`. Observer
  sites re-run: 2 context compactions instead of 3, 909 s instead of 1052 s
  ([report](../_bmad-output/implementation-artifacts/verification/rerun-2026-12-14b/report.md)). Not yet measured: whether agents compact less.
  [Check](../_bmad-output/implementation-artifacts/verification/5-9-compact-responses.md)
  Stage 1 of the follow-up built 2026-12-15 on branch `5-9-smaller-responses` (not merged, live server unchanged, owner
  review pending): [spec](../_bmad-output/implementation-artifacts/spec-5-9-smaller-responses.md),
  [checks](../_bmad-output/implementation-artifacts/verification/5-9-smaller-responses.md). One-sentence `summary` on search hits instead of the snippet (A), smaller `get_record`
  and `check_symbols` (B), fixes from the Haiku test (D: 32 KB `get_record` pages with sections in pieces, `throws` and
  `path` on verdicts, `read-tools/5` when no version is sent). Same hits as the live server on 192 queries; search 19% smaller,
  `get_record` 22-42% smaller, `check_symbols` 8.9% smaller before `path` and `throws`.
  Parts H (more `/5` cuts) and G (error messages that name the field and the value) built 2026-12-15 on the same branch:
  the stage 1 Haiku run's requests 22.8% smaller, the `check_symbols` target met (10.5%). Haiku run of the same task on
  this build 2026-12-16: compiles first try, every cited name `EXACT`, 34 calls, 27% fewer bytes, 351 s against 401 s.
  Parts E, C and F built 2026-12-16 on the same branch (not merged, live server unchanged): rerank each list's top 10 (E),
  parent text for subclass docs that only name their parent (C), sample applications as a unit (F). Checks in the
  [note](../_bmad-output/implementation-artifacts/verification/5-9-smaller-responses.md): F passes (218 of 218 cards equal the catalogue,
  outline median 2.6 KB, largest 18.6 KB). **E missed its target**: 1 of 5 buried answers moved up (needs 3); its gate and time checks pass. Re-judged over every
  top-10 record (314 pairs, [diagnosis](../_bmad-output/implementation-artifacts/verification/5-9-smaller-responses/rerank-diagnosis/README.md)): no gain or loss in judged relevance
  with any reranker; bigger rerankers not shown better. **Owner kept E on 2026-12-16 despite the missed target.**
  **C missed its target**: embedded 2026-12-16 (1,253 passages, Ollama patch versions reuse vectors by owner rule); 1 of 5 "create"
  phrasings reaches the hybrid top 10 (needs 3; the others moved from past 100 to 13-50), the gate fails on 1 name query, judged
  relevance unchanged. **Owner kept C on 2026-12-16 despite the missed target.** Sample summaries come from Javadoc only. **Owner accepted the follow-up on 2026-12-16** (60-hit summary sample included,
  after the summary was changed to skip Javadoc's "Description copied from" note); merged into `master` the same day; the
  live server still runs image `41438fe` until it is redeployed. Response-format ideas from research are parked
  at the end of the spec.

- **MVP check 2026-12-11 (Lucy add-on, compile only).** The agent built all five parts and compiled
  after 2 attempts, but used the wrong altitude constant and one unchecked name, and broke the model
  locking rule. Causes: no way to list a type's members or get near names (5.10), rule text not returned
  with checked names (5.10), and a skill that checks a list made before writing and never asks for the
  rules of an area (7.3). Both were built on 2026-12-12 and stay in review. A plan review on 2026-12-14
  found work to finish first: redeploy the live container, widen the rule filter, take rules from
  supertypes, narrow the null filter, see the hook fire. All were done on 2026-12-14. The re-run then repeats the Observer
  sites task only (owner, 2026-12-14), with defined counts and pass rules. Re-run 2026-12-14 with two arms
  (Grounded Docs not set up): the luciad-mcp arm met the pass rule (0 unchecked names, none of mistakes 1–4), but
  plain file reading was 17% faster and chose the more reliable design, because the index lacks the Lucy
  configuration files; search responses forced 3 context compactions (5.9). [Re-run report](../_bmad-output/implementation-artifacts/verification/rerun-2026-12-14/report.md) Search tuning was ruled out because it would only fit this
  case. [Fixes plan](../_bmad-output/planning-artifacts/mvp-check-2026-12-11-fixes.md) · [Verification](../_bmad-output/implementation-artifacts/verification/5-10-7-3.md)

## Open decisions (the B items)

- **B1** Which hardware and corpus performance is measured on.
- **B2** What retrieval quality counts as good enough.
- **B3** Legal sign-off on distributing the corpus and index.
- **B4** Who approves practices.
- **B5** JDK 21 or 25. Decided 2026-12-17 (owner): JDK 25, so the server can use Micronaut 5, which requires it.
- **B6** The test protocol for the real-task check (10.1).

## Requirements and evidence

- [Product requirements](../_bmad-output/planning-artifacts/prds/prd-luciad-mcp-2026-08-20/prd.md)
  and [Work Items](../_bmad-output/planning-artifacts/epics.md) define the scope and acceptance criteria.
- [Architecture decisions](../_bmad-output/planning-artifacts/architecture/architecture-luciad-mcp-2026-08-20/ARCHITECTURE-SPINE.md)
  and the [approved contextual-ingestion proposal](../_bmad-output/planning-artifacts/sprint-change-proposal-2026-11-02.md)
  record design agreements. See the [architecture diagram](design/architecture.html) for how the system fits together.
- [Verification records](../_bmad-output/implementation-artifacts/verification/) hold the checks and
  findings for individual Work Items.

## Historical material

The [original implementation brief](luciad-knowledge-mcp-implementation-brief.md),
[planning archive](../_bmad-output/planning-artifacts/archive/), and
[earlier module map](archive/luciad-module-map.svg) preserve earlier plans and diagrams. See the
[consolidated October decision record](../_bmad-output/planning-artifacts/sprint-change-proposal-2026-10-02-all-proposals-consolidated.md)
for the earlier first-proof changes.
