<div align="center">

# 🛰️ Luciad Knowledge

### Your coding agent. Your documentation. Fewer invented APIs.

Turn SDK documentation, examples, and engineering guidance into knowledge your coding agent can actually use.

**Find the approach. Get the right APIs. Build with evidence.**

[Why it matters](#-why-luciad-knowledge) · [How it works](#-how-it-works) · [Get started](#-get-started) · [Example prompts](#-try-these-prompts)

</div>

---

Your agent knows Java. That does not mean it knows your SDK.

A method can look perfectly reasonable and still not exist. An example can be relevant but omit the initialization that makes it work. A correct API call can still violate a threading or resource-lifecycle rule buried in the documentation.

**Luciad Knowledge gives your agent the evidence before it makes those decisions.**

It combines an agent skill with a local knowledge service: the skill guides the development workflow; the service supplies documentation, connected examples, and API checks through MCP.

## ⚡ Ask for the outcome

> Use project knowledge to add asynchronous dataset loading with cancellation. Find a relevant example, follow its threading and cleanup requirements, implement the change, then build and test it.

The skill guides your agent to:

1. **Find** the relevant explanation and example.
2. **Read** the prerequisites, signatures, warnings, and constraints.
3. **Resolve** the APIs instead of guessing names or overloads.
4. **Implement** the change in your project.
5. **Check, compile, and test**—then repair using the actual failures.

You get a code change, evidence behind the important choices, and the build/test results. You stay in your coding assistant.

## 📚 What's inside

The development index for LuciadLightspeed 2024.0.07 holds:

| Source | Loaded |
|---|---|
| Javadoc | 118,012 API records: every class, method, field and overload with its signature, plus 858 narrative pages |
| Java samples | 17,663 records from all 2,028 sample files, grouped into the applications they belong to |
| Developer articles | All 929 HTML articles, as 2,095 sections |
| Sample descriptions | 218 official sample cards, linked to their Java entry points |
| Training material | The Lightspeed and Lucy training PDFs and slide decks, speaker notes included, as 424 sections that cite their page or slide |
| Explanations | 224 approved explanations, such as what each sample application does and how, every claim tied to cited lines |

Everything stays on your machine or your team's server: ingestion and search send nothing outside it.

## 🔍 What it does that reading files can't

**Search by meaning and by name at once.** Every query runs keyword search and vector search
together. "Labelling data" finds the labelling guide even though the guide never uses that phrase,
and an exact class name such as `TLspLabelPainter` still comes first.

**Checks names before the compiler does.** `check_symbols` takes the classes, methods and overloads
the agent is about to write and answers `EXACT`, `AMBIGUOUS` or `UNKNOWN_IN_SCOPE`. It gives the
package to import and finds inherited members. For a wrong member name it suggests the closest real
ones, and with each confirmed name it returns the Javadoc's rule sentences (such as taking the model
write lock); `get_record` on a type lists its members. With it, Sonnet runs that followed the skill went from
2–3 compile attempts to 1.

**Follows the code, not just the text.** Ingestion records which classes each sample constructs and
calls, which APIs each explanation covers, and which sample each explanation describes. The top search
hits come with up to six linked records each, so the agent goes from a guide section to the API and to a sample
that uses it in one step.

**Explanations with receipts.** Model-written explanations are only published after a check
confirms that every cited line exists and every API name is real. Each one shows who approved it:
a person, or the automatic check. Unsupported claims are withheld, not published.

**Says what it doesn't know.** Every answer names the build that produced it and whether the
evidence is complete. An empty result says why: no match, unknown in this SDK, or incomplete docs.

**Training material becomes searchable.** PDF and PowerPoint training decks are converted to text
before ingestion, so slide content and speaker notes are searched like any other guide.

### Six read-only tools

| Tool | What the agent uses it for |
|---|---|
| `search_knowledge` | Find docs, samples, guides and explanations for a task |
| `resolve_symbol` | Turn a name into the exact API record |
| `get_record` | Read a record in full, with its source and citations |
| `get_relationships` | Walk the links: who uses this class, what this sample calls |
| `check_symbols` | Check a list of names before compiling |
| `index_status` | See which SDK build is served and how complete it is |

**Coming next:** pictures searchable by what they show (diagrams, screenshots, rendered maps), and
topic groups that join the docs, samples, training and pictures about one idea.

