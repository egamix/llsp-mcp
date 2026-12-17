package com.luciadmcp.knowledge.search.lucene;

import org.apache.lucene.codecs.FilterCodec;
import org.apache.lucene.codecs.KnnVectorsFormat;
import org.apache.lucene.codecs.lucene99.Lucene99HnswVectorsFormat;
import org.apache.lucene.codecs.perfield.PerFieldKnnVectorsFormat;
import org.apache.lucene.store.Directory;
import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.DocumentationSource;
import com.luciadmcp.knowledge.domain.KnowledgeRecord;
import com.luciadmcp.knowledge.domain.VectorIndex;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.function.BiFunction;
import org.apache.lucene.analysis.core.KeywordAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.KnnFloatVectorField;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.VectorSimilarityFunction;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.DocIdSetIterator;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.ScoreMode;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.FSDirectory;
import org.apache.lucene.util.Version;

/** One document per embedded passage, bound to one catalog build and one embedding space. */
public final class LuceneVectorIndex implements VectorIndex {
    private static final String VECTOR = "vector";
    private final Directory directory;
    private final DirectoryReader reader;
    private final IndexSearcher searcher;
    private final Binding binding;

    private static Map<String, String> metadata(Binding b) {
        return Map.of("sdk", b.source().sdkVersion(), "build", b.source().buildId(),
                "capabilities", b.source().capabilityFingerprint(), "runtime", b.runtimeFingerprint(),
                "embedding", b.embeddingFingerprint(), "dimension", Integer.toString(b.dimension()),
                "recipe", b.recipe(), "lucene", Version.LATEST.toString());
    }

    public LuceneVectorIndex(Path path, Binding expected) {
        Directory opened = null;
        DirectoryReader admitted = null;
        try {
            if (!Files.isDirectory(path)) throw new IllegalStateException("vector directory required");
            opened = FSDirectory.open(path);
            admitted = DirectoryReader.open(opened);
            if (!metadata(expected).equals(admitted.getIndexCommit().getUserData()))
                throw new IllegalStateException("INCOMPATIBLE_VECTOR_INDEX: source, runtime or embedding differs; rebuild required");
            directory = opened; reader = admitted; binding = expected;
            searcher = new IndexSearcher(admitted);
        } catch (IOException | RuntimeException failure) {
            try { if (admitted != null) admitted.close(); } catch (IOException ignored) { }
            try { if (opened != null) opened.close(); } catch (IOException ignored) { }
            throw new IllegalStateException("VECTOR_INDEX_UNAVAILABLE: " + failure.getMessage(), failure);
        }
    }

    /** CREATE commits atomically; rollback leaves any prior committed generation intact. One thread. */
    public static void build(Path path, DocumentationSource source, Binding binding,
            BiFunction<KnowledgeRecord, List<DocumentationPayload.Section>, List<Entry>> entries) {
        build(path, source, binding, 1, () -> source, reader -> entries);
    }

    /**
     * As {@link #build(Path, DocumentationSource, Binding, BiFunction)}, on several threads. Consecutive slices of the ID
     * order are indexed on their own threads, each through its own source from {@code readers} (closed after use when
     * it is not {@code source}) and its own entries from {@code entriesFor}. The slices are then joined in slice order,
     * so documents keep the ID order, and merged into one segment by Lucene's merge workers. The merged graph depends
     * on thread timing, so two builds of the same input can give slightly different nearest neighbours.
     */
    public static void build(Path path, DocumentationSource source, Binding binding, java.util.function.Supplier<DocumentationSource> readers,
            java.util.function.Function<DocumentationSource, BiFunction<KnowledgeRecord, List<DocumentationPayload.Section>, List<Entry>>> entriesFor) {
        build(path, source, binding, WORKERS, readers, entriesFor);
    }

