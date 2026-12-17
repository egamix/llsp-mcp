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

    private static EmbeddingFingerprint otherRecipe(String version, String recipe) {
        var model = new Model("a".repeat(64), "b".repeat(64), recipe, 3);
        return new EmbeddingFingerprint(model, new Producer(EmbeddingFingerprint.Runtime.OLLAMA, "m", "c".repeat(64), version, "d".repeat(64)), 0.9995);
    }

    @Test void aChangedTextRecipeStartsFromTheVectorsOfTheSameProducer() {
        try (var cache = VectorCache.writer(out, fingerprint("1"))) { cache.append(KEYS, VECTORS); }
        var changed = otherRecipe("1", "recipe;parent-text/1");
        assertNotEquals(fingerprint("1").textDigest(), changed.textDigest());
        assertFalse(VectorCache.exists(out, changed));
        assertTrue(VectorCache.seedFromSameProducer(out, changed));
        try (var cache = VectorCache.writer(out, changed)) {
            assertEquals(2, cache.size());
            assertArrayEquals(VECTORS.get(0), cache.get(KEYS.get(0)));
            cache.append(List.of(VectorCache.key("three")), List.of(new float[] {0, 1, 0}));
        }
        // The first folder is not touched, and a second seed does nothing.
        try (var cache = VectorCache.reader(out, fingerprint("1"))) { assertEquals(2, cache.size()); }
        assertFalse(VectorCache.seedFromSameProducer(out, changed));
    }

    @Test void vectorsOfAnotherPatchVersionAreCopiedUnderTheNewVersion() throws Exception {
        try (var cache = VectorCache.writer(out, fingerprint("0.40.21"))) { cache.append(KEYS, VECTORS); }
        var newer = otherRecipe("0.40.22", "recipe;parent-text/1");
        assertTrue(VectorCache.seedFromSameProducer(out, newer));
        try (var cache = VectorCache.writer(out, newer)) { assertEquals(2, cache.size()); assertArrayEquals(VECTORS.get(1), cache.get(KEYS.get(1))); }
        var identity = Files.readString(VectorCache.file(out, newer).resolveSibling("identity.json"));
        assertTrue(identity.contains("0.40.22") && !identity.contains("0.40.21"), identity);
    }

    @Test void theExactVersionIsPreferredOverAnotherPatchVersion() {
        try (var cache = VectorCache.writer(out, fingerprint("0.40.20"))) { cache.append(KEYS.subList(0, 1), VECTORS.subList(0, 1)); }
        try (var cache = VectorCache.writer(out, fingerprint("0.40.22"))) { cache.append(KEYS, VECTORS); }
        var changed = otherRecipe("0.40.22", "recipe;parent-text/1");
        assertTrue(VectorCache.seedFromSameProducer(out, changed));
        try (var cache = VectorCache.reader(out, changed)) { assertEquals(2, cache.size()); }
    }

    @Test void vectorsOfAnotherMinorOrMajorVersionAreNotCopied() {
        try (var cache = VectorCache.writer(out, fingerprint("0.40.21"))) { cache.append(KEYS, VECTORS); }
        assertFalse(VectorCache.seedFromSameProducer(out, otherRecipe("0.41.0", "recipe;parent-text/1")));
        assertFalse(VectorCache.seedFromSameProducer(out, otherRecipe("1.40.21", "recipe;parent-text/1")));
    }

    @Test void sameReleaseComparesAllButTheLastNumber() {
        assertTrue(VectorCache.sameRelease("0.40.21", "0.40.22"));
        assertTrue(VectorCache.sameRelease("v1", "v1"));
        assertFalse(VectorCache.sameRelease("0.40.21", "0.41.21"));
        assertFalse(VectorCache.sameRelease("1", "2"));
        assertFalse(VectorCache.sameRelease("0.40", "0.41"));
        assertFalse(VectorCache.sameRelease("0.40.21", "0.40.21-rc1"));
        assertFalse(VectorCache.sameRelease("0.40.21", "0.40.21.1"));
    }

    private static EmbeddingFingerprint withPictures(EmbeddingFingerprint text, String version) {
        return text.withPictures(new EmbeddingFingerprint.Pictures(
                new Producer(EmbeddingFingerprint.Runtime.OLLAMA, "vision", "e".repeat(64), version, "d".repeat(64)), 0.9995));
    }

    @Test void pictureVectorsOfAnotherPatchVersionAndRecipeAreCopied() throws Exception {
        var old = withPictures(fingerprint("0.40.21"), "0.40.21");
        try (var cache = VectorCache.picturesWriter(out, old)) { cache.append(KEYS, VECTORS); }
        try (var cache = VectorCache.writer(out, old)) { cache.append(KEYS.subList(0, 1), VECTORS.subList(0, 1)); }
        var newer = withPictures(otherRecipe("0.40.22", "recipe;parent-text/1"), "0.40.22");
        assertNotEquals(old.picturesDigest(), newer.picturesDigest());
        assertTrue(VectorCache.seedPicturesFromSameProducer(out, newer));
        try (var cache = VectorCache.picturesReader(out, newer)) { assertEquals(2, cache.size()); assertArrayEquals(VECTORS.get(0), cache.get(KEYS.get(0))); }
        var identity = Files.readString(VectorCache.picturesFile(out, newer).resolveSibling("identity.json"));
        assertTrue(identity.contains("\"pictures\"") && identity.contains("0.40.22"), identity);
        assertFalse(VectorCache.seedPicturesFromSameProducer(out, newer));
    }

    @Test void textVectorsAreNeverCopiedAsPictureVectors() {
        try (var cache = VectorCache.writer(out, fingerprint("0.40.21"))) { cache.append(KEYS, VECTORS); }
        assertFalse(VectorCache.seedPicturesFromSameProducer(out, withPictures(otherRecipe("0.40.21", "recipe;parent-text/1"), "0.40.21")));
        assertFalse(VectorCache.seedPicturesFromSameProducer(out, withPictures(fingerprint("0.40.22"), "0.41.0")));
    }

    @Test void vectorsOfAnotherProducerVersionAreNotCopied() {
        try (var cache = VectorCache.writer(out, fingerprint("1"))) { cache.append(KEYS, VECTORS); }
        assertFalse(VectorCache.seedFromSameProducer(out, otherRecipe("2", "recipe;parent-text/1")));
        assertFalse(VectorCache.exists(out, otherRecipe("2", "recipe;parent-text/1")));
    }
}
