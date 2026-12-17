#!/usr/bin/env bash
# Reranker diagnosis: start a second container from the live image on 8767 for each configuration, measure, remove it.
# Usage: bash run_all.sh [LABEL ...]   (default: all). E_LIB = lib folder of the part E build (commit 5344c46, -PonnxGpu=true).
set -u
export MSYS_NO_PATHCONV=1
D="$(cd "$(dirname "$0")" && pwd -W 2>/dev/null || pwd)"
B=D:/workspace/luciad-mcp/build
E_LIB=${E_LIB:-D:/tmp/e-build/app/cli/build/install/cli/lib}
mkdir -p "$D/results" "$D/config"
# label model tokens code
CONFIGS="none - 256 today
minilm-256 rerank-minilm-l6 256 today
minilm-512 rerank-minilm-l6 512 today
mxbai-256 rerank-mxbai-xsmall 256 today
mxbai-512 rerank-mxbai-xsmall 512 today
gte-256 rerank-gte-modernbert 256 today
gte-512 rerank-gte-modernbert 512 today
minilm-256-E rerank-minilm-l6 256 E
minilm-512-E rerank-minilm-l6 512 E
mxbai-512-E rerank-mxbai-xsmall 512 E
gte-256-E rerank-gte-modernbert 256 E
gte-512-E rerank-gte-modernbert 512 E"
echo "$CONFIGS" | while read -r label model tokens code; do
  if [ $# -gt 0 ] && ! printf '%s\n' "$@" | grep -qx "$label"; then continue; fi
  cfg="$D/config/$label.yaml"
  { echo 'indexRoot: /index'; echo 'sourceDefault: "2024.0"'; echo 'port: 8767'; echo 'stdio: false'; echo 'bindAddress: "0.0.0.0"'
    echo 'embeddingModel: /models/embed'
    if [ "$model" != "-" ]; then echo 'rerankModel: /models/rerank'; echo "rerankMaxTokens: $tokens"; echo 'rerankDevice: gpu'; fi; } > "$cfg"
  mounts=(-v "$cfg:/config/application.yaml:ro" -v luciad-mcp-index:/index:ro -v "$B/embeddinggemma-2-q8:/models/embed:ro")
  [ "$model" != "-" ] && mounts+=(-v "$B/$model:/models/rerank:ro")
  [ "$code" = "E" ] && mounts+=(-v "$E_LIB:/opt/luciad-mcp/lib:ro")
  docker rm -f luciad-mcp-diag >/dev/null 2>&1
  docker run -d --name luciad-mcp-diag --gpus all -p 127.0.0.1:8767:8767 "${mounts[@]}" luciad-mcp-gpu:live >/dev/null || { echo "$label: start failed"; continue; }
  for i in $(seq 1 120); do docker logs luciad-mcp-diag 2>&1 | grep -q "listening at" && break
    [ "$(docker inspect -f '{{.State.Running}}' luciad-mcp-diag)" = false ] && break; sleep 2; done
  if ! docker logs luciad-mcp-diag 2>&1 | grep -q "listening at"; then echo "$label: not ready"; docker logs --tail 15 luciad-mcp-diag; continue; fi
  python "$D/diag_run.py" --url http://127.0.0.1:8767/mcp --label "$label" --out "$D/results/$label.json"
  stops=$(docker logs luciad-mcp-diag 2>&1 | grep -c "Reranking stopped"); echo "$label rerank stops: $stops"
  python -c "import json,sys;p=sys.argv[1];d=json.load(open(p));d['rerankStops']=int(sys.argv[2]);json.dump(d,open(p,'w'),indent=1)" "$D/results/$label.json" "$stops"
  docker logs luciad-mcp-diag > "$D/results/$label.log" 2>&1
  docker rm -f luciad-mcp-diag >/dev/null
done
