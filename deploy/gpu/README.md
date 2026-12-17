# Server image with GPU reranking

This image runs the server with the cross-encoder reranker on an NVIDIA GPU (`rerankDevice: gpu`). At fp32 and 256
tokens, the GPU adds about 0.09 s per search instead of 0.69 s on the CPU, with the same ranking. See the
[check](../../_bmad-output/implementation-artifacts/verification/gpu-reranker.md).

## Build

```sh
app/gradlew -p app -PonnxGpu=true :cli:installDist        # GPU build of ONNX Runtime (onnxruntime_gpu 1.29.0)
docker build -f deploy/gpu/Dockerfile -t luciad-mcp-gpu app/cli/build/install
```

Without `-PonnxGpu=true`, the server has the CPU build of ONNX Runtime and `rerankDevice: gpu` fails at startup.
The base image `nvidia/cuda:12.8.1-cudnn-runtime-ubuntu24.04` has CUDA 12.8, cuBLAS and cuDNN 9, which the
ONNX Runtime 1.29 CUDA provider needs. The build stops if cuBLAS or cuDNN is not on the loader path. The image is
about 10 GB.

## Configure

`/config/application.yaml` in the container:

```yaml
indexRoot: /index
sourceDefault: "2024.0"
embeddingModel: /models/embed
rerankModel: /models/rerank        # fp32 files, see tools/rerank-model
rerankMaxTokens: 256
rerankDevice: gpu
bindAddress: "0.0.0.0"             # so the published port reaches the server
```

The query embedder stays on the CPU. If CUDA cannot load (no GPU visible, driver too old), `serve` stops with
`RERANK_DEVICE_UNAVAILABLE`. With `lexicalFallback: true` it logs the reason and serves without reranking. It never
moves the reranker to the CPU on its own. The startup log names the device:
`Reranking the top hybrid hits with model <hash> from /models/rerank (256 tokens per pair, on gpu)`.

## Run (Docker)

The live server uses [compose.yaml](compose.yaml):

```sh
docker compose -f deploy/gpu/compose.yaml up -d      # start; also after changing the image or config
docker compose -f deploy/gpu/compose.yaml down       # stop and remove the container
docker logs luciad-mcp                               # startup line names the build's model hash and device
```

It runs `luciad-mcp-gpu:live` as container `luciad-mcp` on `127.0.0.1:8766`, restarts with Docker, runs read-only
with no added capabilities and a noexec `/tmp`. The index comes from the external volume `luciad-mcp-index`, filled by `sync-index.sh`.

- All native libraries are unpacked at build time, so nothing runs from `/tmp`. ONNX Runtime still creates an
  empty folder there, so `/tmp` must be writable.
- Publish the container port on the same port number: requests must name `127.0.0.1:<port>` or
  `localhost:<port>` as host, whatever `bindAddress` is.
- A published port needs a Docker network, so the container could reach the network. The server makes no network
  calls. For a check with no network at all, use `--network none` and run the client in the same network namespace
  (`--network container:<name>`), as in the verification note.
- Publish and activate builds from the host with the CLI on the mounted index root; the container picks up a new
  `active.json` within two seconds.

## OpenShift

- **GPU Operator.** A cluster admin installs the Node Feature Discovery Operator and the NVIDIA GPU Operator. These
  provide the driver, the container toolkit and the device plugin on GPU nodes. The driver must support CUDA 12.8
  (R570 or newer). The image's `NVIDIA_REQUIRE_CUDA` lists the older branches it also accepts through the CUDA
  compatibility package.
- **GPU request.** The pod asks for one GPU, and the scheduler places it on a GPU node:

  ```yaml
  resources:
    limits:
      nvidia.com/gpu: 1
      memory: 3Gi        # heap 2 GB (-Xmx2g in JAVA_OPTS) plus native memory; 1.7 GB was used in the check
  ```

  Add a toleration if the GPU nodes are tainted. The reranker used about 1.3 GB of GPU memory, so a time-sliced or
  MIG share of a larger GPU is enough.
- **Restricted SCC.** The image runs as a non-root user, and its files belong to group 0 and are group-readable. This
  works with the arbitrary UID that `restricted-v2` assigns. Set `readOnlyRootFilesystem: true` and mount an
  `emptyDir` at `/tmp`. Mount the index and models read-only, for example from a PVC.
- **No egress.** Add a NetworkPolicy that denies egress from the pod. The server makes no network calls.
- **Probes.** `GET /health` on the server port answers 200 while a validated build is served and 503 when not; it
  has no host check. Startup validates the bundle for about a minute, so give the startup probe enough time:

  ```yaml
  startupProbe:   { httpGet: { path: /health, port: 8766 }, periodSeconds: 10, failureThreshold: 30 }
  livenessProbe:  { httpGet: { path: /health, port: 8766 }, periodSeconds: 20 }
  readinessProbe: { httpGet: { path: /health, port: 8766 }, periodSeconds: 10 }
  ```

  The image has no curl, so it has no Docker `HEALTHCHECK`; `docker logs luciad-mcp` shows one line per tool call
  and per refused request.
- **Listening address (open).** `bindAddress: "0.0.0.0"` lets a Service reach the pod. The server still accepts only
  the host names `127.0.0.1:<port>` and `localhost:<port>` (property `luciad.allowed-hosts`, set by
  `McpApplication`), so requests through a Service or Route are refused until allowed host names become an
  operator setting, or a sidecar proxy in the pod rewrites them. Authentication and TLS are
  still deferred.
- **Licence.** The base image, and so this image, is under the NVIDIA Deep Learning Container License. The image
  has a copy at `/NGC-DL-CONTAINER-LICENSE`. Review it before you push the image to an internal registry or
  give it to others. ONNX Runtime is MIT-licensed. The model `cross-encoder/ms-marco-MiniLM-L6-v2` is
  Apache-2.0 and is mounted, not built in.
