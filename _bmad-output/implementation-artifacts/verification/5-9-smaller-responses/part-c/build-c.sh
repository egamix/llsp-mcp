# 5.9 part C: the live build's inputs (local/analysis/build-live-config.sh, build b-032ba5ca) ingested by this branch,
# into a new staging folder that starts from a copy of the live vector cache. The live staging and index are not touched.
set -e
export JAVA_TOOL_OPTIONS="-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk"
L=/d/workspace/luciad-mcp/local; SRC=/d/tmp/pictures/staging-topic; OUT=D:/tmp/5-9-c/staging; LOG=/d/tmp/5-9-c/log
mkdir -p $LOG /d/tmp/5-9-c/staging; cd $LOG
[ -d /d/tmp/5-9-c/staging/.vectors ] || cp -r $SRC/.vectors /d/tmp/5-9-c/staging/.vectors
CLI=/d/workspace/luciad-mcp/app/cli/build/install/cli/bin/cli.bat
R="D:/Luciad Training/1. Installation/LuciadLightspeed_2024.0.07"
J="$R/docs/reference/LuciadLightspeed"; G=$L/guides; P=$L/picture-descriptions; A=$L/analysis
CTX=$A/context/b4b63ab099ced39c89dab1d796f23e53540786a4c58278d5e2c0d2a57b22127e
PKG=$A/ideas/candidates/5f81b6a041fa36da6a2f081f341cc446ec57801bf2e1422290cb88ca2ef9dec7.json
APR=$A/ideas/analysis-approval-9.json
M=D:/tmp/hybrid-eval/embeddinggemma-2-q8
ing(){ $CLI ingest --javadoc "$J" --samples "$R/samples/src" --guides $G --picture-descriptions $P --config $L/config \
  --analysis-context $CTX --analysis-package $PKG --analysis-approval $APR --analysis-groups $A/ideas/idea-groups.json \
  --out $OUT --sdk-version 2024.0 --model $M 2>&1 | grep -v "^INFO\|^WARNING\|^[A-Z][a-z][a-z] [0-9][0-9], \|^SLF4J\|^Picked" | cut -c1-600 || true; }
date; ing > ingest1.log; tail -3 ingest1.log
B=$(grep -o "build b-[0-9a-f]\{64\}" ingest1.log | tail -1 | cut -d" " -f2); [ -n "$B" ] || { echo NO_BUILD; exit 1; }; echo "build $B"
date; $CLI embed --out $OUT --sdk-version 2024.0 --build $B --model $M --ollama-model embeddinggemma-2:270m-q8_0-text --picture-model embeddinggemma-2:440m-q8_0-text-vision --javadoc "$J" --guides $G 2>&1 | grep -v "^Picked\|^SLF4J" | tail -12
date; ing > ingest2.log; tail -3 ingest2.log
date; echo BUILD_DONE $B