## ✨ Why Luciad Knowledge?

| | What it means for you |
|---|---|
| 🎯 **Precise API knowledge** | Distinct overloads, documented signatures, and explicit unknown or ambiguous references. |
| 📚 **Documentation that keeps its meaning** | Code formatting, instructions, tables, warnings, and API notes preserved through ingestion. |
| 🧩 **Connected context** | Move from an explanation to the relevant API, related types, and usage examples. |
| 🔎 **Search by intention** | Ask how to accomplish a task without already knowing the class or method name. |
| 🧾 **Evidence you can follow** | Source citations accompany retrieved content; uncertainty and limited coverage stay visible. |
| 🔒 **Knowledge under your control** | Local inputs and a local or trusted internal service, including offline environments. |

Project configuration selects the appropriate documentation once. You should not have to repeat library-release settings in every conversation.

## 🧠 How it works

The server turns SDK documentation and examples into a searchable local index. The plugin
guides the agent to retrieve cited evidence and verify API references through MCP. The agent
writes the code and runs the compiler and tests in your project.

[![Luciad Knowledge architecture showing the processing engine and gates for each source, indexing, publishing and search](docs/design/architecture.svg)](docs/design/architecture.html)

| If you want to | Open |
|---|---|
| Build, ingest SDK sources, or run the server | [Server guide](docs/server-guide.md) |
| See supported inputs, what's loaded, or what's planned | [Roadmap](docs/roadmap.md) |
| Trace how ingestion, serving, and reviewed explanations fit together | [Architecture diagram](docs/design/architecture.html) (open in a browser from a checkout) |
| Build and test changes to Luciad Knowledge | [Development guide](docs/development-guide.md) |

## 🚀 Get started

You need two things: a running **luciad server** with your SDK's documentation loaded, and the
**luciad plugin** in your coding agent. The plugin contains the skill and the connection to the
server, so you install one thing per agent.

### 1. Run the server

Build it, load your SDK's Javadoc, samples and selected guides, and start it. Follow the
[server guide](docs/server-guide.md). It serves at `http://127.0.0.1:8766/mcp` by default.
The server accepts connections from the same machine only, so run it where the agent runs.

### 2. Install the plugin

This repository is a plugin marketplace for both Claude Code and Codex. Use the repository URL
or a local clone path as `<marketplace>`.

**Claude Code**

```bash
claude plugin marketplace add <marketplace>
claude plugin install luciad@luciad-mcp
```

The server URL defaults to `http://127.0.0.1:8766/mcp`. For another URL, add
`--config server_url=http://127.0.0.1:<port>/mcp` to the install command, or later run
`/plugin configure luciad@luciad-mcp` in a session. Inside a session you can also install with
`/plugin marketplace add <marketplace>` and `/plugin install luciad@luciad-mcp`, which asks for the URL.

**Codex**

```bash
codex plugin marketplace add <marketplace>
codex plugin add luciad@luciad-mcp
```

Codex uses `http://127.0.0.1:8766/mcp`. For another URL, add this to `~/.codex/config.toml`;
it replaces the plugin's URL:

```toml
[mcp_servers.luciad]
url = "http://127.0.0.1:<port>/mcp"
```

### 3. Check it works

Restart the agent. In Claude Code, `/mcp` should list `plugin:luciad:luciad` as connected; in
Codex, `codex mcp list` should list `luciad`. Then ask:

> Which Luciad version are you answering from? Show the signature of TLspShapeLayerBuilder#newBuilder() with its source.

The plugin's skill, `luciad-sdk`, loads by itself for Luciad tasks. To call it explicitly in
Claude Code, run `/luciad:luciad-sdk`; in Codex, type `$` and pick `luciad-sdk`.

The plugin also has a hook (`hooks/hooks.json`, a bash script) that runs after each file edit: when
the edited file is a `.java` file, it reminds the agent to `check_symbols` the Luciad names in the
finished file before compiling. Claude Code runs it after `Edit`, `Write` and `MultiEdit`; other
files get no reminder. Codex supports plugin hooks only for plugins installed manually in Codex
desktop, and runs them only after you review and trust them; the reminder then fires after
`apply_patch` edits (untested: not yet seen in a live Codex session). Elsewhere Codex gets the skill and
server without the reminder.

