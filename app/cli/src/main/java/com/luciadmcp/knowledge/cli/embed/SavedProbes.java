package com.luciadmcp.knowledge.cli.embed;

import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import com.luciadmcp.knowledge.mcp.Wire;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.OptionalDouble;
import java.util.TreeMap;

/**
 * Probe results of earlier runs, next to the saved vectors. The probe compares the producer's vectors with the ONNX
 * reference on fixed texts; its result depends only on the reference model and the producer (Ollama model digest and
 * version, probe texts), so the same pair is not probed again. Any change in either is a new key, and the probe runs.
 */
final class SavedProbes {
    private static final String FILE = "probes.json";

    private SavedProbes() { }

    static OptionalDouble find(Path out, String kind, EmbeddingFingerprint.Model reference, EmbeddingFingerprint.Producer producer) {
        var saved = read(out).get(key(kind, reference, producer));
        return saved == null ? OptionalDouble.empty() : OptionalDouble.of(saved);
    }

    /** Saves an accepted result; call only after the fingerprint holding it was built, which checks the cosine. */
    static void save(Path out, String kind, EmbeddingFingerprint.Model reference, EmbeddingFingerprint.Producer producer, double cosine) {
        var all = read(out);
        all.put(key(kind, reference, producer), cosine);
        Path file = out.resolve(".vectors").resolve(FILE);
        try {
            Files.createDirectories(file.getParent());
            Path temporary = Files.createTempFile(file.getParent(), "probes-", ".tmp");
            try {
                Files.write(temporary, Wire.bytes(all));
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temporary); }
        } catch (IOException e) { throw new UncheckedIOException("PROBE_RESULT_WRITE_FAILED", e); }
    }

    private static TreeMap<String, Double> read(Path out) {
        Path file = out.resolve(".vectors").resolve(FILE);
        var all = new TreeMap<String, Double>();
        if (!Files.isRegularFile(file)) return all;
        try {
            for (var entry : Wire.JSON.readTree(file.toFile()).properties())
                if (entry.getValue().isNumber()) all.put(entry.getKey(), entry.getValue().doubleValue());
        } catch (IOException | RuntimeException e) { return new TreeMap<>(); } // unreadable: probe again
        return all;
    }

    private static String key(String kind, EmbeddingFingerprint.Model m, EmbeddingFingerprint.Producer p) {
        return ContentHashes.digest("probe/1", List.of(kind, m.modelDigest(), m.tokenizerDigest(), m.recipe(), Integer.toString(m.dimension()),
                p.runtime().name(), p.name(), p.modelDigest(), p.version(), p.probeDigest()));
    }
}
