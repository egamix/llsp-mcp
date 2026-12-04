package com.luciadmcp.knowledge.cli.embed;

import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import com.luciadmcp.knowledge.mcp.Wire;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/** Records in a build's staging area which saved vectors {@code ingest} must use. */
public final class EmbeddingSelection {
    private static final String FILE = "embedding.json";

    private EmbeddingSelection() { }

    public static void write(Path stagingDir, EmbeddingFingerprint fingerprint) {
        try {
            Path temporary = Files.createTempFile(stagingDir, "embedding-", ".tmp");
            try {
                Files.write(temporary, Wire.bytes(fingerprint));
                Files.move(temporary, stagingDir.resolve(FILE), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temporary); }
        } catch (IOException e) { throw new UncheckedIOException("EMBEDDING_SELECTION_WRITE_FAILED", e); }
    }

    /** Empty when {@code embed} has not finished for this build. Invalid content is an error. */
    public static Optional<EmbeddingFingerprint> read(Path stagingDir) {
        Path file = stagingDir.resolve(FILE);
        if (!Files.isRegularFile(file)) return Optional.empty();
        try { return Optional.of(Wire.JSON.readValue(Files.readAllBytes(file), EmbeddingFingerprint.class)); }
        catch (IOException e) { throw new IllegalStateException("EMBEDDING_SELECTION_INVALID", e); }
    }
}