    private static void build(Path path, DocumentationSource source, Binding binding, int workers, java.util.function.Supplier<DocumentationSource> readers,
            java.util.function.Function<DocumentationSource, BiFunction<KnowledgeRecord, List<DocumentationPayload.Section>, List<Entry>>> entriesFor) {
        var ids = source.documentationIds();
        int parts = Math.max(1, Math.min(workers, ids.size() / MIN_PER_PART));
        var slices = new ArrayList<Path>();
        var pool = java.util.concurrent.Executors.newFixedThreadPool(Math.max(parts, workers));
        try {
            if (parts > 1) {
                for (int i = 0; i < parts; i++)
                    slices.add(Files.createTempDirectory(path.toAbsolutePath().getParent(), path.getFileName() + ".slice-"));
                var done = new ArrayList<java.util.concurrent.Future<?>>();
                for (int i = 0; i < parts; i++) {
                    var slice = ids.subList(ids.size() * i / parts, ids.size() * (i + 1) / parts);
                    Path folder = slices.get(i);
                    done.add(pool.submit(() -> {
                        var reader = readers.get();
                        try (var directory = FSDirectory.open(folder); var analyzer = new KeywordAnalyzer();
                                var writer = new IndexWriter(directory, config(analyzer, null, 1))) {
                            add(writer, reader, slice, binding, entriesFor.apply(reader));
                            writer.commit();
                        } finally { if (reader != source && reader instanceof AutoCloseable c) c.close(); }
                        return null;
                    }));
                }
                for (var f : done) {
                    try { f.get(); }
                    catch (java.util.concurrent.ExecutionException e) {
                        if (e.getCause() instanceof RuntimeException r) throw r;
                        if (e.getCause() instanceof Error r) throw r;
                        throw new UncheckedIOException("VECTOR_BUILD_FAILED", e.getCause() instanceof IOException io ? io : new IOException(e.getCause()));
                    }
                }
            }
            try (var directory = FSDirectory.open(path); var analyzer = new KeywordAnalyzer()) {
                var writer = new IndexWriter(directory, config(analyzer, pool, workers));
                try {
                    if (parts > 1) {
                        var opened = new ArrayList<Directory>();
                        try {
                            for (Path slice : slices) opened.add(FSDirectory.open(slice));
                            writer.addIndexes(opened.toArray(Directory[]::new));
                        } finally { for (var d : opened) d.close(); }
                    } else add(writer, source, ids, binding, entriesFor.apply(source));
                    if (!binding.source().equals(source.binding()) || !binding.runtimeFingerprint().equals(source.runtimeFingerprint()))
                        throw new IllegalStateException("SOURCE_BINDING_CHANGED");
                    // One segment gives one graph, so a search visits one ranked candidate list.
                    writer.forceMerge(1);
                    writer.setLiveCommitData(metadata(binding).entrySet());
                    writer.commit();
                } catch (IOException | RuntimeException | Error failure) {
                    try { writer.rollback(); } catch (IOException rollback) { failure.addSuppressed(rollback); }
                    throw failure;
                } finally { writer.close(); }
            }
        } catch (IOException e) { throw new UncheckedIOException("VECTOR_BUILD_FAILED", e); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException("VECTOR_BUILD_INTERRUPTED", e); }
        finally { pool.shutdownNow(); for (Path slice : slices) deleteTree(slice); }
    }

    /** Threads for {@link #build}; a slice under {@link #MIN_PER_PART} records is not worth its own. */
    private static final int WORKERS = Math.min(8, Runtime.getRuntime().availableProcessors()), MIN_PER_PART = 500;

    /** The default vector format and graph settings; with {@code merges}, its merges build the graph on that many threads. */
    private static IndexWriterConfig config(KeywordAnalyzer analyzer, java.util.concurrent.ExecutorService merges, int mergeWorkers) {
        var config = AddOrder.keep(new IndexWriterConfig(analyzer).setOpenMode(IndexWriterConfig.OpenMode.CREATE)
                .setCommitOnClose(false).setRAMBufferSizeMB(512));
        if (merges != null && mergeWorkers > 1) {
            var format = new Lucene99HnswVectorsFormat(Lucene99HnswVectorsFormat.DEFAULT_MAX_CONN, Lucene99HnswVectorsFormat.DEFAULT_BEAM_WIDTH, mergeWorkers, merges);
            config.setCodec(new FilterCodec(config.getCodec().getName(), config.getCodec()) {
                @Override public KnnVectorsFormat knnVectorsFormat() {
                    return new PerFieldKnnVectorsFormat() { @Override public KnnVectorsFormat getKnnVectorsFormatForField(String field) { return format; } };
                }
            });
        }
        return config;
    }

    private static void add(IndexWriter writer, DocumentationSource source, List<String> ids, Binding binding,
            BiFunction<KnowledgeRecord, List<DocumentationPayload.Section>, List<Entry>> entries) {
        source.forEachRecord(ids, (record, sections) -> {
            var vectors = entries.apply(record, sections);
            if (vectors.isEmpty()) return;
            boolean deprecated = sections.stream()
                    .filter(s -> record.recordType() != KnowledgeRecord.RecordType.EXPLANATION || s.id().equals("explanation"))
                    .flatMap(s -> s.blocks().stream()).anyMatch(RecordFields::deprecated);
            for (var entry : vectors) {
                valid(entry.vector(), binding.dimension());
                var d = new Document();
                RecordFields.add(d, record);
                RecordFields.exact(d, "deprecated", Boolean.toString(deprecated));
                d.add(new StoredField("section", entry.passage().sectionId()));
                d.add(new StoredField("label", entry.passage().label()));
                d.add(new StoredField("excerpt", entry.passage().excerpt()));
                d.add(new KnnFloatVectorField(VECTOR, entry.vector(), VectorSimilarityFunction.DOT_PRODUCT));
                try { writer.addDocument(d); } catch (IOException e) { throw new UncheckedIOException(e); }
            }
        });
    }

