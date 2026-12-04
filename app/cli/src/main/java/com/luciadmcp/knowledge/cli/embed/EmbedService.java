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

    /** {@code ollamaModel} null selects the in-app model; {@code workers} 0 selects a default. */
    public record Options(String ollamaModel, String ollamaUrl, int workers) { }

    public static EmbeddingFingerprint run(Path out, Path stagingDir, Path catalog, Path modelFolder, Options options, PrintStream log) {
        if (!Files.isRegularFile(catalog))
            throw new IllegalStateException("EMBED_FAILED: no staged catalog for this build; run ingest --model first");
        var folder = ModelFolder.open(modelFolder);
        boolean ollama = options.ollamaModel() != null;
        int cores = Runtime.getRuntime().availableProcessors();
        try (var local = new OnnxEmbedder(folder, 1); var source = new SqliteSymbolSource(catalog);
                PassageEmbedder embedder = ollama
                        ? new OllamaEmbedder(options.ollamaUrl(), options.ollamaModel(), folder.model().dimension(), options.workers() > 0 ? options.workers() : 4)
                        : new LocalEmbedder(local, options.workers() > 0 ? options.workers() : cores)) {
            return EmbeddingRun.execute(out, stagingDir, source, folder.model(), embedder,
                    inputs -> inputs.stream().map(local::embedInput).toList(), log);
        }
    }
}
