# Reranker model folder

The server can rescore the top 30 hybrid hits with the cross-encoder `cross-encoder/ms-marco-MiniLM-L6-v2`
(Work Item 4.8). It is off unless `rerankModel` in `application.yaml` names a folder with `tokenizer.json` and
exactly one of the two model files (both present stops startup):

| File | Bytes | SHA-256 |
|---|---|---|
| `onnx/model.onnx` (fp32) | 91,011,230 | `5d3e70fd0c9ff14b9b5169a51e957b7a9c74897afd0a35ce4bd318150c1d4d4a` |
| `onnx/model_quint8_avx2.onnx` (int8, needs AVX2) | 23,200,716 | `c80a8b34256ea453093d612e3ac48d3d965a0c0a48c7906709af8b8e28461bf9` |
| `tokenizer.json` | 711,396 | `d241a60d5e8f04cc1b2b3e9ef7a4921b27bf526d9f6050ab90f9267a1f9e5c66` |

All come from the model repository at commit `233902d25c440f23af6f7d6e94d2946bac0bee0a`. Use no other ONNX file of
that repository. The int8 file quantizes activations per batch, so a passage's score moves slightly (up to about 0.5)
with the other passages in its batch; the same search always gives the same scores.

## Download

```sh
MODEL=D:/models/ms-marco-MiniLM-L6-v2
BASE=https://huggingface.co/cross-encoder/ms-marco-MiniLM-L6-v2/resolve/233902d25c440f23af6f7d6e94d2946bac0bee0a
mkdir -p "$MODEL/onnx"
curl -fL -o "$MODEL/onnx/model.onnx" "$BASE/onnx/model.onnx"      # or model_quint8_avx2.onnx, not both
curl -fL -o "$MODEL/tokenizer.json" "$BASE/tokenizer.json"
sha256sum "$MODEL"/onnx/*.onnx "$MODEL/tokenizer.json"
```

Compare both checksums with the table before use. Use the fp32 file: it is the checked setup (fp32, 256 tokens; see
`_bmad-output/implementation-artifacts/verification/4-8-reranker.md`). The int8 file made two tasks worse at 256 tokens.

## Configure

```yaml
rerankModel: D:/models/ms-marco-MiniLM-L6-v2
rerankMaxTokens: 256    # tokens per (query, passage) pair, 128 to 512; the passage is cut to fit. Default 256.
rerankDevice: cpu       # cpu (default) or gpu; gpu needs the GPU build, see deploy/gpu/README.md
```

A relative path is resolved from the folder of `application.yaml`. At startup the server logs
`Reranking the top hybrid hits with model <hash> from <folder> (<n> tokens per pair, on <device>)`. The hash covers the
model file, the tokenizer, the token limit and, on the GPU, the device, so continuation tokens never cross setups. A missing or unloadable model stops `serve` and names
the file, unless `lexicalFallback: true`; then the server logs the problem and serves hybrid search without
reranking. The server runs the model in-process with ONNX Runtime and makes no network calls.

To run the real-model tests: `LUCIAD_RERANK_MODEL=<fp32 folder> LUCIAD_RERANK_MODEL_INT8=<int8 folder>
app/gradlew -p app :embeddings-onnx:test` (each variable is optional). Add `LUCIAD_RERANK_GPU=true` and
`-PonnxGpu=true` to also check the GPU against the CPU; that needs CUDA 12 and cuDNN 9 on the machine.
