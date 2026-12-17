# 5.9 part F check: ingest --reuse of the live bundle b-032ba5ca with this branch, into a new staging folder that starts from the
# part C staging's vectors and file hashes. Compare with the full build b-b2348036 (part-c/build-c.sh).
set -e
export JAVA_TOOL_OPTIONS="-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk"
L=/d/workspace/luciad-mcp/local; OUT=D:/tmp/5-9-f/staging
CLI=/d/workspace/luciad-mcp/app/cli/build/install/cli/bin/cli.bat
R="D:/Luciad Training/1. Installation/LuciadLightspeed_2024.0.07"
J="$R/docs/reference/LuciadLightspeed"; G=$L/guides; P=$L/picture-descriptions; A=$L/analysis
CTX=$A/context/b4b63ab099ced39c89dab1d796f23e53540786a4c58278d5e2c0d2a57b22127e
PKG=$A/ideas/candidates/5f81b6a041fa36da6a2f081f341cc446ec57801bf2e1422290cb88ca2ef9dec7.json
APR=$A/ideas/analysis-approval-9.json
REUSE=D:/workspace/luciad-mcp/build/container-index/2024.0/b-032ba5ca6148455f338084dd185b72eb46493c1f375a87b0ee6bffbeb1ba44ae
M=D:/tmp/hybrid-eval/embeddinggemma-2-q8
date; $CLI ingest --javadoc "$J" --samples "$R/samples/src" --guides $G --picture-descriptions $P --config $L/config \
  --analysis-context $CTX --analysis-package $PKG --analysis-approval $APR --analysis-groups $A/ideas/idea-groups.json \
  --out $OUT --sdk-version 2024.0 --model $M --reuse $REUSE 2>&1 | grep -v "^INFO\|^WARNING\|^[A-Z][a-z][a-z] [0-9][0-9], \|^SLF4J\|^Picked" | cut -c1-600 | tail -5
date
# The first --reuse run stops at the embedding stage; then embed (every vector is already saved) and repeat this script:
#   cli embed --out D:/tmp/5-9-f/staging --sdk-version 2024.0 --build <buildId> --model $M --ollama-model embeddinggemma-2:270m-q8_0-text \
#     --picture-model embeddinggemma-2:440m-q8_0-text-vision --javadoc "$J" --guides $G
