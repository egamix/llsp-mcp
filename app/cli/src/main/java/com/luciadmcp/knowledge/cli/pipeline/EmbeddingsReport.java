package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.cli.embed.SavedVectors;
import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import com.luciadmcp.knowledge.domain.EmbeddingPassage;
import com.luciadmcp.knowledge.mcp.Wire;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Optional;

/** The ingestion report's {@code embeddings} section, kept in staging so a resumed run reports it too. */
record EmbeddingsReport(String fingerprint, String runtime, String model, String version, double probeCosine,
        long recordsEmbedded, Map<String, Long> recordsSkipped, long passages) {
    private static final String FILE = "embeddings-report.json";

    static EmbeddingsReport of(EmbeddingFingerprint fingerprint, SavedVectors.Coverage coverage) {
        var producer = fingerprint.producer();
        return new EmbeddingsReport(fingerprint.digest(), producer.runtime().name(), producer.name(), producer.version(), fingerprint.probeCosine(),
                coverage.embedded(), new java.util.TreeMap<>(Map.of(
                        "signatureOnly", coverage.skipped().get(EmbeddingPassage.Skip.SIGNATURE_ONLY),
                        "navigation", coverage.skipped().get(EmbeddingPassage.Skip.NAVIGATION),
                        "empty", coverage.skipped().get(EmbeddingPassage.Skip.EMPTY))),
                coverage.passages());
    }

    void write(BuildContext context) {
        try {
            Path temporary = Files.createTempFile(context.stagingDir(), "embeddings-", ".tmp");
            try {
                Files.write(temporary, Wire.bytes(this));
                Files.move(temporary, context.stagingDir().resolve(FILE), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temporary); }
        } catch (IOException e) { throw new UncheckedIOException("EMBEDDINGS_REPORT_WRITE_FAILED", e); }
    }

    static Optional<String> restore(Path stagingDir) {
        Path file = stagingDir.resolve(FILE);
        try {
            if (!Files.isRegularFile(file)) return Optional.empty();
            String json = Files.readString(file, StandardCharsets.UTF_8);
            Wire.JSON.readValue(json, EmbeddingsReport.class);
            return Optional.of(json);
        } catch (IOException | RuntimeException e) { return Optional.empty(); }
    }
}
