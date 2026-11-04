---
name: luciad-local
description: Develop or explain Luciad code by searching and reading the installed SDK documentation and samples directly from disk. Use when the user selects the local-file approach or requests a file-only comparison against the Luciad MCP.
---

# Luciad through local files

This is a locally authored comparison skill following Luciad's documented approach of
concept guidance, documentation navigation and sample reading. It is not Luciad's official
skill bundle. For this selected mode, use filesystem search and reads as the source of
Luciad evidence. Do not call the Luciad MCP, browse online documentation, or reuse answers
from another comparison run. Other Luciad MCP skills do not apply to this mode.

## Find the installed release

Read [references/local-release.md](references/local-release.md) for this machine's release
root and entry points. A release explicitly selected by the user takes precedence. Verify
that the relevant paths exist; ask for the release location if they do not. Keep claims
and citations tied to that release rather than assuming newer online APIs are available.

## Retrieve and use evidence

- Start from the user's task. Search article filenames/headings or sample source with `rg`
  and `rg --files`, narrowed to the relevant documentation or sample subtree. For a known
  class, locate its Javadoc by filename before doing broader searches.
- Read useful article sections for concepts and constraints, and relevant sample classes
  for implementation patterns. Open linked API pages for exact contracts. Read bounded
  portions around matches; avoid dumping an entire reference tree or large generated index.
  When HTML obscures the prose, extract readable text locally with an available parser,
  preserving signatures, code, tables and headings.
- Before presenting code, verify each Luciad type and member used against the local API
  reference: declaring type, exact signature, overload, inheritance and relevant constraints.
  Follow links to declarations for inherited members. Keep unresolved or ambiguous names
  explicit; do not silently invent a name or correct a presumed typo without evidence.
- Compose the implementation using verified APIs and ordinary engineering judgment.
  Examples illustrate possibilities; they do not restrict designs to demonstrated patterns.
  Distinguish documented behavior from a proposed design or inference.
- Compile/test against the selected installed SDK when the user's project supports it.
  Report what was actually checked and repair errors using the local evidence. Documentation
  membership alone does not prove that a program compiles or behaves correctly.

## Cite and report limits

Cite the installed SDK version, relative documentation/sample path, and existing heading,
anchor or source lines. Do not invent anchors or treat disk paths as public URLs. Failure
to find a symbol in searched files means it remains unverified; it does not prove global
absence. If local evidence is missing, report that limitation instead of switching sources
or silently using Luciad-specific details from memory.

For a comparison run, search only the corpus selected in the prompt. Do not read converted
training material or additional sample sources when the other approach was not given them.
