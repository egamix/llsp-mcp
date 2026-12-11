# Reranker model folder

The server can rescore the top 30 hybrid hits with the cross-encoder `cross-encoder/ms-marco-MiniLM-L6-v2`
(Work Item 4.8). It is off unless `rerankModel` in `application.yaml` names a folder with these two files:

| File | Bytes | SHA-256 |
|---|---|---|
| `onnx/model.onnx` (fp32) | 91,011,230 | `5d3e70fd0c9ff14b9b5169a51e957b7a9c74897afd0a35ce4bd318150c1d4d4a` |
| `tokenizer.json` | 711,396 | `d241a60d5e8f04cc1b2b3e9ef7a4921b27bf526d9f6050ab90f9267a1f9e5c66` |

Both come from the model repository at commit `233902d25c440f23af6f7d6e94d2946bac0bee0a`. Use no other file of
that repository: the quantized and optimized ONNX variants give other scores.

## Download

```sh
MODEL=D:/models/ms-marco-MiniLM-L6-v2
BASE=https://huggingface.co/cross-encoder/ms-marco-MiniLM-L6-v2/resolve/233902d25c440f23af6f7d6e94d2946bac0bee0a
mkdir -p "$MODEL/onnx"
curl -fL -o "$MODEL/onnx/model.onnx" "$BASE/onnx/model.onnx"
curl -fL -o "$MODEL/tokenizer.json" "$BASE/tokenizer.json"
sha256sum "$MODEL/onnx/model.onnx" "$MODEL/tokenizer.json"
```

Compare both checksums with the table before use.

## Configure

```yaml
rerankModel: D:/models/ms-marco-MiniLM-L6-v2
```

A relative path is resolved from the folder of `application.yaml`. At startup the server logs
`Reranking the top hybrid hits with model <hash> from <folder>`. A missing or unloadable model stops `serve` and names
the file, unless `lexicalFallback: true`; then the server logs the problem and serves hybrid search without
reranking. The server runs the model in-process with ONNX Runtime and makes no network calls.

To run the real-model test: `LUCIAD_RERANK_MODEL=<folder> app/gradlew -p app :embeddings-onnx:test`.
