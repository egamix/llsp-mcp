#!/usr/bin/env bash
# PostToolUse hook of the luciad plugin: after an edit to a .java file, remind the agent to check the
# Luciad names in the finished file before compiling. Other files get no output.
# Claude Code passes tool_input.file_path; Codex passes an apply_patch whose "*** Update File: <path>"
# lines name the files; a JSON-escaped backslash (\\) is part of the path, while \n or a quote ends it.
# Needs only bash and grep.
input=$(cat)
files=$(printf '%s' "$input" | grep -oE '"file_path"[[:space:]]*:[[:space:]]*"[^"]*"|\*\*\* (Add|Update) File: ([^"\\]|\\\\)*')
if printf '%s\n' "$files" | grep -qE '\.java("|[[:space:]]*$)'; then
  printf '%s\n' '{"hookSpecificOutput":{"hookEventName":"PostToolUse","additionalContext":"A .java file was edited. Before compiling, run check_symbols (luciad MCP server, read-tools/5) on every Luciad import and member in the finished file, not on a list made before writing; fix anything not EXACT and follow the usageRules and the classRules of each name\u0027s ruleClasses."}}'
fi
exit 0