    private static void deleteTree(Path root) {
        try (var paths = Files.walk(root)) { for (Path p : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(p); }
        catch (IOException | UncheckedIOException ignored) { }
    }

    private static void valid(float[] vector, int dimension) {
        double sum = 0;
        for (float v : vector) sum += (double) v * v;
        if (vector.length != dimension || !(Math.abs(sum - 1) < 1e-3)) throw new IllegalArgumentException("INVALID_VECTOR");
    }

    @Override public Binding binding() { return binding; }

    @Override public Page search(Query request) {
        valid(request.vector(), binding.dimension());
        try {
            var filter = new BooleanQuery.Builder();
            RecordFields.filter(filter, request.filters());
            var filters = request.filters().isEmpty() ? null : filter.build();
            int passages = reader.maxDoc();
            // Several passages can belong to one record, so widen until enough distinct records are found.
            for (int k = Math.min(request.limit() * 2, Math.max(1, passages)); ; k = Math.min(k * 2, passages)) {
                var top = nearest(request.vector(), k, filters);
                var best = new LinkedHashMap<String, Hit>();
                var stored = searcher.storedFields();
                for (var found : top) {
                    var d = stored.document(found.doc);
                    best.putIfAbsent(d.get("id"), new Hit(d.get("id"), found.score, d.get("section"), d.get("label"), d.get("excerpt")));
                }
                boolean all = top.size() < k || k >= passages;
                if (best.size() < request.limit() && !all) continue;
                var hits = new ArrayList<>(best.values());
                hits.sort(Comparator.comparingDouble((Hit h) -> -h.score()).thenComparing(Hit::recordId));
                boolean exhausted = all && hits.size() <= request.limit();
                return new Page(binding, hits.subList(0, Math.min(request.limit(), hits.size())), exhausted);
            }
        } catch (IOException e) { throw new UncheckedIOException("VECTOR_SEARCH_FAILED", e); }
    }

    /**
     * The k best passages by exact score. The approximate graph search missed most true neighbours of some
     * queries on the 2024.0 corpus (42 of 100), and an exact scan of its 124,000 vectors is affordable.
     */
    private List<ScoreDoc> nearest(float[] target, int k, BooleanQuery filter) throws IOException {
        Comparator<ScoreDoc> bestFirst = Comparator.<ScoreDoc>comparingDouble(d -> -d.score).thenComparingInt(d -> d.doc);
        var kept = new PriorityQueue<>(k + 1, bestFirst.reversed());
        var weight = filter == null ? null : searcher.createWeight(searcher.rewrite(filter), ScoreMode.COMPLETE_NO_SCORES, 1);
        for (var leaf : reader.leaves()) {
            var values = leaf.reader().getFloatVectorValues(VECTOR);
            if (values == null) continue;
            DocIdSetIterator allowed = null;
            if (weight != null) {
                var scorer = weight.scorer(leaf);
                if (scorer == null) continue;
                allowed = scorer.iterator();
            }
            var scorer = values.scorer(target);
            var vectors = scorer.iterator();
            for (int doc = vectors.nextDoc(); doc != DocIdSetIterator.NO_MORE_DOCS; ) {
                if (allowed != null) {
                    int next = allowed.docID() < doc ? allowed.advance(doc) : allowed.docID();
                    if (next != doc) { doc = next == DocIdSetIterator.NO_MORE_DOCS ? next : vectors.advance(next); continue; }
                }
                float score = scorer.score();
                // Documents arrive in order, so an equal score never displaces an earlier one.
                if (kept.size() < k || score > kept.peek().score) {
                    kept.add(new ScoreDoc(leaf.docBase + doc, score));
                    if (kept.size() > k) kept.poll();
                }
                doc = vectors.nextDoc();
            }
        }
        var top = new ArrayList<>(kept);
        top.sort(bestFirst);
        return top;
    }

    /** Full segment checksum verification at immutable bundle admission. */
    public void verifyIntegrity() {
        try { for (var leaf : reader.leaves()) leaf.reader().checkIntegrity(); }
        catch (IOException e) { throw new UncheckedIOException("CORRUPT_VECTOR_INDEX", e); }
    }

    public int passages() { return reader.numDocs(); }

    @Override public void close() {
        try { reader.close(); } catch (IOException e) { throw new UncheckedIOException(e); }
        finally { try { directory.close(); } catch (IOException e) { throw new UncheckedIOException(e); } }
    }
}
