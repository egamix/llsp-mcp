#!/bin/bash
# Part 2 acceptance on the timing sample (spec-ingest-parallel.md): time of a rebuild in the same --out folder after
# no change, a guide-code change and a Javadoc-code change, against a full sample ingest with the same code.
# Each case: ingest, embed when ingest stops for vectors, ingest again. Median of 3 in the note.
# usage: run_reuse_cases.sh <base cli> <guide-change cli> <javadoc-change cli>
# Never the full inputs, never the live index. embed only embeds passages without a saved vector; it refuses more
# than 5,000 (TEXT_VECTORS_LARGE_RUN).
set -u
BASE=$1; GUIDE=$2; JDOC=$3
WORK=${WORK:-D:/tmp/ingest-speedup}; SAMPLE=${SAMPLE:-D:/tmp/ingest-speedup/sample}
VECTORS=${VECTORS:-D:/tmp/5-9-f/staging/.vectors}
M=${MODEL:-D:/tmp/hybrid-eval/embeddinggemma-2-q8}; L=D:/workspace/luciad-mcp/local
export JAVA_HOME=${JAVA_HOME_25:-"C:/Program Files/Eclipse Adoptium/jdk-25.0.5.10002-hotspot"}
export JAVA_TOOL_OPTIONS="-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk"
OUT=$WORK/reuse; LOG=$WORK/logs/reuse.log; TIMES=$WORK/logs/reuse.time
mkdir -p "$WORK/logs" "$WORK/cwd-reuse"; : > "$LOG"; : > "$TIMES"

now() { date +%s.%N; }
ingest() { (cd "$WORK/cwd-reuse" && "$1/bin/cli.bat" ingest --javadoc $SAMPLE/javadoc --samples $SAMPLE/samples --guides $SAMPLE/guides \
  --picture-descriptions $L/picture-descriptions --config $SAMPLE/config --out "$OUT" --sdk-version 2024.0 --model $M) >> "$LOG" 2>&1; }
newest() { ls -t "$OUT/.staging" | grep '^b-' | head -1; }
embed() { "$1/bin/cli.bat" embed --out "$OUT" --sdk-version 2024.0 --build "$2" --model "$M" --ollama-model embeddinggemma-2:270m-q8_0-text \
  --picture-model embeddinggemma-2:440m-q8_0-text-vision --javadoc "$SAMPLE/javadoc" --guides "$SAMPLE/guides" >> "$LOG" 2>&1; }
# One rebuild: ingest; if it stops for vectors, embed and ingest again. Prints "<case> <seconds> <build> <passages embedded>".
rebuild() {
  local cli=$1 name=$2 s; s=$(now); echo "=== $name" >> "$LOG"
  ingest "$cli"; local rc=$? b; b=$(newest); local embedded=0
  if [ $rc -ne 0 ]; then
    embed "$cli" "$b" || { echo "$name embed failed" | tee -a "$TIMES"; exit 1; }
    embedded=$(grep -o "Passages: [0-9]* in [0-9]* records, [0-9]* to embed" "$LOG" | tail -1 | awk '{print $6}')
    ingest "$cli" || { echo "$name ingest failed" | tee -a "$TIMES"; exit 1; }
  fi
  echo "$name $(awk "BEGIN{printf \"%.1f\", $(now)-$s}") $b embedded=$embedded" | tee -a "$TIMES"
}
drop() { rm -rf "$OUT/.staging/$1" "$OUT/$1"; }

rm -rf "$OUT"; mkdir -p "$OUT"; cp -r "$VECTORS" "$OUT/.vectors"
rebuild "$BASE" warm-up        # saves the probe results and the file hashes, as any earlier build in this folder would
WARM=$(newest)
for i in 1 2 3; do drop "$WARM"; rebuild "$BASE" "full-$i"; done
BASEBUILD=$(newest)
for i in 1 2 3; do rebuild "$BASE" "no-change-$i"; done
for i in 1 2 3; do G=$(rebuild "$GUIDE" "guide-code-$i"); echo "$G"; [ $i -lt 3 ] && drop "$(echo "$G" | awk '{print $3}')"; done
GUIDEBUILD=$(newest)
for i in 1 2 3; do J=$(rebuild "$JDOC" "javadoc-code-$i"); echo "$J"; [ $i -lt 3 ] && drop "$(echo "$J" | awk '{print $3}')"; done
echo "base build $BASEBUILD, guide build $GUIDEBUILD" | tee -a "$TIMES"

# Output check: the guide rebuild against a full ingest with the same code in a fresh folder.
CMP=$WORK/reuse-cmp; rm -rf "$CMP"; mkdir -p "$CMP/.staging"
cp -r "$OUT/.staging/$GUIDEBUILD" "$CMP/.staging/"; cp -r "$OUT/$GUIDEBUILD" "$CMP/"
rm -f "$CMP/.staging/$GUIDEBUILD/2024.0/catalog-after-relationships.sqlite"
VEC=$OUT/.vectors; OUT=$WORK/reuse-check; rm -rf "$OUT"; mkdir -p "$OUT"; cp -r "$VEC" "$OUT/.vectors"
rebuild "$GUIDE" check-full-guide-code
rm -f "$OUT/.staging/$GUIDEBUILD/2024.0/catalog-after-relationships.sqlite"
python "$(dirname "$0")/compare_builds.py" "$CMP" "$OUT" --cli-lib "$GUIDE/lib" | tee -a "$TIMES"
