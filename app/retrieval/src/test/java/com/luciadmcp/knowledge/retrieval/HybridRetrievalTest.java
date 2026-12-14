package com.luciadmcp.knowledge.retrieval;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteCatalogStore;
import com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource;
import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.retrieval.CitedRetrieval.Matched;
import com.luciadmcp.knowledge.retrieval.CitedRetrieval.Mode;
import com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex;
import com.luciadmcp.knowledge.search.lucene.LuceneVectorIndex;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HybridRetrievalTest {
    private static final byte[] KEY = new byte[32];
    private static final String SDK = CitedRetrievalTest.SDK;
    @TempDir Path temp;
    private SqliteSymbolSource source;
    private LuceneLexicalIndex lexical;
    private LuceneVectorIndex vectors;
    private final Map<String, String> ids = new HashMap<>();

    /** Places text on the unit circle: the number after "@" is its angle in thousandths. Queries sit at zero. */
    private static float[] vector(String text) {
        var at = java.util.regex.Pattern.compile("@(\\d+)").matcher(text);
        double angle = at.find() ? Integer.parseInt(at.group(1)) / 1000.0 : 0;
        return new float[] {(float) Math.cos(angle), (float) Math.sin(angle)};
    }

    static EmbeddingFingerprint fingerprint(String model) {
        var space = new EmbeddingFingerprint.Model(ContentHashes.digest("test", List.of(model)), "b".repeat(64), "fake", 2);
        return new EmbeddingFingerprint(space, new EmbeddingFingerprint.Producer(EmbeddingFingerprint.Runtime.ONNX, "fake",
                space.modelDigest(), "1", "c".repeat(64)), 1);
    }

    private static Embedder embedder(EmbeddingFingerprint fingerprint) {
        return new Embedder() {
            public EmbeddingFingerprint.Model model() { return fingerprint.model(); }
            public float[] embed(String text, Role role) { assertEquals(Role.QUERY, role); return vector(""); }
            public void close() { }
        };
    }

    private void open(Map<String, String> texts) {
        Path path = temp.resolve("source.sqlite");
        try (var store = new SqliteCatalogStore(path); var graph = new com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore(path)) {
            store.bindManifest(new IndexManifest(CitedRetrievalTest.BUILD, SDK, "synthetic"));
            texts.forEach((name, text) -> {
                String owner = "p." + name;
                var tuple = new CatalogRecord(SDK, owner, "TYPE", owner, name, "p/" + name + ".html", "");
                String id = IdentityFields.recordId(tuple);
                ids.put(id, name);
                var locator = new SourceLocator(SourceLocator.Kind.SOURCE, tuple.relativePath(), Optional.empty(), "");
                var record = new KnowledgeRecord(id, SDK, KnowledgeRecord.RecordType.API, KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT,
                        Optional.of(SymbolCoordinate.from(tuple)), locator, CitedRetrievalTest.governance(),
                        new KnowledgeRecord.Applicability("LuciadLightspeed", List.of(SDK), List.of()));
                store.putDocumented(tuple, record, CitedRetrievalTest.payload(id, List.of(new DocumentationPayload.Section("body", "Documentation", locator,
                        List.of(new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, "description", text, List.of()))))));
            });
        }
        source = new SqliteSymbolSource(path);
        LuceneLexicalIndex.build(temp.resolve("lexical"), source);
        lexical = new LuceneLexicalIndex(temp.resolve("lexical"), LexicalIndex.Binding.of(source));
        var binding = VectorIndex.Binding.of(source, fingerprint("a"));
        LuceneVectorIndex.build(temp.resolve("vectors"), source, binding, (record, sections) -> {
            String text = sections.getFirst().blocks().getFirst().text();
            return text.contains("@") ? List.of(new VectorIndex.Entry(new EmbeddingPassage("body", "description", text, text), vector(text))) : List.of();
        });
        vectors = new LuceneVectorIndex(temp.resolve("vectors"), binding);
    }

    @AfterEach void close() { if (vectors != null) { vectors.close(); lexical.close(); source.close(); } }

    private CitedRetrieval hybrid() {
        return new CitedRetrieval(source, source, lexical, Optional.of(new CitedRetrieval.Vectors(embedder(fingerprint("a")), vectors, fingerprint("a"))), KEY);
    }
    private CitedRetrieval keyword() { return new CitedRetrieval(source, source, lexical, KEY); }
    private static CitedRetrieval.Request request(String text, int page, String cursor, Mode mode, Map<String, String> filters) {
        return new CitedRetrieval.Request(text, filters, Optional.empty(), Optional.empty(), Optional.empty(),
                new CitedRetrieval.Limits(1000, 5000, 5000, page, 1_048_576), cursor, mode);
    }
    private List<String> names(CitedRetrieval.Page page) { return page.items().stream().map(i -> ids.get(i.record().id())).toList(); }

    private static Map<String, String> corpus() {
        var texts = new LinkedHashMap<String, String>();
        texts.put("Both", "labelling shapes @10");
        texts.put("NearOnly", "annotation text placement @5");
        texts.put("KeywordOnly", "labelling labelling labelling");
        texts.put("Far", "unrelated terrain @1500");
        return texts;
    }

    @Test void fusesOneListAndReportsWhichSearchFoundEachRecord() {
        open(corpus());
        var page = hybrid().search(request("labelling", 10, "", Mode.HYBRID, Map.of()));
        var matched = new HashMap<String, Matched>();
        page.items().forEach(i -> assertNull(matched.put(ids.get(i.record().id()), i.matched())));
        assertEquals(Map.of("Both", Matched.LEXICAL_AND_VECTOR, "NearOnly", Matched.VECTOR, "KeywordOnly", Matched.LEXICAL, "Far", Matched.VECTOR), matched);
        assertEquals("Both", names(page).getFirst());
        // Both: 1/62 + 1/62. NearOnly and KeywordOnly: 1/61 each, tied by record ID. Far: 1/63.
        assertEquals((float) (2d / 62), page.items().getFirst().score(), 1e-6);
        assertEquals("Far", names(page).getLast());
        assertTrue(page.items().get(1).record().id().compareTo(page.items().get(2).record().id()) < 0);
        assertEquals(CitedRetrieval.CountRelation.EXACT, page.countRelation());
        page.items().forEach(i -> assertEquals(i.record().locator(), i.locator()));
    }

    @Test void exactSymbolStaysFirst() {
        var texts = corpus();
        texts.put("Exact", "nothing relevant @3000");
        open(texts);
        for (String name : List.of("p.Exact", "Exact")) {
            var page = hybrid().search(request(name, 10, "", Mode.HYBRID, Map.of()));
            assertEquals("Exact", names(page).getFirst(), name);
            assertTrue(page.items().getFirst().exactIdentity(), name);
            assertTrue(page.items().size() > 1, "fused hits follow");
        }
    }

    @Test void exactNameInASentenceStaysFirst() {
        var texts = corpus();
        texts.put("ExactName", "nothing relevant @3000");
        open(texts);
        var page = hybrid().search(request("labelling shapes, see ExactName", 10, "", Mode.HYBRID, Map.of()));
        assertEquals("ExactName", names(page).getFirst());
        assertTrue(page.items().getFirst().exactIdentity());
        assertEquals("Both", names(page).get(1), "fused order follows");
    }

    @Test void keywordModeIsUnchangedByVectors() {
        open(corpus());
        for (String text : List.of("labelling", "p.Both", "terrain", "absent"))
            assertEquals(keyword().search(new CitedRetrieval.Request(text)), hybrid().search(new CitedRetrieval.Request(text)));
    }

    @Test void hybridWithoutVectorsIsRefused() {
        open(corpus());
        assertFalse(keyword().hybrid());
        var failure = assertThrows(CitedRetrieval.RetrievalException.class, () -> keyword().search(request("labelling", 10, "", Mode.HYBRID, Map.of())));
        assertEquals(CitedRetrieval.Failure.CAPABILITY_UNAVAILABLE, failure.failure());
    }

    @Test void differentEmbeddingSettingsAreRefusedBeforeAnySearch() {
        open(corpus());
        for (var vectors : List.of(new CitedRetrieval.Vectors(embedder(fingerprint("b")), this.vectors, fingerprint("a")),
                new CitedRetrieval.Vectors(embedder(fingerprint("b")), this.vectors, fingerprint("b")))) {
            var failure = assertThrows(CitedRetrieval.RetrievalException.class,
                    () -> new CitedRetrieval(source, source, lexical, Optional.of(vectors), KEY));
            assertEquals(CitedRetrieval.Failure.SOURCE_MISMATCH, failure.failure());
        }
    }

    @Test void filtersAndGovernanceApplyToBothLists() {
        open(corpus());
        var types = hybrid().search(request("labelling", 10, "", Mode.HYBRID, Map.of("elementKind", "METHOD")));
        assertTrue(types.items().isEmpty());
        assertEquals(CitedRetrieval.Outcome.FILTERED_CONTENT, types.outcome());
        assertTrue(hybrid().search(request("labelling", 10, "", Mode.HYBRID, Map.of("knowledgeKind", "CANDIDATE_LEARNING"))).items().isEmpty());
        var seen = new ArrayList<Map<String, String>>();
        var recording = new VectorIndex() {
            public Binding binding() { return vectors.binding(); }
            public Page search(Query query) { seen.add(query.filters()); return vectors.search(query); }
            public void close() { }
        };
        new CitedRetrieval(source, source, lexical, Optional.of(new CitedRetrieval.Vectors(embedder(fingerprint("a")), recording, fingerprint("a"))), KEY)
                .search(request("labelling", 10, "", Mode.HYBRID, Map.of("knowledgeKind", "AUTHORITATIVE_FACT")));
        assertEquals(List.of(Map.of("knowledgeKind", "AUTHORITATIVE_FACT", "approval", "APPROVED")), seen);
    }

    @Test void vectorHitsMustBeCitable() {
        open(corpus());
        var forged = new VectorIndex() {
            public Binding binding() { return vectors.binding(); }
            public Page search(Query query) {
                String id = ids.entrySet().stream().filter(e -> e.getValue().equals("Far")).findFirst().orElseThrow().getKey();
                return new Page(binding(), List.of(new Hit(id, 1, "body", "description", "text that is not in the section")), true);
            }
            public void close() { }
        };
        var service = new CitedRetrieval(source, source, lexical, Optional.of(new CitedRetrieval.Vectors(embedder(fingerprint("a")), forged, fingerprint("a"))), KEY);
        assertEquals(CitedRetrieval.Failure.INVALID_CONTENT, assertThrows(CitedRetrieval.RetrievalException.class,
                () -> service.search(request("labelling", 10, "", Mode.HYBRID, Map.of()))).failure());
    }

    @Test void fusedListStaysWithinTheCandidateLimit() {
        open(corpus());
        // Keyword search finds two records and vector search three; together four.
        for (int candidates : new int[] {3, 4}) {
            var page = hybrid().search(limited("labelling", candidates, 10, ""));
            boolean cut = candidates == 3;
            assertEquals(candidates, page.items().size());
            assertEquals(candidates, page.candidatesExamined());
            assertEquals(cut ? "CANDIDATE_WINDOW_EXHAUSTED" : "COMPLETE", page.reason());
            assertEquals(cut ? CitedRetrieval.CountRelation.LOWER_BOUND : CitedRetrieval.CountRelation.EXACT, page.countRelation());
            assertEquals(cut, page.truncated());
            assertEquals("", page.continuation());
            assertFalse(cut && names(page).contains("Far"), "the lowest-ranked record is the one cut");
        }
        // The bound holds across pages.
        var all = new ArrayList<String>();
        String cursor = "";
        do {
            var page = hybrid().search(limited("labelling", 3, 2, cursor));
            all.addAll(names(page));
            assertEquals(3, page.candidatesExamined());
            cursor = page.continuation();
            assertEquals(cursor.isEmpty() ? "CANDIDATE_WINDOW_EXHAUSTED" : "PAGE_LIMIT", page.reason());
        } while (!cursor.isEmpty());
        assertEquals(3, new HashSet<>(all).size());
        assertEquals(3, all.size());
    }
    private static CitedRetrieval.Request limited(String text, int candidates, int page, String cursor) {
        return new CitedRetrieval.Request(text, Map.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                new CitedRetrieval.Limits(candidates, 5000, 5000, page, 1_048_576), cursor, Mode.HYBRID);
    }

    @Test void pagesAreStableAndTokensAreBoundToTheEmbedding() {
        var texts = new LinkedHashMap<String, String>();
        for (int i = 0; i < 150; i++) texts.put("Item" + i, (i % 2 == 0 ? "labelling " : "other ") + "@" + (i + 1));
        open(texts);
        var all = new ArrayList<String>();
        String cursor = "";
        do {
            var page = hybrid().search(request("labelling", 50, cursor, Mode.HYBRID, Map.of()));
            all.addAll(names(page));
            cursor = page.continuation();
            if (cursor.isEmpty()) assertEquals("CANDIDATE_WINDOW_EXHAUSTED", page.reason());
            assertEquals(CitedRetrieval.CountRelation.LOWER_BOUND, page.countRelation());
        } while (!cursor.isEmpty());
        assertEquals(all.size(), new HashSet<>(all).size());
        assertTrue(all.size() > 100);
        String token = hybrid().search(request("labelling", 50, "", Mode.HYBRID, Map.of())).continuation();
        assertFalse(token.isEmpty());
        for (var stale : List.of(request("labelling", 50, token, Mode.LEXICAL, Map.of()), request("other", 50, token, Mode.HYBRID, Map.of())))
            assertEquals(CitedRetrieval.Failure.INVALID_CONTINUATION, assertThrows(CitedRetrieval.RetrievalException.class, () -> hybrid().search(stale)).failure());
        vectors.close();
        var binding = VectorIndex.Binding.of(source, fingerprint("b"));
        LuceneVectorIndex.build(temp.resolve("other"), source, binding, (r, s) -> List.of());
        vectors = new LuceneVectorIndex(temp.resolve("other"), binding);
        var rebuilt = new CitedRetrieval(source, source, lexical, Optional.of(new CitedRetrieval.Vectors(embedder(fingerprint("b")), vectors, fingerprint("b"))), KEY);
        assertEquals(CitedRetrieval.Failure.INVALID_CONTINUATION, assertThrows(CitedRetrieval.RetrievalException.class,
                () -> rebuilt.search(request("labelling", 50, token, Mode.HYBRID, Map.of()))).failure());
    }
}
