package com.luciadmcp.knowledge.embeddings.onnx;

import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/** The prepared model files ({@code tools/embedding-model}) and their fingerprint. */
public record ModelFolder(Path root, EmbeddingFingerprint.Model model) {
    static final String TOKENIZER = "tokenizer.json", GRAPH = "onnx/model_quantized.onnx", WEIGHTS = "onnx/model_quantized.onnx_data";
    static final int DIMENSION = 768, MAX_TOKENS = 8192;
    private static final List<String> FILES = List.of(TOKENIZER, GRAPH, WEIGHTS);

    /** Empty when the folder holds no model file. A partial model is an error, never ignored. */
    public static Optional<ModelFolder> find(Path root) {
        long present = FILES.stream().filter(name -> Files.isRegularFile(root.resolve(name))).count();
        return present == 0 ? Optional.empty() : Optional.of(open(root));
    }

    /** The first required model file the folder lacks. Reads no contents. */
    public static Optional<String> missing(Path root) {
        return FILES.stream().filter(name -> !Files.isRegularFile(root.resolve(name))).findFirst();
    }

    public static ModelFolder open(Path root) {
        missing(root).ifPresent(name -> { throw new IllegalStateException("EMBEDDING_MODEL_UNAVAILABLE: missing " + name + " in " + root); });
        String model = ContentHashes.digest("embedding-model-files/1", List.of(hash(root.resolve(GRAPH)), hash(root.resolve(WEIGHTS))));
        return new ModelFolder(root, new EmbeddingFingerprint.Model(model, hash(root.resolve(TOKENIZER)),
                EmbeddingText.RECIPE + ";pooling=mean;normalize=l2;max-tokens=" + MAX_TOKENS, DIMENSION));
    }

    private static String hash(Path file) { return sha256(file, "EMBEDDING_MODEL_UNAVAILABLE"); }

    /** SHA-256 of a model file; {@code failure} names the error code when it cannot be read. */
    static String sha256(Path file, String failure) {
        try (var in = Files.newInputStream(file)) {
            var digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[1 << 20];
            for (int n; (n = in.read(buffer)) != -1; ) digest.update(buffer, 0, n);
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException e) {
            throw new IllegalStateException(failure + ": cannot read " + file.getFileName(), e);
        } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
}
