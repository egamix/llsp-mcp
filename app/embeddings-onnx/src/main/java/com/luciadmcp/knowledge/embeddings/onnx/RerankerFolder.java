package com.luciadmcp.knowledge.embeddings.onnx;

import com.luciadmcp.knowledge.domain.ContentHashes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** The prepared cross-encoder files ({@code tools/rerank-model}) and their identity. */
public record RerankerFolder(Path root, String modelHash) {
    static final String TOKENIZER = "tokenizer.json", GRAPH = "onnx/model.onnx";
    /** Tokens per (query, passage) pair, special tokens included; the passage is cut to fit. */
    static final int MAX_TOKENS = 512;
    private static final List<String> FILES = List.of(GRAPH, TOKENIZER);

    /** The first required model file the folder lacks. Reads no contents. */
    public static Optional<String> missing(Path root) {
        return FILES.stream().filter(name -> !Files.isRegularFile(root.resolve(name))).findFirst();
    }

    public static RerankerFolder open(Path root) {
        missing(root).ifPresent(name -> { throw new IllegalStateException("RERANK_MODEL_UNAVAILABLE: missing " + name + " in " + root); });
        return new RerankerFolder(root, ContentHashes.digest("rerank-model-files/1", List.of(
                ModelFolder.sha256(root.resolve(GRAPH), "RERANK_MODEL_UNAVAILABLE"),
                ModelFolder.sha256(root.resolve(TOKENIZER), "RERANK_MODEL_UNAVAILABLE"),
                "pair=query,passage;truncate=passage;max-tokens=" + MAX_TOKENS + ";output=logit")));
    }
}
