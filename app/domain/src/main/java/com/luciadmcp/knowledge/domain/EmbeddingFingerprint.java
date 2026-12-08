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
 * @param pictures    what computed the saved picture vectors, or null for a build without picture vectors
 */
public record EmbeddingFingerprint(Model model, Producer producer, double probeCosine, Pictures pictures) {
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

    /**
     * Picture vectors (Story 4.7) from a multimodal model whose text vectors match the in-app model on the
     * same probe texts, so pictures and text share one space. Text vectors stay keyed by {@link #textDigest}.
     */
    public record Pictures(Producer producer, double probeCosine) {
        public Pictures {
            Objects.requireNonNull(producer);
            if (!(probeCosine >= REQUIRED_COSINE && probeCosine <= 1.0001))
                throw new IllegalArgumentException("EMBEDDING_NOT_EQUIVALENT: picture model probe cosine below " + REQUIRED_COSINE);
        }
    }

    public EmbeddingFingerprint(Model model, Producer producer, double probeCosine) { this(model, producer, probeCosine, null); }

    public EmbeddingFingerprint {
        Objects.requireNonNull(model); Objects.requireNonNull(producer);
        if (!(probeCosine >= REQUIRED_COSINE && probeCosine <= 1.0001))
            throw new IllegalArgumentException("EMBEDDING_NOT_EQUIVALENT: probe cosine below " + REQUIRED_COSINE);
        if (producer.runtime() == Runtime.ONNX && !producer.modelDigest().equals(model.modelDigest()))
            throw new IllegalArgumentException("in-app producer must use the fingerprinted model");
    }

    /** The same space with picture vectors from {@code value}. */
    public EmbeddingFingerprint withPictures(Pictures value) { return new EmbeddingFingerprint(model, producer, probeCosine, value); }

    /**
     * Full identity, which the vector index and manifest are bound to. The measured cosine is evidence, not
     * identity, so a repeated run matches. Without pictures it is {@link #textDigest}, as before Story 4.7.
     */
    public String digest() {
        if (pictures == null) return textDigest();
        return ContentHashes.digest("embedding/2", List.of(textDigest(), picturesDigest()));
    }

    /** Identity of the text vectors: the model and their producer. Saved text vectors are keyed by it. */
    public String textDigest() {
        return ContentHashes.digest("embedding/1", List.of(model.digest(), producer.runtime().name(), producer.name(),
                producer.modelDigest(), producer.version(), producer.probeDigest()));
    }

    /** Identity of the picture vectors: the model and the picture producer. Saved picture vectors are keyed by it. */
    public String picturesDigest() {
        if (pictures == null) throw new IllegalStateException("no picture vectors");
        var p = pictures.producer();
        return ContentHashes.digest("embedding-pictures/1", List.of(model.digest(), p.runtime().name(), p.name(),
                p.modelDigest(), p.version(), p.probeDigest()));
    }

    private static void hash(String value) {
        if (value == null || !value.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("invalid embedding digest");
    }
}
