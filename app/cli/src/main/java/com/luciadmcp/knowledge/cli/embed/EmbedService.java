package com.luciadmcp.knowledge.cli.embed;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource;
import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import com.luciadmcp.knowledge.embeddings.onnx.ModelFolder;
import com.luciadmcp.knowledge.embeddings.onnx.OnnxEmbedder;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Wires the {@code embed} command to a runtime. */
public final class EmbedService {
    private EmbedService() { }

    /**
     * {@code ollamaModel} null selects the in-app model; {@code workers} 0 selects a default. {@code pictureModel}
     * (Story 4.7) names a multimodal Ollama model for picture vectors, read from {@code pictureFolders}; null skips pictures.
     */
    public record Options(String ollamaModel, String ollamaUrl, int workers, String pictureModel, java.util.List<Path> pictureFolders,
            boolean newTextVectors) {
        public Options { pictureFolders = pictureFolders == null ? java.util.List.of() : java.util.List.copyOf(pictureFolders); }
        public Options(String ollamaModel, String ollamaUrl, int workers) { this(ollamaModel, ollamaUrl, workers, null, null, false); }
    }

    public static EmbeddingFingerprint run(Path out, Path stagingDir, Path catalog, Path modelFolder, Options options, PrintStream log) {
        if (!Files.isRegularFile(catalog))
            throw new IllegalStateException("EMBED_FAILED: no staged catalog for this build; run ingest --model first");
        long started = System.nanoTime();
        var folder = ModelFolder.open(modelFolder);
        boolean ollama = options.ollamaModel() != null;
        int cores = Runtime.getRuntime().availableProcessors();
        try (var local = new OnnxEmbedder(folder, 1); var source = new SqliteSymbolSource(catalog);
                PassageEmbedder embedder = ollama
                        ? new OllamaEmbedder(options.ollamaUrl(), options.ollamaModel(), folder.model().dimension(), options.workers() > 0 ? options.workers() : 4)
                        : new LocalEmbedder(local, options.workers() > 0 ? options.workers() : cores)) {
            // The text and picture probes check the same inputs: embed each once, in parallel. One thread per input
            // keeps every vector identical to a sequential run.
            var probed = new java.util.concurrent.ConcurrentHashMap<String, float[]>();
            java.util.function.Function<java.util.List<String>, java.util.List<float[]>> reference = inputs -> {
                inputs.parallelStream().filter(input -> !probed.containsKey(input)).distinct()
                        .forEach(input -> probed.put(input, local.embedInput(input)));
                return inputs.stream().map(probed::get).toList();
            };
            log.printf(java.util.Locale.ROOT, "TIME open models %.1f s%n", (System.nanoTime() - started) / 1e9);
            var fingerprint = EmbeddingRun.execute(out, stagingDir, source, folder.model(), embedder, reference, options.newTextVectors(), log);
            if (options.pictureModel() == null) return fingerprint;
            var pictures = new OllamaEmbedder(options.ollamaUrl(), options.pictureModel(), folder.model().dimension(), 1);
            var withPictures = PictureEmbeddingRun.execute(out, source, fingerprint, pictures, reference,
                    new PictureEmbeddingRun.Folders(options.pictureFolders()), log);
            EmbeddingSelection.write(stagingDir, withPictures);
            return withPictures;
        }
    }
}
