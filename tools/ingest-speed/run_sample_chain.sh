#!/bin/bash
# Time the whole chain on the timing sample (spec-ingest-parallel.md, part 1): ingest, embed (reusing saved vectors),
# ingest again, publish and activate into a check index. Never the full inputs, never the live index.
# usage: run_sample_chain.sh <cli install folder> <run name>
# Needs: the sample ($SAMPLE), saved vectors to seed from ($VECTORS, a .vectors folder of a full build of the same
# producer), and Ollama with the models below. embed refuses more than 5,000 new passages (TEXT_VECTORS_LARGE_RUN).
set -u
CLI_DIR=$1; NAME=$2
HERE=$(cd "$(dirname "$0")" && pwd)
WORK=${WORK:-D:/tmp/ingest-speedup}; SAMPLE=${SAMPLE:-D:/tmp/ingest-speedup/sample}
VECTORS=${VECTORS:-D:/tmp/5-9-f/staging/.vectors}
M=${MODEL:-D:/tmp/hybrid-eval/embeddinggemma-2-q8}
export JAVA_HOME=${JAVA_HOME_25:-"C:/Program Files/Eclipse Adoptium/jdk-25.0.5.10002-hotspot"}
export JAVA_TOOL_OPTIONS="-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk"
CLI="$CLI_DIR/bin/cli.bat"; OUT="$WORK/$NAME"; LOG="$WORK/logs/$NAME-chain.log"
CHECK="$WORK/check-$NAME"
step() { local name=$1; shift; local s=$(date +%s.%N); "$@" >> "$LOG" 2>&1; local rc=$?; local e=$(date +%s.%N)
  echo "TIME $name $(awk "BEGIN{printf \"%.1f\", $e-$s}") s exit=$rc" | tee -a "$WORK/logs/$NAME-chain.time"; return $rc; }
rm -f "$LOG" "$WORK/logs/$NAME-chain.time"; rm -rf "$CHECK"; mkdir -p "$CHECK/index"
cat > "$CHECK/application.yaml" <<EOF
indexRoot: $CHECK/index
sourceDefault: "2024.0"
port: 8768
stdio: false
embeddingModel: $M
EOF
start=$(date +%s.%N)
step "ingest 1" bash "$HERE/run_sample.sh" "$CLI_DIR" "$NAME" --no-analysis
B=$(basename "$(ls -d "$OUT"/b-* | head -1)")
step "seed vectors" cp -r "$VECTORS" "$OUT/.vectors"
step "embed" "$CLI" embed --out "$OUT" --sdk-version 2024.0 --build "$B" --model "$M" --ollama-model embeddinggemma-2:270m-q8_0-text \
  --picture-model embeddinggemma-2:440m-q8_0-text-vision --javadoc "$SAMPLE/javadoc" --guides "$SAMPLE/guides" || exit 1
cp "$OUT/$B/ingestion-times.json" "$WORK/logs/$NAME-ingest1-times.json" 2>/dev/null
step "ingest 2" bash -c "cd '$WORK/cwd-$NAME' && '$CLI' ingest --javadoc $SAMPLE/javadoc --samples $SAMPLE/samples --guides $SAMPLE/guides \
  --picture-descriptions D:/workspace/luciad-mcp/local/picture-descriptions --config $SAMPLE/config --out '$OUT' --sdk-version 2024.0 --model $M" || exit 1
cp "$OUT/$B/ingestion-times.json" "$WORK/logs/$NAME-ingest2-times.json"
step "publish" "$CLI" publish-staged --config "$CHECK/application.yaml" "$OUT" 2024.0 "$B" || exit 1
step "activate" "$CLI" activate --config "$CHECK/application.yaml" 2024.0 "$B" || exit 1
end=$(date +%s.%N)
echo "TIME chain $(awk "BEGIN{printf \"%.1f\", $end-$start}") s" | tee -a "$WORK/logs/$NAME-chain.time"
grep "^TIME" "$LOG"
