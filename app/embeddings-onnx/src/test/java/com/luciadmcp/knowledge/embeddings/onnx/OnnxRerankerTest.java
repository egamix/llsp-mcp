package com.luciadmcp.knowledge.embeddings.onnx;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Real-model check. Set LUCIAD_RERANK_MODEL to the folder made as described in tools/rerank-model. */
@EnabledIfEnvironmentVariable(named = "LUCIAD_RERANK_MODEL", matches = ".+")
class OnnxRerankerTest {
    @Test void scoresRelatedTextAboveUnrelatedTextInAnyBatch() throws Exception {
        Path folder = Path.of(System.getenv("LUCIAD_RERANK_MODEL"));
        assertTrue(Files.isDirectory(folder));
        var opened = RerankerFolder.open(folder);
        assertEquals(opened, RerankerFolder.open(folder), "the model identity is stable");
        try (var reranker = new OnnxReranker(opened, 4)) {
            String related = EmbeddingText.document("Labeling", "Adding labels to domain objects on the map, with label placement and styling.");
            String unrelated = EmbeddingText.document("TLcdDataModel", "Returns the data model of this layer.");
            String longText = EmbeddingText.document("Long", "Labels for data. " + "word ".repeat(3000));
            float[] scores = reranker.score("labelling data", List.of(related, unrelated, longText));
            assertEquals(3, scores.length);
            assertTrue(scores[0] > scores[1], scores[0] + " vs " + scores[1]);

            // More than one batch, mixed lengths: padding must not change any score.
            var passages = new ArrayList<String>();
            for (int i = 0; i < 2 * OnnxReranker.BATCH + 3; i++) passages.add(i % 3 == 0 ? related : i % 3 == 1 ? unrelated : longText);
            float[] batched = reranker.score("labelling data", passages);
            for (int i = 0; i < passages.size(); i++)
                assertEquals(reranker.score("labelling data", List.of(passages.get(i)))[0], batched[i], 1e-3, "passage " + i);

            // Concurrent callers share one session.
            var pool = Executors.newFixedThreadPool(4);
            try {
                var futures = new ArrayList<Future<float[]>>();
                for (int i = 0; i < 8; i++) futures.add(pool.submit(() -> reranker.score("labelling data", passages)));
                for (var future : futures) assertArrayEquals(batched, future.get(), 1e-3f);
            } finally { pool.shutdownNow(); }
            assertEquals(0, reranker.score("labelling data", List.of()).length);
        }
    }

    @Test void unloadableFilesAreRefusedAtStartup(@org.junit.jupiter.api.io.TempDir Path temp) throws Exception {
        Files.createDirectories(temp.resolve("onnx"));
        Files.copy(Path.of(System.getenv("LUCIAD_RERANK_MODEL")).resolve("tokenizer.json"), temp.resolve("tokenizer.json"));
        Files.writeString(temp.resolve("onnx/model.onnx"), "not a model");
        var failure = assertThrows(IllegalStateException.class, () -> new OnnxReranker(RerankerFolder.open(temp), 1));
        assertTrue(failure.getMessage().startsWith("RERANK_MODEL_UNAVAILABLE: "), failure.getMessage());
    }
}
