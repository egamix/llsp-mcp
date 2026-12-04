package com.luciadmcp.knowledge.domain;

import java.util.List;
import java.util.Objects;

/**
 * Identifies the embedding space of one build (AD-8). Query and document vectors are comparable only
 * when the query side matches {@link #model} and the document side was made by it or proven equivalent.
 *
 * @param model       model files and text settings the query side must match exactly
 * @param producer    what computed the saved document vectors
 * @param probeCosine lowest cosine between the producer and the in-app model over the fixed probe texts
 */
public record EmbeddingFingerprint(Model model, Producer producer, double probeCosine) {
    /** Minimum cosine for accepting document vectors made by another runtime. */
    public static final double REQUIRED_COSINE = 0.999;

    /** Query-side identity: file hashes, text preparation, prefixes, pooling and dimension. */
    public record Model(String modelDigest, String tokenizerDigest, String recipe, int dimension) {
        public Model {
            hash(modelDigest); hash(tokenizerDigest);
            if (recipe == null || recipe.isBlank() || dimension < 1 || dimension > 1024)
                throw new IllegalArgumentException("invalid embedding model settings");
        }
        public String digest() {
            return ContentHashes.digest("embedding-model/1",
                    List.of(modelDigest, tokenizerDigest, recipe, Integer.toString(dimension)));
        }
    }

    public enum Runtime { ONNX, OLLAMA }

    /** Document-side identity. {@code probeDigest} identifies the probe texts used for the comparison. */
    public record Producer(Runtime runtime, String name, String modelDigest, String version, String probeDigest) {
        public Producer {
            Objects.requireNonNull(runtime); hash(modelDigest); hash(probeDigest);
            if (name == null || name.isBlank() || version == null || version.isBlank())
                throw new IllegalArgumentException("embedding producer required");
        }
    }

    public EmbeddingFingerprint {
        Objects.requireNonNull(model); Objects.requireNonNull(producer);
        if (!(probeCosine >= REQUIRED_COSINE && probeCosine <= 1.0001))
            throw new IllegalArgumentException("EMBEDDING_NOT_EQUIVALENT: probe cosine below " + REQUIRED_COSINE);
        if (producer.runtime() == Runtime.ONNX && !producer.modelDigest().equals(model.modelDigest()))
            throw new IllegalArgumentException("in-app producer must use the fingerprinted model");
    }

    /** Full identity. The measured cosine is evidence, not identity, so a repeated run matches. */
    public String digest() {
        return ContentHashes.digest("embedding/1", List.of(model.digest(), producer.runtime().name(), producer.name(),
                producer.modelDigest(), producer.version(), producer.probeDigest()));
    }

    private static void hash(String value) {
        if (value == null || !value.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("invalid embedding digest");
    }
}
