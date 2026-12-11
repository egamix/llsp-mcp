#!/bin/bash
# Copies the host index root into the container's index volume: new bundles first, then active.json, so the
# running server only sees a pointer to a complete bundle. Publish and activate on the host first:
#   cli publish-staged --config <host config> <staging> 2024.0 <buildId>; cli activate --config <host config> 2024.0 <buildId>
#   deploy/gpu/sync-index.sh
set -e
export MSYS_NO_PATHCONV=1
ROOT=${LUCIAD_ROOT:-D:/workspace/luciad-mcp/build}
docker volume create luciad-mcp-index >/dev/null
docker run --rm --user 0 --network none -v luciad-mcp-index:/dst -v "$ROOT/container-index:/src:ro" --entrypoint sh "${1:-luciad-mcp-gpu:live}" -c '
  set -e
  for d in /src/*/; do s=$(basename "$d"); mkdir -p "/dst/$s"
    for b in "$d"b-*; do [ -d "/dst/$s/$(basename "$b")" ] || cp -a "$b" "/dst/$s/"; done; done
  chmod -R a+rX /dst
  cp /src/active.json /dst/active.json.new && chmod a+r /dst/active.json.new && mv /dst/active.json.new /dst/active.json
  cat /dst/active.json; echo'
