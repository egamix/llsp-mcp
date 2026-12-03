package com.luciadmcp.knowledge.cli.embed;

import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import com.luciadmcp.knowledge.embeddings.onnx.EmbeddingProbe;
import com.luciadmcp.knowledge.embeddings.onnx.OnnxEmbedder;
import java.util.List;

/** The in-app model, one thread per text: faster on a CPU than multi-threaded batches. */
record LocalEmbedder(OnnxEmbedder embedder, int workers) implements PassageEmbedder {
    @Override public EmbeddingFingerprint.Producer producer() {
        return new EmbeddingFingerprint.Producer(EmbeddingFingerprint.Runtime.ONNX, "in-app",
                embedder.model().modelDigest(), OnnxEmbedder.runtimeVersion(), EmbeddingProbe.DIGEST);
    }
    @Override public List<float[]> embed(List<String> inputs) { return inputs.stream().map(embedder::embedInput).toList(); }
    @Override public void verifyUnchanged() { }
    @Override public int batch() { return 8; }
    @Override public void close() { }
}
