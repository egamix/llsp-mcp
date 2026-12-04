package com.luciadmcp.knowledge.cli.embed;

import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import java.util.List;

/** Computes document vectors for the {@code embed} command. Never used by {@code ingest} or {@code serve}. */
public interface PassageEmbedder extends AutoCloseable {
    /** What computes the vectors. */
    EmbeddingFingerprint.Producer producer();
    /** Unit vectors for exact model inputs, in order. Safe for concurrent use. */
    List<float[]> embed(List<String> inputs);
    /** Fails when the model or runtime is no longer the one {@link #producer} described. */
    void verifyUnchanged();
    int workers();
    int batch();
    @Override void close();
}
