#!/bin/bash
# Starts the live server container on 127.0.0.1:8766 (restarts with Docker). Paths default to the local layout.
#   deploy/gpu/run.sh [image]
set -e
export MSYS_NO_PATHCONV=1
ROOT=${LUCIAD_ROOT:-D:/workspace/luciad-mcp/build}
docker run -d --name luciad-mcp --restart unless-stopped --gpus all -p 127.0.0.1:8766:8766 \
  --read-only --cap-drop ALL --security-opt no-new-privileges --tmpfs /tmp:rw,noexec,nosuid,size=64m \
  -v "$ROOT/container/application.yaml:/config/application.yaml:ro" -v luciad-mcp-index:/index:ro \
  -v "$ROOT/embeddinggemma-2-q8:/models/embed:ro" -v "$ROOT/rerank-minilm-l6:/models/rerank:ro" \
  "${1:-luciad-mcp-gpu:live}"
