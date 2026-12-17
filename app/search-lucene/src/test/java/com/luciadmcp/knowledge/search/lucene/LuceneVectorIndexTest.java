package com.luciadmcp.knowledge.search.lucene;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LuceneVectorIndexTest {
    @TempDir Path temp;

    private static final class Source implements DocumentationSource {
        SymbolSourceBinding binding = new SymbolSourceBinding("1", "build", "a".repeat(64));
        final TreeMap<String, KnowledgeRecord> records = new TreeMap<>();
        void guide(String id, String kind) {
            var original = kind.equals("guide") ? Optional.<SourceLocator.OriginalDocument>empty() : Optional.of(new SourceLocator.OriginalDocument(
                    kind, "a.pdf", "b".repeat(64), "c", "w", List.of("m"), Optional.empty(), Optional.empty(), new SourceLocator.LineRange(1, 2)));
            var locator = new SourceLocator(SourceLocator.Kind.SOURCE, "g/" + id + ".md", Optional.empty(), "",
                    original.map(o -> new SourceLocator.LineRange(1, 2)), Optional.empty(), original);
            records.put(id, new KnowledgeRecord(id, "1", KnowledgeRecord.RecordType.GUIDE, KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT,
                    Optional.empty(), locator, new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED, "o", "p", "e"),
                    new KnowledgeRecord.Applicability("LuciadLightspeed", List.of("1"), List.of())));
        }
        public SymbolSourceBinding binding() { return binding; }
        public String runtimeFingerprint() { return "runtime"; }
        public List<String> documentationIdsAfter(String after, int limit) { return records.keySet().stream().filter(id -> id.compareTo(after) > 0).limit(limit).toList(); }
        public Optional<KnowledgeRecord> knowledgeRecord(String id) { return Optional.ofNullable(records.get(id)); }
        public List<DocumentationPayload.Section> sections(String id, int offset, int limit) {
            return offset > 0 ? List.of() : List.of(new DocumentationPayload.Section("s", "t", records.get(id).locator(),
                    List.of(new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, "text", id, List.of()))));
        }
        public void close() { }
    }

    private static float[] vector(double angle) { return new float[] {(float) Math.cos(angle), (float) Math.sin(angle)}; }
    private static VectorIndex.Binding binding(DocumentationSource source) {
        return new VectorIndex.Binding(source.binding(), source.runtimeFingerprint(), "embedding", 2, VectorIndex.RECIPE);
    }
    private static VectorIndex.Entry entry(String text, double angle) { return new VectorIndex.Entry(new EmbeddingPassage("s", "text", text, text), vector(angle)); }

    /** 60 converted records lie far from the query; 40 guides have many near passages each. */
    private Path manyPassages(Source source) {
        for (int i = 0; i < 40; i++) source.guide(String.format("g%02d", i), "guide");
        for (int i = 0; i < 60; i++) source.guide(String.format("p%02d", i), "pdf");
        Path path = temp.resolve("vectors");
        LuceneVectorIndex.build(path, source, binding(source), (record, sections) -> {
            int n = Integer.parseInt(record.id().substring(1));
            if (record.id().startsWith("p")) return List.of(entry(record.id(), 1 + n * 0.01));
            var entries = new ArrayList<VectorIndex.Entry>();
            for (int passage = 0; passage < 12; passage++) entries.add(entry(record.id() + " passage " + passage, n * 0.001 + passage * 0.0001));
            return entries;
        });
        return path;
    }

    @Test void bestPassageRanksEachRecordOnceAndWideningFindsEnoughRecords() {
        var source = new Source();
        Path path = manyPassages(source);
        try (var index = new LuceneVectorIndex(path, binding(source))) {
            index.verifyIntegrity();
            var page = index.search(new VectorIndex.Query(vector(0), 30, Map.of()));
            assertEquals(30, page.hits().size());
            assertEquals(30, page.hits().stream().map(VectorIndex.Hit::recordId).distinct().count());
            assertEquals("g00", page.hits().getFirst().recordId());
            assertEquals("g00 passage 0", page.hits().getFirst().excerpt());
            assertFalse(page.exhausted());
            assertTrue(index.search(new VectorIndex.Query(vector(0), 100, Map.of())).exhausted());
            assertEquals(page.hits(), index.search(new VectorIndex.Query(vector(0), 30, Map.of())).hits());
        }
    }

    @Test void filterAppliesInsideTheSearchSoResultsSurviveIt() {
        var source = new Source();
        Path path = manyPassages(source);
        try (var index = new LuceneVectorIndex(path, binding(source))) {
            var page = index.search(new VectorIndex.Query(vector(0), 50, Map.of("sourceKind", "pdf", "knowledgeKind", "AUTHORITATIVE_FACT,RECIPE", "approval", "APPROVED")));
            assertEquals(50, page.hits().size());
            assertTrue(page.hits().stream().allMatch(hit -> hit.recordId().startsWith("p")));
            assertTrue(index.search(new VectorIndex.Query(vector(0), 5, Map.of("approval", "CANDIDATE"))).hits().isEmpty());
            assertEquals(5, index.search(new VectorIndex.Query(vector(0), 5, Map.of("deprecated", "false"))).hits().size());
        }
    }

    @Test void returnsTheTrueNearestRecords() throws Exception {
        var source = new Source();
        var random = new Random(7);
        var vectors = new TreeMap<String, float[]>();
        for (int i = 0; i < 4000; i++) {
            var v = new float[32];
            double sum = 0;
            // Tight clusters are where an approximate graph loses neighbours.
            for (int d = 0; d < v.length; d++) { v[d] = (float) (random.nextGaussian() * 0.2 + (d == i % 8 ? 3 : 0)); sum += v[d] * v[d]; }
            for (int d = 0; d < v.length; d++) v[d] /= (float) Math.sqrt(sum);
            String id = String.format("r%04d", i);
            vectors.put(id, v);
            source.guide(id, i % 3 == 0 ? "pdf" : "guide");
        }
        var binding = new VectorIndex.Binding(source.binding(), source.runtimeFingerprint(), "embedding", 32, VectorIndex.RECIPE);
        java.util.function.BiFunction<KnowledgeRecord, List<DocumentationPayload.Section>, List<VectorIndex.Entry>> entries = (record, sections) ->
                List.of(new VectorIndex.Entry(new EmbeddingPassage("s", "text", "e", record.id()), vectors.get(record.id())));
        // One thread, then 4000 records in slices on several threads, merged by Lucene's merge workers.
        for (boolean threads : new boolean[] {false, true}) {
        Path path = temp.resolve(threads ? "exact-threads" : "exact");
        if (threads) LuceneVectorIndex.build(path, source, binding, () -> source, reader -> entries);
        else LuceneVectorIndex.build(path, source, binding, entries);
        try (var directory = org.apache.lucene.store.FSDirectory.open(path); var reader = org.apache.lucene.index.DirectoryReader.open(directory)) {
            assertEquals(1, reader.leaves().size(), "one segment");
            var ids = new ArrayList<String>();
            for (int d = 0; d < reader.maxDoc(); d++) ids.add(reader.storedFields().document(d).get("id"));
            assertEquals(new ArrayList<>(vectors.keySet()), ids, "documents in ID order");
        }
        try (var index = new LuceneVectorIndex(path, binding)) {
            for (String query : List.of("r0000", "r0777", "r3999")) for (String kind : List.of("", "pdf")) {
                float[] target = vectors.get(query);
                var expected = vectors.keySet().stream().filter(id -> kind.isEmpty() || Integer.parseInt(id.substring(1)) % 3 == 0)
                        .sorted(Comparator.comparingDouble((String id) -> -dot(target, vectors.get(id)))).limit(100).toList();
                var found = index.search(new VectorIndex.Query(target, 100, kind.isEmpty() ? Map.of() : Map.of("sourceKind", kind))).hits();
                assertEquals(new HashSet<>(expected), new HashSet<>(found.stream().map(VectorIndex.Hit::recordId).toList()));
                if (kind.isEmpty()) assertEquals(query, found.getFirst().recordId());
            }
        }
        }
        try (var left = Files.list(temp)) { assertEquals(Set.of(temp.resolve("exact"), temp.resolve("exact-threads")), Set.copyOf(left.toList()), "slice folders are removed"); }
    }
    private static double dot(float[] a, float[] b) { double sum = 0; for (int i = 0; i < a.length; i++) sum += (double) a[i] * b[i]; return sum; }

    @Test void mismatchedBindingAndInvalidVectorsAreRefused() throws Exception {
        var source = new Source();
        Path path = manyPassages(source);
        for (var foreign : List.of(
                new VectorIndex.Binding(source.binding(), "runtime", "other", 2, VectorIndex.RECIPE),
                new VectorIndex.Binding(source.binding(), "runtime", "embedding", 3, VectorIndex.RECIPE),
                new VectorIndex.Binding(new SymbolSourceBinding("1", "other", "a".repeat(64)), "runtime", "embedding", 2, VectorIndex.RECIPE)))
            assertTrue(assertThrows(IllegalStateException.class, () -> new LuceneVectorIndex(path, foreign)).getMessage().startsWith("VECTOR_INDEX_UNAVAILABLE"));
        assertThrows(IllegalArgumentException.class, () -> LuceneVectorIndex.build(temp.resolve("bad"), source, binding(source),
                (r, s) -> List.of(new VectorIndex.Entry(new EmbeddingPassage("s", "text", "x", "x"), new float[] {1, 1}))));
        try (var index = new LuceneVectorIndex(path, binding(source))) {
            assertThrows(IllegalArgumentException.class, () -> index.search(new VectorIndex.Query(new float[] {1}, 5, Map.of())));
            assertThrows(IllegalArgumentException.class, () -> index.search(new VectorIndex.Query(new float[] {Float.NaN, 0}, 5, Map.of())));
        }
        try (var files = Files.list(path)) {
            Path vectors = files.max(Comparator.comparingLong(f -> f.toFile().length())).orElseThrow();
            byte[] bytes = Files.readAllBytes(vectors); bytes[bytes.length / 2] ^= 1; Files.write(vectors, bytes);
        }
        assertThrows(RuntimeException.class, () -> { try (var index = new LuceneVectorIndex(path, binding(source))) { index.verifyIntegrity(); } });
    }
}
