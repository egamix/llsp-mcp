---
title: 'Work Items 5.10 + 7.3: type members, near names, usage rules; check finished code and area rules'
type: 'feature'
created: '2026-12-12'
status: 'in-review'
baseline_commit: '7cc6091c375d52d38a50a31e821e17bf419d1afc'
route: 'dispatch'
story_key: '5-10-type-members-and-near-names'
story_keys: ['5-10-type-members-and-near-names', '7-3-check-finished-code-and-look-up-area-rules']
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-5-context.md'
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
  - '{project-root}/_bmad-output/planning-artifacts/mvp-check-2026-12-11-fixes.md'
  - '{project-root}/_bmad-output/implementation-artifacts/verification/usage-rules-measurement-2026-12-11.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** In the 2026-12-11 MVP check the agent could not list a type's members, got no near names for a wrong member (`ABOVE_GROUND`), never saw the Javadoc locking rules of the types it used, and checked a name list made before writing, so a name added later broke the compile.

**Approach:** Additive `read-tools/4` fields: `get_record` lists a type's declared members; `check_symbols` suggests near names for an unknown member and returns the Javadoc rule sentences of each exact name. The skill checks names from the finished files and looks up the rules of each SDK area before writing; the server instructions and a Claude Code hook after `.java` edits remind it mid-task. Both Work Items ship on one branch (owner, 2026-12-12).

**Decisions (owner, 2026-12-12):** Member list order is grouped by kind (fields and constants, constructors, methods) and alphabetical within each group, like Javadoc's summary tables. Source order would need a reingest. The spec stays as one file covering both Work Items.

## Boundaries & Constraints

**Always:** Built only from member records, owner and supertype links, and Javadoc text the index already holds. Current verdicts and fields stay as they are for inputs that resolve today. New fields are optional/nullable, `read-tools/4` only; `/2` and `/3` unchanged. New work runs under the existing request budget; when it runs out, the field is left partial and the reason says so. Skill stays at or below 134 lines / 1,221 words.

**Never:** No rule naming a type, topic or query (no boosts, synonyms, per-case text). No reingestion or schema change to the catalog. No linked explanations as usage rules. No new MCP tool. No changes to 5.9 (ID length).

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Member list | `get_record` on a TYPE API record, first page | `members`: up to 200 declared members `{kind, signature, recordId}`, `membersTruncated` | Not on member/guide/sample records, not on continuation pages |
| Big type | type with >200 members | first 200, `membersTruncated: true` | — |
| Near name, constant | `TLcdCoverageAltitudeMode#ABOVE_GROUND` | `UNKNOWN_IN_SCOPE`; `candidateRecordIds` include `ABOVE_GROUND_LEVEL`; reason lists up to 5 names | Owner not EXACT → no suggestions, verdict as today |
| Near name, wrong case / method | `Owner#abovegroundlevel`, `Owner#isEventDispatchThread()` | closest members of type + supertypes, most shared name parts then edit distance (case-insensitive) | Existing overload/JDK/sample advice keeps priority |
| Usage rules | EXACT `ILcdModel#addElement(Object,int)` | `usageRules` from member Javadoc and declaring type's class description, each `{text, recordId, forImplementers}`, ≤8 per name, each sentence once per response | Parameter-value notes (null, range) dropped; budget out → rules omitted, reason notes it |

</frozen-after-approval>

## Code Map

- `app/mcp/.../ReadTools.java` -- `fetch` (192-263) + `found` (264-271): add `members` for TYPE API records at section offset 0; account for its bytes in the existing admission (`found` feeds `elementBytes`). `check` (473-582): near names in the UNKNOWN branch after JDK/overload/sample advice (495-541); usage rules in the post-pass beside modifiers/toImplement (551-579). Reuse `block`, `firstSentence`, `timed`, `Budget`.
- `app/mcp/.../TypeFacts.java` -- `toImplement` (244-286) is the pattern: lineage → `symbols.byRecordId` → `symbols.members(canonicalKey,N)`. Put member list, near names and rule extraction here or in a new `MemberFacts` beside it.
- `app/retrieval/.../InheritedMembers.java` -- `lineage(typeRecordId)` (88-109), `split(symbol)` (144). Reuse, do not change.
- `app/catalog-sqlite/.../SqliteSymbolSource.java:79-89` -- `members(key,limit)`, ordered by canonical key; kinds TYPE/METHOD/CONSTRUCTOR/FIELD/ENUM_CONSTANT. Signature = member part of canonical key.
- Javadoc text: `content.sectionPage(id,0,1)` section `api`; blocks label `description` and NOTE blocks; skip parameter/returns/throws labels.
- `docs/contracts/get_record.response.schema.json` (FOUND item, `additionalProperties:false`, ~259-292), `check_symbols.response.schema.json` (verdict ~120-155, "read-tools/4:" descriptions), `*.example.json`, `CHANGELOG.md` (newest on top).
- `app/mcp/.../AgentGuidance.java:7-13` -- `INSTRUCTIONS`; append reminders at the end (MvpConnectionTest needs tool names and `read-tools/2` in the first 512 chars).
- `plugins/luciad/skills/luciad-sdk/SKILL.md` (only source; workflow steps L37-61, step 5 = name check) and `references/tools.md`.
- `plugins/luciad/.claude-plugin/plugin.json` (v0.1.0), `.codex-plugin/plugin.json`; no hooks yet. New `plugins/luciad/hooks/hooks.json` + script via `${CLAUDE_PLUGIN_ROOT}`.
- Tests: `app/cli/.../pipeline/MvpConnectionTest.java` (fixtures 21-50, real MCP client, schema-validated), `app/mcp/.../TypeFactsTest.java`, `ReadToolsBoundaryTest.java`.
- Docs: `README.md:136-198` (plugin), `docs/server-guide.md:401-407`.

