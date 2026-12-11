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
import org.junit.jupiter.api.io.TempDir;

/**
 * Real-model checks, made as described in tools/rerank-model. LUCIAD_RERANK_MODEL names the fp32 folder,
 * LUCIAD_RERANK_MODEL_INT8 the int8 one; each test runs when its variable is set. LUCIAD_RERANK_GPU=true also runs the
 * fp32 checks on the GPU; that needs the GPU build ({@code -PonnxGpu=true}), CUDA 12 and cuDNN 9.
 */
class OnnxRerankerTest {
    /** @param batchTolerance how far a score in a batch may be from the same pair scored alone */
    private static void check(Path folder, int maxTokens, double batchTolerance) throws Exception {
        check(folder, maxTokens, batchTolerance, OnnxReranker.Device.CPU);
    }

    private static void check(Path folder, int maxTokens, double batchTolerance, OnnxReranker.Device device) throws Exception {
        assertTrue(Files.isDirectory(folder));
        var opened = RerankerFolder.open(folder, maxTokens);
        assertEquals(opened, RerankerFolder.open(folder, maxTokens), "the model identity is stable");
        try (var reranker = new OnnxReranker(opened, 4, device)) {
            String related = EmbeddingText.document("Labeling", "Adding labels to domain objects on the map, with label placement and styling.");
            String unrelated = EmbeddingText.document("TLcdDataModel", "Returns the data model of this layer.");
            String longText = EmbeddingText.document("Long", "Labels for data. " + "word ".repeat(3000));
            float[] scores = reranker.score("labelling data", List.of(related, unrelated, longText));
            assertEquals(3, scores.length);
            assertTrue(scores[0] > scores[1], scores[0] + " vs " + scores[1]);

            // More than one batch, mixed lengths. fp32: padding changes no score. int8 quantizes activations per batch,
            // so a score moves a little with the rest of its batch; the same batch always gives the same scores.
            var passages = new ArrayList<String>();
            for (int i = 0; i < 2 * OnnxReranker.BATCH + 3; i++) passages.add(i % 3 == 0 ? related : i % 3 == 1 ? unrelated : longText);
            float[] batched = reranker.score("labelling data", passages);
            double worst = 0;
            for (int i = 0; i < passages.size(); i++)
                worst = Math.max(worst, Math.abs(reranker.score("labelling data", List.of(passages.get(i)))[0] - batched[i]));
            System.out.println(opened.graph() + "/" + maxTokens + ": largest batch-vs-alone difference " + worst);
            assertTrue(worst <= batchTolerance, "batch-vs-alone difference " + worst);
            assertArrayEquals(batched, reranker.score("labelling data", passages));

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

    @EnabledIfEnvironmentVariable(named = "LUCIAD_RERANK_MODEL", matches = ".+")
    @Test void fp32ScoresRelatedTextAboveUnrelatedTextInAnyBatch() throws Exception {
        check(Path.of(System.getenv("LUCIAD_RERANK_MODEL")), 512, 1e-3);
        check(Path.of(System.getenv("LUCIAD_RERANK_MODEL")), 256, 1e-3);
    }

    @EnabledIfEnvironmentVariable(named = "LUCIAD_RERANK_MODEL", matches = ".+")
    @EnabledIfEnvironmentVariable(named = "LUCIAD_RERANK_GPU", matches = "true")
    @Test void gpuGivesTheCpuScoresUnderItsOwnHash() throws Exception {
        Path folder = Path.of(System.getenv("LUCIAD_RERANK_MODEL"));
        check(folder, 256, 1e-3, OnnxReranker.Device.GPU);
        var opened = RerankerFolder.open(folder, 256);
        var passages = List.of(EmbeddingText.document("Labeling", "Adding labels to domain objects on the map."),
                EmbeddingText.document("TLcdDataModel", "Returns the data model of this layer."),
                EmbeddingText.document("Long", "Labels for data. " + "word ".repeat(3000)));
        try (var cpu = new OnnxReranker(opened, 4); var gpu = new OnnxReranker(opened, 4, OnnxReranker.Device.GPU)) {
            assertEquals(opened.modelHash(), cpu.modelHash());
            assertNotEquals(cpu.modelHash(), gpu.modelHash(), "the device is part of the hash");
            float[] onCpu = cpu.score("labelling data", passages), onGpu = gpu.score("labelling data", passages);
            double worst = 0;
            for (int i = 0; i < onCpu.length; i++) worst = Math.max(worst, Math.abs(onCpu[i] - onGpu[i]));
            System.out.println("largest cpu-vs-gpu difference " + worst);
            assertTrue(worst <= 1e-2, "cpu-vs-gpu difference " + worst);
        }
    }

    /** With the CPU build there is no CUDA provider: the GPU setting fails instead of running on the CPU. */
    @Test void gpuWithoutCudaIsRefused(@TempDir Path temp) throws Exception {
        org.junit.jupiter.api.Assumptions.assumeFalse(OnnxReranker.cudaBuild());
        Files.createDirectories(temp.resolve("onnx"));
        Files.writeString(temp.resolve("tokenizer.json"), "{}");
        Files.writeString(temp.resolve("onnx/model.onnx"), "not a model");
        var failure = assertThrows(IllegalStateException.class,
                () -> new OnnxReranker(RerankerFolder.open(temp), 1, OnnxReranker.Device.GPU));
        assertTrue(failure.getMessage().startsWith("RERANK_DEVICE_UNAVAILABLE: this ONNX Runtime build has no CUDA provider"), failure.getMessage());
    }

    @EnabledIfEnvironmentVariable(named = "LUCIAD_RERANK_MODEL_INT8", matches = ".+")
    @Test void int8ScoresRelatedTextAboveUnrelatedTextInAnyBatch() throws Exception {
        check(Path.of(System.getenv("LUCIAD_RERANK_MODEL_INT8")), 512, 1.0);
        check(Path.of(System.getenv("LUCIAD_RERANK_MODEL_INT8")), 128, 1.0);
    }

    @EnabledIfEnvironmentVariable(named = "LUCIAD_RERANK_MODEL", matches = ".+")
    @Test void unloadableFilesAreRefusedAtStartup(@TempDir Path temp) throws Exception {
        Files.createDirectories(temp.resolve("onnx"));
        Files.copy(Path.of(System.getenv("LUCIAD_RERANK_MODEL")).resolve("tokenizer.json"), temp.resolve("tokenizer.json"));
        Files.writeString(temp.resolve("onnx/model.onnx"), "not a model");
        var failure = assertThrows(IllegalStateException.class, () -> new OnnxReranker(RerankerFolder.open(temp), 1));
        assertTrue(failure.getMessage().startsWith("RERANK_MODEL_UNAVAILABLE: "), failure.getMessage());
    }
}
