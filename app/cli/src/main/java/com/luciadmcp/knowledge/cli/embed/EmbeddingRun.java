package com.luciadmcp.knowledge.cli.embed;

import com.luciadmcp.knowledge.domain.DocumentationSource;
import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import com.luciadmcp.knowledge.embeddings.onnx.EmbeddingProbe;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.Executors;
import java.util.function.Function;

/** Embeds a staged build's missing passages into the vector cache, then selects them for {@code ingest}. */
public final class EmbeddingRun {
    private EmbeddingRun() { }

    /** As below, refusing to embed every passage again when only text vectors of another identity are saved. */
    public static EmbeddingFingerprint execute(Path out, Path stagingDir, DocumentationSource source, EmbeddingFingerprint.Model model,
            PassageEmbedder embedder, Function<List<String>, List<float[]>> reference, PrintStream log) {
        return execute(out, stagingDir, source, model, embedder, reference, false, log);
    }

    /**
     * @param reference      embeds exact inputs with the in-app model, for the equivalence probe
     * @param newTextVectors allows starting text vectors of a new identity (another model, runtime or Ollama
     *                       version) when vectors of another identity are saved, and a run that embeds more than
     *                       {@link #LARGE_RUN} passages; re-embedding takes long
     */
    public static EmbeddingFingerprint execute(Path out, Path stagingDir, DocumentationSource source, EmbeddingFingerprint.Model model,
            PassageEmbedder embedder, Function<List<String>, List<float[]>> reference, boolean newTextVectors, PrintStream log) {
        long started = System.nanoTime();
        boolean onnx = embedder.producer().runtime() == EmbeddingFingerprint.Runtime.ONNX;
        var saved = onnx ? java.util.OptionalDouble.of(1) : SavedProbes.find(out, "text", model, embedder.producer());
        double cosine = saved.isPresent() ? saved.getAsDouble()
                : EmbeddingProbe.minimumCosine(reference.apply(EmbeddingProbe.INPUTS), embedder.embed(EmbeddingProbe.INPUTS));
        log.printf(java.util.Locale.ROOT, "Probe: %d texts, lowest cosine %.6f%s%n", EmbeddingProbe.INPUTS.size(), cosine,
                saved.isPresent() && !onnx ? " (saved result of the same model and producer)" : "");
        log.printf(java.util.Locale.ROOT, "TIME probe %.1f s%n", seconds(started));
        // Throws EMBEDDING_NOT_EQUIVALENT below the required cosine, before any vector is saved.
        var fingerprint = new EmbeddingFingerprint(model, embedder.producer(), Math.min(1, cosine));
        if (!onnx && saved.isEmpty()) SavedProbes.save(out, "text", model, embedder.producer(), cosine);
        // A change of the text recipe moves the identity but not the vectors of unchanged passages: keep them.
        if (VectorCache.seedFromSameProducer(out, fingerprint)) log.println("Text vectors of the same producer under another recipe were copied; only changed passages are embedded.");
        if (!newTextVectors && !VectorCache.exists(out, fingerprint)) {
            var others = VectorCache.otherText(out, fingerprint);
            if (!others.isEmpty()) throw new IllegalStateException("TEXT_VECTORS_NOT_REUSED: saved text vectors are from " + String.join(", ", others)
                    + "; this run uses " + embedder.producer().name() + " " + embedder.producer().version()
                    + " and would embed every passage again. Use the same model and version, or pass --new-text-vectors");
        }
        try (var cache = VectorCache.writer(out, fingerprint)) {
            long checked = System.nanoTime();
            var coverage = SavedVectors.coverage(source, cache);
            log.printf("Passages: %d in %d records, %d to embed%n", coverage.passages(), coverage.embedded(), coverage.missing().size());
            log.printf(java.util.Locale.ROOT, "TIME saved-vector check %.1f s%n", seconds(checked));
            refuseLargeRun(coverage.missing().size(), coverage.passages(), newTextVectors);
            long mark = cache.mark();
            long embedding = System.nanoTime();
            embedMissing(cache, new ArrayList<>(coverage.missing().entrySet().stream().map(e -> new Text(e.getKey(), e.getValue())).toList()), embedder, log);
            double took = seconds(embedding);
            log.printf(java.util.Locale.ROOT, "TIME embed passages %.1f s, %d passages, %.1f a second%n", took, coverage.missing().size(),
                    took > 0 ? coverage.missing().size() / took : 0.0);
            try { embedder.verifyUnchanged(); }
            catch (RuntimeException changed) { cache.rollback(mark); throw changed; }
        }
        EmbeddingSelection.write(stagingDir, fingerprint);
        return fingerprint;
    }

    /** Most passages one run embeds unless told to embed them all: a changed recipe or new sources stay below it. */
    static final int LARGE_RUN = 5000;

    /**
     * Stops, before any vector is saved, a run that would embed more than {@link #LARGE_RUN} passages without
     * {@code --new-text-vectors}: for example an empty {@code --out} folder, where no saved vectors of another identity
     * would stop it. The full SDK takes about 45 minutes.
     */
    static void refuseLargeRun(long missing, long passages, boolean newTextVectors) {
        if (newTextVectors || missing <= LARGE_RUN) return;
        throw new IllegalStateException("TEXT_VECTORS_LARGE_RUN: this run would embed " + missing + " of " + passages
                + " passages, which takes long. Copy saved vectors into <out>/.vectors first (for example the .vectors folder of the staging folder"
                + " the live build came from), so only changed passages are embedded; or pass --new-text-vectors to embed them all");
    }

    private record Text(String key, String input) { }

    private static void embedMissing(VectorCache cache, List<Text> texts, PassageEmbedder embedder, PrintStream log) {
        // Similar lengths per batch waste the least padding; the key keeps the order repeatable.
        texts.sort(Comparator.comparingInt((Text t) -> t.input().length()).reversed().thenComparing(Text::key));
        var pool = Executors.newFixedThreadPool(embedder.workers());
        try {
            var completed = new ExecutorCompletionService<Integer>(pool);
            int batches = 0;
            for (int i = 0; i < texts.size(); i += embedder.batch(), batches++) {
                var batch = List.copyOf(texts.subList(i, Math.min(texts.size(), i + embedder.batch())));
                completed.submit(() -> {
                    var vectors = embedder.embed(batch.stream().map(Text::input).toList());
                    cache.append(batch.stream().map(Text::key).toList(), vectors);
                    return batch.size();
                });
            }
            int done = 0, reported = 0;
            for (int i = 0; i < batches; i++) {
                done += completed.take().get();
                if (done - reported >= 5000 || done == texts.size()) { reported = done; log.printf("Embedded %d of %d%n", done, texts.size()); }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("EMBEDDING_FAILED: interrupted", e);
        } catch (ExecutionException e) {
            throw e.getCause() instanceof RuntimeException failure ? failure : new IllegalStateException("EMBEDDING_FAILED", e.getCause());
        } finally { pool.shutdownNow(); pool.close(); }
    }

    private static double seconds(long since) {
        return (System.nanoTime() - since) / 1e9;
    }
}