## Tasks & Acceptance

**Execution:**
- [x] `TypeFacts.java` (or new `MemberFacts.java`) + unit tests -- declared member list (order: by kind, then alphabetical), near-name ranking (name parts split at `_`/camel case, lowercase; then Levenshtein), rule-sentence extraction (measurement patterns, parameter-value filter, implementer flag) -- pure logic, testable alone.
- [x] `ReadTools.java` -- wire `members`/`membersTruncated` into `get_record`; near names into `check_symbols` UNKNOWN branch (`candidateRecordIds` ≤5, reason); `usageRules` in post-pass with per-response sentence dedup -- one place per tool.
- [x] `docs/contracts/*` -- schemas, examples, CHANGELOG entry -- contract.
- [x] `MvpConnectionTest.java` fixtures -- constants class, interface, >200-member type, rule sentences in member, type and implementer-only text; tests per I/O matrix -- end-to-end over the client with schema validation.
- [x] `SKILL.md`, `references/tools.md` -- step 5 names from finished files; new step before writing: search each SDK area changed (models, threads, layers and views, controllers, add-on lifecycle, workspaces) and follow returned rules; one line each for member list, near names, usage rules; stay within budget.
- [x] `AgentGuidance.java` -- two one-line reminders (check names in finished files; look up area rules).
- [x] `plugins/luciad/hooks/hooks.json` + `hooks/java-edit-reminder.sh`, `plugin.json` versions 0.2.0 -- PostToolUse `Edit|Write|MultiEdit` on `*.java` adds a reminder; check Codex plugin hook support in Codex docs; README plugin section says what Codex gets.
- [x] `README.md`, `docs/server-guide.md` -- one line each.

**Acceptance Criteria:**
- Given the existing test suite, when run, then all current check_symbols/get_record tests pass unchanged.
- Given a running server on a real build, when checking `TLcdCoverageAltitudeMode#ABOVE_GROUND`, `ILcdModel#addElement(Object,int)` and fetching `TLcdCoverageAltitudeMode`, then the response shows `ABOVE_GROUND_LEVEL` as a candidate, the write-lock rule, and the constant in `members`.
- Given Claude Code with the plugin, when a `.java` file is edited, then the agent gets the reminder; editing other files gives nothing.

## Implementation Notes

- Pure logic in new `MemberFacts.java` (member order, name parts, Levenshtein, rule sentences); catalog and Javadoc reads in `TypeFacts` (`members`, `nearNames`, `rulesOf`).
- Rule sources: `description` blocks (paragraphs and list items) and `NOTE` blocks; implementer flag from the label (Implementation Requirements/Note) or the wording (implementations, subclasses, override, …). Parameter-value filter: any sentence naming `null`, or a range word together with a parameter name or "parameter/argument/value/index/given/specified".
- Members are added after the record's sections are fitted, halved until they fit the response budget; the member read charges 1 work unit. Near names exclude constructors and the query name itself, one candidate per name, nearest declaration first. A candidate counts only if it shares a name part with the query or its case-insensitive edit distance is at most a third of the longer name; with none, no suggestions.
- The member-list budget fallback (halved list; fields left out when even an empty list does not fit) is covered by `MvpConnectionTest.memberListFitsTheResponseBudget`.
- `usageRules` runs after modifiers/toImplement as its own pass; on a budget limit it stays null and the reason gets "; usageRules not computed within the request budget".
- Codex plugins load the same `hooks/hooks.json` (manually installed plugins in Codex desktop, after the user trusts the hook; `apply_patch` matches `Edit|Write`). The script reads `tool_input.file_path` (Claude Code) or the patch's `*** Update File:` lines (Codex).
- New read-tools/4 examples are real responses from the live build; added to `tools/contracts/verify_contracts.py` (not run here: no `jsonschema` module on this host; the server validated every response against the same schemas).
- Live check: [verification/5-10-7-3.md](verification/5-10-7-3.md).

## Spec Change Log

## Review Triage Log

| # | Finding | Verdict | Evidence | Route |
|---|---|---|---|---|
| 1 | `java-edit-reminder.sh:7`: the Codex patch pattern `[^"\\]*` stops at a JSON-escaped Windows path separator, so `*** Update File: D:\\ws\\Foo.java` gets no reminder | medium | Reviewer ran the script: the backslash path printed nothing, the same patch with `/` printed the reminder. Claude Code's `file_path` pattern is unaffected. | patch |
| 2 | Near names have no relevance cutoff: an unknown member that shares nothing with real names (or a nested-type name split at `.`, e.g. `p.Mode.Builder`) gets 5 unrelated suggestions | medium | `MemberFacts.nearest` ranks every candidate and `MemberFactsTest` asserts 5 results for `"X"`. Unrelated "near names" invite the same plausible-but-wrong pick as the MVP check's altitude constant. | patch |
| 3 | `ReadTools.withMembers` fallback (halving under a small `responseBytes`, dropping the fields, work-limit catch) has no test | medium | `membersNearNamesAndUsageRules` runs only at the default response size; nothing sets a small `limits.responseBytes` with members present. | patch |

## Verification

**Commands:**
- `app/gradlew -p app test` (with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk`) -- all pass.
- `graft build` after code edits.

**Manual checks:**
- Run a local server from `installDist` on the live build and run the three AC calls; record in `verification/5-10-7-3.md`.
- Re-run of the 2026-12-11 MVP task plus two tasks on other SDK areas (with plain-file and Grounded Docs arms) is the Work Items' acceptance check; it runs after merge and decides `done`. Until then both stay `review`.
