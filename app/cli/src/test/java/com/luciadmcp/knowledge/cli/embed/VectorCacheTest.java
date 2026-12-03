package com.luciadmcp.knowledge.cli.embed;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import com.luciadmcp.knowledge.domain.EmbeddingFingerprint.Model;
import com.luciadmcp.knowledge.domain.EmbeddingFingerprint.Producer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VectorCacheTest {
    @TempDir Path out;

    static EmbeddingFingerprint fingerprint(String version) {
        var model = new Model("a".repeat(64), "b".repeat(64), "recipe", 3);
        return new EmbeddingFingerprint(model, new Producer(EmbeddingFingerprint.Runtime.OLLAMA, "m", "c".repeat(64), version, "d".repeat(64)), 0.9995);
    }
    private static final List<String> KEYS = List.of(VectorCache.key("one"), VectorCache.key("two"));
    private static final List<float[]> VECTORS = List.of(new float[] {1, 0, 0}, new float[] {0, 0.6f, 0.8f});

    @Test void vectorsSurviveReopening() {
        try (var cache = VectorCache.writer(out, fingerprint("1"))) { cache.append(KEYS, VECTORS); }
        try (var cache = VectorCache.reader(out, fingerprint("1"))) {
            assertEquals(2, cache.size());
            assertArrayEquals(VECTORS.get(1), cache.get(KEYS.get(1)));
            assertFalse(cache.contains(VectorCache.key("three")));
        }
    }

    @Test void tornTailIsDroppedAndAppendingResumes() throws Exception {
        try (var cache = VectorCache.writer(out, fingerprint("1"))) { cache.append(KEYS, VECTORS); }
        Path file = VectorCache.file(out, fingerprint("1"));
        long whole = Files.size(file);
        Files.write(file, new byte[] {1, 2, 3}, StandardOpenOption.APPEND);
        try (var cache = VectorCache.reader(out, fingerprint("1"))) { assertEquals(2, cache.size()); }
        String third = VectorCache.key("three");
        try (var cache = VectorCache.writer(out, fingerprint("1"))) { cache.append(List.of(third), List.of(new float[] {0, 1, 0})); }
        byte[] bytes = Files.readAllBytes(file);
        assertEquals(whole / 2 * 3, bytes.length);
        try (var cache = VectorCache.reader(out, fingerprint("1"))) {
            assertEquals(3, cache.size());
            assertArrayEquals(new float[] {0, 1, 0}, cache.get(third));
        }
        bytes[bytes.length - 6] ^= 1;
        Files.write(file, bytes);
        try (var cache = VectorCache.reader(out, fingerprint("1"))) { assertEquals(2, cache.size()); assertFalse(cache.contains(third)); }
    }

    @Test void rollbackRemovesOnlyThisRunsVectors() {
        try (var cache = VectorCache.writer(out, fingerprint("1"))) {
            cache.append(KEYS.subList(0, 1), VECTORS.subList(0, 1));
            long mark = cache.mark();
            cache.append(KEYS.subList(1, 2), VECTORS.subList(1, 2));
            cache.rollback(mark);
        }
        try (var cache = VectorCache.reader(out, fingerprint("1"))) { assertEquals(1, cache.size()); assertTrue(cache.contains(KEYS.getFirst())); }
    }

    @Test void eachEmbeddingSpaceHasItsOwnVectors() {
        try (var cache = VectorCache.writer(out, fingerprint("1"))) { cache.append(KEYS, VECTORS); }
        assertThrows(IllegalStateException.class, () -> VectorCache.reader(out, fingerprint("2")));
    }

    @Test void productionBelowTheRequiredCosineIsNotAFingerprint() {
        var valid = fingerprint("1");
        for (double cosine : new double[] {0.99899, -1, Double.NaN})
            assertTrue(assertThrows(IllegalArgumentException.class, () -> new EmbeddingFingerprint(valid.model(), valid.producer(), cosine))
                    .getMessage().startsWith("EMBEDDING_NOT_EQUIVALENT"));
        assertEquals(valid.digest(), new EmbeddingFingerprint(valid.model(), valid.producer(), 1).digest());
        assertNotEquals(valid.digest(), fingerprint("2").digest());
    }
}
