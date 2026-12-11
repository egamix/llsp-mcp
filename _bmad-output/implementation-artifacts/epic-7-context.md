# Epic 7 Context: Agent Guidance & Usability

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Give the coding agent guidance that makes it use the six MCP tools well: find evidence, resolve exact APIs, read context, write code, check every Luciad name, compile and test outside the server, then repair. Story 7.1 shipped the `luciad-sdk` skill. Story 7.2 (typed citations) is parked. Story 7.3, the current work, fixes two gaps found by the 2026-12-11 MVP check. First, the agent checked a list of names made before writing, so a name added while writing (`TLcdAWTUtil.isEventDispatchThread()`, which does not exist) broke the compile. Second, it searched only for how to call single APIs, never for how to work correctly in an SDK area, so it broke the model locking rule even though the server returns that rule when asked.

## Stories

- Story 7.1: Ship the agent SKILL.md (done)
- Story 7.2: Guarantee typed citations on primary content (parked)
- Story 7.3: Check the finished code and look up area rules (backlog, current)

## Requirements & Constraints

- Guidance uses only the six actual tool names: `search_knowledge`, `resolve_symbol`, `get_record`, `get_relationships`, `check_symbols`, `index_status`. No seventh tool.
- The server proves that a name exists in the catalog and returns evidence. It does not compile, run or render code. The agent compiles and tests externally and reports unresolved or untested results honestly. It never invents an API from memory.
- Name checks take their input from the finished files after the last edit: the imports and the Luciad members they use. A list made before writing does not count.
- Before writing code, the agent searches how to do the work correctly in each SDK area the code changes (models, threads, layers and views, controllers, add-on lifecycle, workspaces and similar), then follows the rules returned. Phrase this by area. Add no rule for a single class, topic or query.
- The skill must stay within its current length (about 134 lines and 1,220 words now). Edit or compress existing text; do not just append.
- A skill is read once at the start of a task, so add mid-task reminders:
  - one line each in the MCP server instructions, which stay in context;
  - a Claude Code plugin hook that runs after an edit to a `.java` file and reminds the agent to check the Luciad names in that file before compiling;
  - check whether Codex plugins support the same hook. If they do not, say so in the plugin README.
- Success test: re-run the 2026-12-11 MVP task plus two coding tasks in other SDK areas that do not use these classes (for example the 2026-11-06 clustering task). Count unchecked names, guessed names and rule violations, not only compile success. A fix that helps only the MVP task does not count. Run each task also with plain file reading and with Grounded Docs over the same inputs.
- Explicitly out of scope: search boosting for enum constants or terrain terms, synonyms, a server-side "check this source file" tool (revisit only if 7.3 does not stop unchecked names), and adding practices to every search hit.

## Technical Decisions

- Skill: `plugins/luciad/skills/luciad-sdk/SKILL.md` (tool details in `references/tools.md`). Its step 5 is the name-check step to rewrite.
- Server instructions text: `app/mcp/src/main/java/com/luciadmcp/knowledge/mcp/AgentGuidance.java`.
- One plugin serves Claude Code (`plugins/luciad/.claude-plugin/plugin.json`, `.mcp.json`) and Codex (`.codex-plugin/plugin.json`, `codex.mcp.json`). The hook goes in the Claude Code side.
- Contract `read-tools/4` stays. New fields may be added inside it; removing, renaming or changing the meaning of a field needs `read-tools/5` (planned for 5.9). 7.3 changes guidance only, not schemas.
- Coding rules come from two places. Rules that an API's own Javadoc states are returned by `check_symbols` with each confirmed name (5.10). Cross-cutting rules that no single API states become approved practices, tagged by SDK area and linked to the APIs they govern (3.6). Technique tags become a filter on `search_knowledge`. When practices exist, the area search step filters on the area's tag.
- Practice tags use a fixed, curated list of SDK subject areas (model changes, threading, add-on lifecycle, workspaces, layers and views, controllers). They are not inferred per task.

## Cross-Story Dependencies

- 7.3 runs its check after 5.10 (type member list in `get_record`, near names and usage rules in `check_symbols`), so the skill also mentions the member list once. 5.10 itself updates the skill with one line each for member list, near names and usage rules; 7.3 must stay within the length budget after those lines.
- The area-tag filter in the area search step depends on 3.6 (approved practices with technique tags, reactivated 2026-12-11, still backlog). Until then the step uses plain area searches.
- 5.9 (compact responses, `read-tools/5`) is independent but changes response fields the skill may describe.
- Sprint tracker key: `7-3-check-finished-code-and-look-up-area-rules`. The current branch `feature/5-10-7-3-members-near-names-area-rules` covers 5.10 and 7.3 together.