<details>
<summary><strong>Update, uninstall, and moving from a manual setup</strong></summary>

| | Claude Code | Codex |
|---|---|---|
| Update | `claude plugin marketplace update luciad-mcp` | `codex plugin marketplace upgrade luciad-mcp` (Git marketplaces; a local path is read in place) |
| Uninstall | `claude plugin uninstall luciad@luciad-mcp` | `codex plugin remove luciad@luciad-mcp` |

If you set up luciad by hand before the plugin existed, remove the manual copies so the agent
doesn't get two of them:

- Claude Code: `claude mcp remove luciad`, and delete `~/.claude/skills/luciad` if present.
- Codex: delete `~/.agents/skills/luciad`. A `[mcp_servers.luciad]` entry in
  `~/.codex/config.toml` can stay only if you need it to change the URL; otherwise remove it.

</details>

## 💬 Try these prompts

Run these in your **Luciad Java application project**, with the plugin installed and the
`luciad` MCP server connected. Each prompt explicitly requests the `luciad-sdk` skill.
You can also invoke it directly: `/luciad:luciad-sdk` in Claude Code, or type `$` and select
`luciad-sdk` in Codex, then give it one of these tasks.

### Display a GeoJSON dataset

> Use the luciad-sdk skill to load a local GeoJSON file into our LuciadLightspeed map and fit the view to the loaded data. Find the relevant shipped sample, retrieve its loading and layer-creation code, and adapt it to this project. Verify the Luciad signatures against the served SDK version, then compile and test the change.

### Style roads and show selection

> Use the luciad-sdk skill to style our road features by their road-class attribute and highlight selected roads in the LuciadLightspeed view. Find the documented styling and selection approach plus a shipped example. Explain which model, layer and styling components we need, then implement it using verified APIs.

### Understand how a shipped sample fits together

> Use the luciad-sdk skill to find the shipped GeoJSON sample and trace how it loads data, creates a model, adds a layer and configures the view. Retrieve the relevant methods and available helper code across files. Explain the implementation sequence with sample paths and line citations, and identify any missing context before recommending code to reuse.

### Follow the SDK's threading guidance

> Use the luciad-sdk skill to move dataset loading off the UI thread in our LuciadLightspeed application. Read the available SDK guides, Javadoc and samples for threading, model updates and cleanup. Establish which operations belong on which thread, then implement background loading with cancellation. Cite the guidance behind the design and run the relevant tests.

### Diagnose an empty map layer

> Use the luciad-sdk skill to investigate why our LuciadLightspeed layer stays empty after we add features to its model. Inspect our loading and layer setup, then check the SDK documentation and samples for model-change notifications, bounds and coordinate references. Use the evidence to narrow the cause, make the justified fix, and verify it.

### Check our code against the loaded SDK

> Use the luciad-sdk skill to audit the Luciad calls in the Java files I have selected. First report the SDK version served by luciad. Resolve the types, members and overloads, check their documented constraints, and flag ambiguous or unverified references. Fix confirmed API mismatches and compile the project; keep runtime concerns separate from catalog-confirmed findings.

## 📦 Bring your team's knowledge

**One person maintains the knowledge collection. Everyone uses it through their assistant.**

Gather authorized local sources from the [supported input list](docs/roadmap.md#what-can-be-ingested)
and keep each SDK release separate. Use the [server guide](docs/server-guide.md) to import the
sources, inspect the report, and activate a validated build. Developers connect from their
assistant through the plugin.

## ❓ A few useful distinctions

**Is this a skill or an MCP server?**

Both. The skill is the agent-facing workflow. MCP connects it to the service that stores and retrieves knowledge.

**Do I need to retrain my model?**

No. Your agent retrieves project evidence during the task.

**Do I need an embedding model?**

Not for exact and lexical retrieval.

**Does “no results” mean an API does not exist?**

No. Search relevance and catalog-backed API resolution are different operations. The agent must distinguish missing results, incomplete coverage, ambiguity, and a confirmed exact match.

**Does it guarantee correct code?**

No. It supplies evidence and API checks; your compiler, tests, and review validate the resulting application.

---

**Less documentation hunting. Fewer plausible guesses. Better evidence behind the code.**
