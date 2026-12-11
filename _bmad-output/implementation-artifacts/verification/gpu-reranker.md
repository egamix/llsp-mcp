# Reranker on the GPU vs the CPU, in a container (2026-12-11)

Question: does `rerankDevice: gpu` give the same results as the CPU at the chosen setup (fp32, 256 tokens), and how
much time does it save per query? Follows the [4.8 server check](4-8-reranker.md), with the same method and inputs.

## Setup

- Runtime: `402729c` plus the five 4.8 code commits (`e7c67f9`, as in the 4.8 check), plus this branch's code
  (`c19027a`, `496f0f7`), built with `-PonnxGpu=true` (ONNX Runtime 1.29.0 GPU build). Master's keyword index
  format cannot read build `b-9ad17ae0…`, so master itself could not serve it.
- Image: [deploy/gpu/Dockerfile](../../../deploy/gpu/Dockerfile) on `nvidia/cuda:12.8.1-cudnn-runtime-ubuntu24.04`
  (CUDA 12.8.1, cuBLAS 12.8.4, cuDNN 9.8.0), OpenJDK 21. cuBLAS loads from `/usr/local/cuda/targets/x86_64-linux/lib`
  (the image's loader cache and `LD_LIBRARY_PATH=/usr/local/cuda/lib64`), cuDNN from `/lib/x86_64-linux-gnu`.
  Image size 10.1 GB.
- Every container: `--read-only`, `--cap-drop ALL`, `--security-opt no-new-privileges`, user 10001,
  `--tmpfs /tmp:rw,noexec,nosuid`, and `--network none`: loopback only, no egress. The off server owned the network
  namespace; the on server and the check client (`python3` on the same base image) joined it, because the server
  binds `127.0.0.1`. Index (build `b-9ad17ae0…` and `active.json`, copied to a Docker volume), embedding model and
  reranker model (`D:/tmp/rerankers/minilm-l6-onnx`) were mounted read-only.
- Off on 8778 (no `rerankModel`); on 8777 with `rerankMaxTokens: 256` and `rerankDevice: cpu`, then `gpu`, one
  after the other. The GPU run used `--gpus all` (RTX 3080 Ti Laptop, 16 GB, driver 596.71, Docker Desktop on
  WSL 2 with 20 logical cores).
- Script: `rerank_trial.py servers --rounds 3 --concurrent 4` with the 20 tasks, 16 idea questions (package
  `3f360586…`) and 130 exact names. Raw output in `D:/tmp/gpu-check/servers-{cpu,gpu,gpu-tf32}.json` (not committed).
- The live server (8766), its config, `active.json` and builds were not touched.

## Results

| Setup | Model hash | Better / same / worse | Tasks with hit / hits / first | Ideas found / first | Exact first | On: median / max | Added: median / max | 4 clients: p50 / max | Fell back |
|---|---|---|---|---|---|---|---|---|---|
| CPU fp32/256 | `a90e963a…` | 10 / 10 / 0 | 18 / 37 / 12 | 10 / 7 | 130 / 130 | 793 / 856 ms | 692 / 750 ms | 1,825 / 2,057 ms | 0 of 144 |
| GPU fp32/256 | `277b60e9…` | 10 / 10 / 0 | 18 / 37 / 12 | 10 / 7 | 130 / 130 | 169 / 209 ms | 91 / 132 ms | 248 / 357 ms | 0 of 144 |
| GPU with TF32 (first run) | `3f570d67…` | 10 / 10 / 0 | 18 / 37 / 12 | 10 / 7 | 130 / 130 | 174 / 203 ms | 93 / 124 ms | 194 / 331 ms | 0 of 144 |

Off was 77 to 91 ms median, 99 to 115 ms max, across the runs. No idea was lost in any run.

- **Ranks.** On the GPU (TF32 off) the top 10 is the same as on the CPU for all 36 queries. The container CPU run
  also has the same top 10 as the native Windows 4.8 fp32/256 run for all 36 queries.
- **Time.** The GPU adds 91 ms median per query instead of 692 ms, about 7.5 times less. With 4 clients at once,
  p50 drops from 1.8 s to 0.25 s, and every request returned the reranked order.
- **TF32.** The first GPU run used ONNX Runtime's default, TF32 matrix products on this Ampere GPU. Scores then moved
  by up to 0.0024 with the batch, and two tasks swapped ranks 9 and 10 against the CPU (T02, T06; no relevant hit
  moved). `496f0f7` turns TF32 off. That costs no measurable time, and GPU scores are within 4.3e-6 of the CPU.
- **Hash.** The CPU hash is unchanged from 4.8 (`a90e963a…`). On the GPU the hash adds the device, so continuation
  tokens do not cross devices. The startup log ends `(256 tokens per pair, on gpu)`.
- **Memory.** The GPU server used about 1.3 GB of GPU memory and 1.7 GB of container memory (heap limit 2 GB).

## Tests and failure behaviour

- `OnnxRerankerTest` in the GPU container (GPU build, `LUCIAD_RERANK_GPU=true`): the CPU checks and the GPU check
  pass. On the GPU a pair's score in a batch matches its score alone within 2.6e-6, and the GPU-vs-CPU difference
  is 4.3e-6.
- Same image without `--gpus` and `rerankDevice: gpu`: `serve` stops with `RERANKER_UNAVAILABLE:
  RERANK_DEVICE_UNAVAILABLE: CUDA did not load: … libcuda.so.1: cannot open shared object file`. With
  `lexicalFallback: true` it logs the same reason and serves without reranking. It never moves to the CPU on its own.
- CPU build (default): `rerankDevice: gpu` fails with `RERANK_DEVICE_UNAVAILABLE: this ONNX Runtime build has no
  CUDA provider` (unit tests in `HybridBuildTest` and `OnnxRerankerTest`).

## Notes

- **`/tmp` must be writable.** The image unpacks all native libraries at build time (ONNX Runtime, tokenizer,
  SQLite, JNA), so nothing runs from `/tmp` and it can be `noexec`. ONNX Runtime still creates an empty folder there.
- Docker Desktop's WSL 2 VM is not the target host. The CPU times here are a little slower than native Windows
  (added 692 vs 617 ms median).

## Query embedding on the GPU (not built)

Question: is it worth moving the query embedding (EmbeddingGemma, the 8-bit `model_quantized.onnx`) to the GPU too?
A test harness timed `OnnxEmbedder.embed` on the 36 check queries (4 threads, as in the server; median of 7 rounds
per query after a warm-up). For the GPU it swapped in a CUDA session on the same file (TF32 off). No product code
changed. Harness and queries are in `D:/tmp/gpu-check/embed-timing`.

| Where | Per query: median / p90 / max | 4 clients: p50 / max |
|---|---|---|
| Windows, CPU | 25.2 / 33.3 / 39.7 ms | 46.8 / 77.9 ms |
| Container, CPU | 19.2 / 24.9 / 29.1 ms | 42.3 / 77.8 ms |
| Container, GPU | 11.6 / 12.7 / 13.5 ms | 32.5 / 96.8 ms |

- Embedding is about 20 to 25 ms of the 77 to 91 ms a search takes without reranking.
- The GPU saves about 8 ms per query. With 4 clients the p50 drops by 10 ms, but the worst case is slower.
- GPU vectors differ slightly from the CPU vectors (cosine 0.99994). The index was embedded on the CPU.
- Not worth doing now: the saving is small next to the reranker's 600 ms.

## Conclusion

GPU scoring gives the CPU's ranking at about 0.09 s instead of 0.69 s per query, and handles 4 clients at once
without falling back. It is ready to use where a GPU is available; the live config is unchanged.
