#!/bin/bash
# Time one ingest of the timing sample (spec-ingest-parallel.md). Never the full inputs.
# usage: run_sample.sh <cli install folder> <run name> [--no-analysis]
# Sample: $SAMPLE (default D:/tmp/ingest-speedup/sample, made by make_sample.py). Runs go to $WORK/<run name>.
# Ends at the expected VECTORS_MISSING (exit 2): no embed runs here.
set -u
CLI_DIR=$1; NAME=$2; ANALYSIS=${3:-}
WORK=${WORK:-D:/tmp/ingest-speedup}; SAMPLE=${SAMPLE:-D:/tmp/ingest-speedup/sample}
L=D:/workspace/luciad-mcp/local; A=$L/analysis
M=${MODEL:-D:/tmp/hybrid-eval/embeddinggemma-2-q8}
export JAVA_HOME=${JAVA_HOME_25:-"C:/Program Files/Eclipse Adoptium/jdk-25.0.5.10002-hotspot"}
export JAVA_TOOL_OPTIONS="-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk ${EXTRA_JVM:-}"
ANALYSIS_ARGS=()
if [ "$ANALYSIS" != "--no-analysis" ]; then
  ANALYSIS_ARGS=(--analysis-context $A/context/b4b63ab099ced39c89dab1d796f23e53540786a4c58278d5e2c0d2a57b22127e
    --analysis-package $A/ideas/candidates/5f81b6a041fa36da6a2f081f341cc446ec57801bf2e1422290cb88ca2ef9dec7.json
    --analysis-approval $A/ideas/analysis-approval-9.json --analysis-groups $A/ideas/idea-groups.json)
fi
rm -rf "$WORK/$NAME"; mkdir -p "$WORK/logs" "$WORK/cwd-$NAME"; cd "$WORK/cwd-$NAME"
start=$(date +%s.%N)
"$CLI_DIR/bin/cli.bat" ingest --javadoc $SAMPLE/javadoc --samples $SAMPLE/samples --guides $SAMPLE/guides \
  --picture-descriptions $L/picture-descriptions --config $SAMPLE/config "${ANALYSIS_ARGS[@]}" \
  --out "$WORK/$NAME" --sdk-version 2024.0 --model $M > "$WORK/logs/$NAME.log" 2>&1
rc=$?
end=$(date +%s.%N)
echo "$NAME exit=$rc seconds=$(awk "BEGIN{printf \"%.1f\", $end-$start}")" | tee "$WORK/logs/$NAME.time"
