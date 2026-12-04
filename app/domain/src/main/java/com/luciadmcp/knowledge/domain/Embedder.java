package com.luciadmcp.knowledge.domain;

/**
 * Domain port for text embedding (AD-1, AD-21).
 *
 * <p>The {@code embeddings.onnx} module provides the sole implementation. Per AD-21 the
 * embedder accepts raw text plus a {@link Role} (query vs. passage) and returns a dense
 * vector; all preprocessing (normalization, role prefixing, pooling) lives behind this
 * interface. Implementations are safe for concurrent use.
 */
public interface Embedder extends AutoCloseable {

    /** Model files and settings this embedder uses; must match the build's fingerprint (AD-8). */
    EmbeddingFingerprint.Model model();

    /**
     * Embeds the given text under the given role.
     *
     * @param text the raw text to embed
     * @param role whether {@code text} is a query or a passage (AD-21)
     * @return the L2-normalized embedding vector
     */
    float[] embed(String text, Role role);

    /**
     * The role of the text being embedded (AD-21). Asymmetric models embed queries and
     * passages differently, so the role is part of the port contract.
     */
    enum Role {
        QUERY,
        PASSAGE
    }

    @Override void close();
}
