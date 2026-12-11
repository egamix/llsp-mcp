package com.luciadmcp.knowledge.embeddings.onnx;

import com.luciadmcp.knowledge.domain.ContentHashes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The prepared cross-encoder files ({@code tools/rerank-model}), the token limit per pair and their identity. The folder
 * holds exactly one model file: the fp32 graph or the int8 one.
 */
public record RerankerFolder(Path root, String graph, int maxTokens, String modelHash) {
    static final String TOKENIZER = "tokenizer.json";
    static final List<String> GRAPHS = List.of("onnx/model.onnx", "onnx/model_quint8_avx2.onnx");
    /** Tokens per (query, passage) pair, special tokens included; the passage is cut to fit. */
    public static final int MIN_TOKENS = 128, MAX_TOKENS = 512;

    public static RerankerFolder open(Path root) { return open(root, MAX_TOKENS); }

    public static RerankerFolder open(Path root, int maxTokens) {
        if (maxTokens < MIN_TOKENS || maxTokens > MAX_TOKENS)
            throw new IllegalArgumentException("RERANK_MODEL_UNAVAILABLE: token limit " + maxTokens + " outside " + MIN_TOKENS + "-" + MAX_TOKENS);
        var graphs = GRAPHS.stream().filter(name -> Files.isRegularFile(root.resolve(name))).toList();
        if (graphs.size() > 1)
            throw new IllegalStateException("RERANK_MODEL_UNAVAILABLE: both " + String.join(" and ", graphs) + " in " + root + "; keep one");
        if (graphs.isEmpty())
            throw new IllegalStateException("RERANK_MODEL_UNAVAILABLE: missing " + String.join(" or ", GRAPHS) + " in " + root);
        if (!Files.isRegularFile(root.resolve(TOKENIZER)))
            throw new IllegalStateException("RERANK_MODEL_UNAVAILABLE: missing " + TOKENIZER + " in " + root);
        String graph = graphs.getFirst();
        return new RerankerFolder(root, graph, maxTokens, ContentHashes.digest("rerank-model-files/2", List.of(graph,
                ModelFolder.sha256(root.resolve(graph), "RERANK_MODEL_UNAVAILABLE"),
                ModelFolder.sha256(root.resolve(TOKENIZER), "RERANK_MODEL_UNAVAILABLE"),
                "pair=query,passage;truncate=passage;max-tokens=" + maxTokens + ";output=logit")));
    }
}
