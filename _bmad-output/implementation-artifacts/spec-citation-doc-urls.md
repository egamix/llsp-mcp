---
title: 'Viewable doc links in citations'
type: 'feature'
created: '2026-12-11'
status: 'parked'
route: 'dispatch'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Citations give only a `relativePath` and `anchor`. An agent cannot hand the user a link that opens the cited Javadoc page, sample, guide or original document.

**Approach:** The operator serves the ingested input folders with any plain static HTTP server. They set one base URL for each input folder in `application.yaml`. Under `read-tools/4`, every `SOURCE` citation from a configured folder gets an absolute `url`: the folder's base URL, then the percent-encoded `relativePath`, then `#anchor` when there is an anchor. The agent guidance tells agents to use `url` when it is present and never to build one themselves.

Decisions:
- Config key `docsUrls`, optional. It maps input folders to absolute http(s) base URLs: `javadoc` (`--javadoc`), `samples` (`--samples`), `guides` (`--guides`) and `originals` (the converter's `--in` folder, for `original.relativePath`). Each key is optional; a missing `/` at the end is added. A folder without a URL produces no `url` for its citations.
- Folder by record: API and NARRATIVE use `javadoc`. Any other record whose path ends in `.java` uses `samples`, and everything else uses `guides`; explanations follow the record they cite. `original.relativePath` uses `originals`. A picture uses the folder of the record it is in.
- This is the external-server form of the parked "Clickable source citations". The app does not copy or serve documents itself.

## Boundaries & Constraints

**Always:** `read-tools/2` and `read-tools/3` responses keep their bytes. `url` is `null` (never invented) when the folder has no base URL, the locator is `ABSENT` or `EXTERNAL`, or the root cannot be determined. Path segments are percent-encoded as UTF-8 (RFC 3986), and the anchor is encoded as a fragment. Existing builds need no reingestion.

**Never:** Serve or copy documents from the MCP server. Store URLs in the index or build identity. Add `url` to block-link locators, which hold raw hrefs relative to the linking page. Probe the HTTP server at startup or request time.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|---|---|---|---|
| Javadoc member | `javadoc: http://h:8080/api`, path `com/x/A.html`, anchor `m(int)` | `url` = `http://h:8080/api/com/x/A.html#m(int)` | N/A |
| Special chars | guide path `My Guide/über.html`, anchor `a b<c>` | segments and fragment are percent-encoded; `/` is kept | N/A |
| Sample file | `samples` set, path `foo/Main.java` with lines | `url` = samples base + path; no fragment | N/A |
| Converted deck | `originals` set, `original.relativePath` `deck.pptx` | `original.url` uses the originals base; the locator `url` uses the guides base for the `.md` | N/A |
| Folder not configured | no `docsUrls`, or no key for that folder | `url: null` | N/A |
| Older contract | `contractVersion: read-tools/3` | no `url` field anywhere | N/A |
| Bad config | `docsUrls.javadoc: ftp://x`, a relative URL, or an unknown key | startup fails with `INVALID_CONFIGURATION` | fail closed, as for other keys |

</frozen-after-approval>

## Code Map

- `app/config/.../ApplicationConfig.java` -- strict YAML load with an allowed-key set; add `docsUrls` (a map of four optional keys) and validate absolute http/https.
- `app/cli/.../BundleRepository.java:178` -- builds `ReadTools` per handle, so pass the doc URLs in here.
- `app/mcp/.../ReadTools.java:640` `locator()` (static), `:631` `citation()`, `:642` `section()` (static; the blocks' `picture()`), `:156` linked-hit `citation` map, `:380` `nodeSummary` -- every place a citation is emitted. Keep the static overloads URL-free for existing tests (`ReadToolsBoundaryTest:126`); `currentVersion(q)` gates the v4 additions.
- `app/mcp/.../ReadTools.java:79` -- validates responses against the schemas at runtime, so the schema must allow `url`.
- `docs/contracts/common.schema.json` -- the `locator` `$def` (`additionalProperties:false`, line 91), the citation (279) and the picture block; add optional `url` (string|null, maxLength 8192) to the locator, `original`, the linked citation and the picture.
- `docs/contracts/*.example.json`, `tools/contracts/verify_contracts.py` -- examples plus an extra-field mutation check; keep both passing.
- `app/mcp/.../AgentGuidance.java:10` and `plugins/luciad/skills/luciad-sdk/SKILL.md:123` -- currently "never claim a path is an accessible URL".
- `KnowledgeRecord.recordType()` -- gives the folder for each record; the folder names come from `IngestArgumentParser.java:30-45`.

## Tasks & Acceptance

**Execution:**
- [ ] `app/config/.../ApplicationConfig.java` + test -- `docsUrls` record component (an empty default keeps existing constructors), parsing and validation, plus the bad-config cases.
- [ ] `app/mcp/.../DocUrls.java` (new) + unit test -- the base URLs per folder; `Optional<String> url(folder, relativePath, anchor)` with encoding; folder choice for a record. Cover every row of the matrix.
- [ ] `app/mcp/.../ReadTools.java` -- hold `DocUrls` (default none); add `url` to the locator, `original`, the linked citation and the picture under `read-tools/4` only.
- [ ] `app/cli/.../BundleRepository.java` -- pass `config.docsUrls()` into `ReadTools`.
- [ ] `docs/contracts/common.schema.json`, one updated example, `docs/contracts/CHANGELOG.md` -- optional `url`, documented as additive to v4.
- [ ] `AgentGuidance.java`, `SKILL.md` -- use `url` when present and give it to the user as-is; never build URLs from paths.
- [ ] `application.example.yaml`, `docs/server-guide.md` -- `docsUrls` (commented out) and a short "Serve the docs" section with a `python -m http.server` example per folder.
- [ ] `docs/roadmap.md` -- record that the external-server form shipped; app-managed retention stays parked.

**Acceptance Criteria:**
- Given `docsUrls` is set and a build is active, when an agent calls `search_knowledge`, `resolve_symbol` or `get_record` under `read-tools/4`, then every `SOURCE` citation from a configured folder has a `url` that a static server rooted at that folder answers with 200, and Javadoc member URLs land on the member.
- Given no `docsUrls`, when any tool is called, then responses differ from today only by `url: null` under v4.

## Verification

**Commands:**
- `cd app; $env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk'; ./gradlew :config:test :mcp:test :cli:test` -- expected: all pass.
- `python tools/contracts/verify_contracts.py` -- expected: pass.

**Manual checks:**
- Serve the active build's Javadoc and samples folders with `python -m http.server`. Run `cli query search_knowledge` with `docsUrls` set, then fetch three returned URLs (type, member, sample): each returns 200 and the member anchor exists in the page.

## Implementation Notes

## Spec Change Log

## Review Triage Log
