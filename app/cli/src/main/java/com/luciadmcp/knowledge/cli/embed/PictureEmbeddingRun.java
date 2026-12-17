package com.luciadmcp.knowledge.cli.embed;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.DocumentationSource;
import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import com.luciadmcp.knowledge.domain.PictureFiles;
import com.luciadmcp.knowledge.embeddings.onnx.EmbeddingProbe;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Story 4.7: embeds a build's pictures with a multimodal Ollama model into the picture vector cache. The model's
 * text vectors must match the in-app model on the fixed probe texts (the 4.5 rule), so pictures share the text
 * space. Text vectors are untouched. Picture files are read from the given source folders and must still have the
 * hash stored at ingest.
 */
public final class PictureEmbeddingRun {
    static final int BATCH = 8;

    private PictureEmbeddingRun() { }

    /** A multimodal model: text for the equivalence probe, picture files for picture vectors. */
    public interface PictureEmbedder {
        EmbeddingFingerprint.Producer producer();
        List<float[]> embed(List<String> texts);
        List<float[]> embedPictures(List<byte[]> files);
        void verifyUnchanged();
    }

    /** Reads picture files by path under each folder; {@link PictureFiles#read} checks links and the root. */
    public static final class Folders {
        private final List<Path> roots;
        private final List<PictureFiles> files;

        public Folders(List<Path> roots) {
            this.roots = List.copyOf(roots);
            this.files = this.roots.stream().map(PictureFiles::onDisk).toList();
        }

        public List<Path> roots() { return roots; }

        /** The file of {@code picture} with its stored hash, or null. */
        Path locate(DocumentationPayload.Picture picture) {
            for (int i = 0; i < roots.size(); i++) {
                var file = files.get(i).read(picture.relativePath());
                if (file.isPresent() && file.get().sha256().equals(picture.sha256())) return roots.get(i).resolve(picture.relativePath());
            }
            return null;
        }
    }

    public static EmbeddingFingerprint execute(Path out, DocumentationSource source, EmbeddingFingerprint text, PictureEmbedder pictures,
            Function<List<String>, List<float[]>> reference, Folders folders, PrintStream log) {
        long started = System.nanoTime();
        var saved = SavedProbes.find(out, "pictures", text.model(), pictures.producer());
        double cosine = saved.isPresent() ? saved.getAsDouble()
                : EmbeddingProbe.minimumCosine(reference.apply(EmbeddingProbe.INPUTS), pictures.embed(EmbeddingProbe.INPUTS));
        log.printf(Locale.ROOT, "Picture model probe: %d texts, lowest cosine %.6f%s%n", EmbeddingProbe.INPUTS.size(), cosine,
                saved.isPresent() ? " (saved result of the same model and producer)" : "");
        log.printf(Locale.ROOT, "TIME picture probe %.1f s%n", (System.nanoTime() - started) / 1e9);
        // Throws EMBEDDING_NOT_EQUIVALENT below the required cosine, before any vector is saved.
        var fingerprint = text.withPictures(new EmbeddingFingerprint.Pictures(pictures.producer(), Math.min(1, cosine)));
        if (saved.isEmpty()) SavedProbes.save(out, "pictures", text.model(), pictures.producer(), cosine);
        if (VectorCache.seedPicturesFromSameProducer(out, fingerprint))
            log.println("Picture vectors of the same producer under another identity were copied; only new pictures are embedded.");
        try (var cache = VectorCache.picturesWriter(out, fingerprint)) {
            long checked = System.nanoTime();
            var coverage = SavedVectors.pictureCoverage(source, cache);
            log.printf("Pictures: %d files in %d passages, %d to embed%n", coverage.files(), coverage.passages(), coverage.missing().size());
            log.printf(Locale.ROOT, "TIME saved-picture check %.1f s%n", (System.nanoTime() - checked) / 1e9);
            // Key order keeps runs repeatable; every file is found before any vector is saved.
            var files = new TreeMap<String, Path>();
            var unreadable = new ArrayList<String>();
            for (Map.Entry<String, DocumentationPayload.Picture> e : new TreeMap<>(coverage.missing()).entrySet()) {
                Path file = folders.locate(e.getValue());
                if (file == null) unreadable.add(e.getValue().relativePath()); else files.put(e.getKey(), file);
            }
            if (!unreadable.isEmpty())
                throw new IllegalStateException("PICTURES_UNREADABLE: " + unreadable.size() + " picture files are missing or changed under "
                        + folders.roots() + ", first " + unreadable.get(0));
            long mark = cache.mark();
            long embedding = System.nanoTime();
            var keys = new ArrayList<>(files.keySet());
            for (int i = 0; i < keys.size(); i += BATCH) {
                var batch = keys.subList(i, Math.min(keys.size(), i + BATCH));
                var bytes = new ArrayList<byte[]>();
                for (String key : batch) bytes.add(read(files.get(key), coverage.missing().get(key).sha256()));
                cache.append(batch, pictures.embedPictures(bytes));
                int done = Math.min(keys.size(), i + BATCH);
                if (done % 200 < BATCH || done == keys.size()) log.printf("Embedded %d of %d pictures%n", done, keys.size());
            }
            log.printf(Locale.ROOT, "TIME embed pictures %.1f s, %d pictures%n", (System.nanoTime() - embedding) / 1e9, keys.size());
            try { pictures.verifyUnchanged(); }
            catch (RuntimeException changed) { cache.rollback(mark); throw changed; }
        }
        return fingerprint;
    }

    private static byte[] read(Path file, String sha256) {
        try {
            byte[] bytes = Files.readAllBytes(file);
            if (!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).equals(sha256))
                throw new IllegalStateException("PICTURES_UNREADABLE: " + file + " changed during the run");
            return bytes;
        } catch (IOException e) { throw new UncheckedIOException("PICTURES_UNREADABLE: " + file, e); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
}
