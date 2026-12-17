package com.luciadmcp.knowledge.retrieval;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteCatalogStore;
import com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource;
import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.retrieval.CitedRetrieval.Mode;
import com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex;
import com.luciadmcp.knowledge.search.lucene.LuceneVectorIndex;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Reranking after fusion, with a fake model whose score is written in each record's text as "s=N". */
class RerankedRetrievalTest {
    private static final byte[] KEY = new byte[32];
    private static final String SDK = CitedRetrievalTest.SDK;
    private static final Pattern SCORE = Pattern.compile("s=(\\d+)"), ANGLE = Pattern.compile("@(\\d+)");
    @TempDir Path temp;
    private SqliteSymbolSource source;
    private LuceneLexicalIndex lexical;
    private LuceneVectorIndex vectors;
    private final Map<String, String> ids = new HashMap<>();

    /** Scores each passage by its "s=N"; records every passage it saw. */
    private static final class Fake implements Reranker {
        final String hash;
        final List<String> seen = Collections.synchronizedList(new ArrayList<>());
        RuntimeException failure;
        boolean wrongLength;
        long sleepMillis;
        Fake(String hash) { this.hash = hash; }
        public String modelHash() { return hash; }
        public float[] score(String query, List<String> passages) {
            assertTrue(passages.size() <= CitedRetrieval.RERANK_BATCH);
            seen.addAll(passages);
            if (sleepMillis > 0) try { Thread.sleep(sleepMillis); } catch (InterruptedException e) { throw new IllegalStateException(e); }
            if (failure != null) throw failure;
            float[] scores = new float[passages.size() + (wrongLength ? 1 : 0)];
            for (int i = 0; i < passages.size(); i++) {
                var m = SCORE.matcher(passages.get(i));
                assertTrue(m.find(), passages.get(i));
                scores[i] = Integer.parseInt(m.group(1));
            }
            return scores;
        }
        public void close() { }
    }

    private static float[] vector(String text) {
        var at = ANGLE.matcher(text);
        double angle = at.find() ? Integer.parseInt(at.group(1)) / 1000.0 : 0;
        return new float[] {(float) Math.cos(angle), (float) Math.sin(angle)};
    }

    private static Embedder embedder(EmbeddingFingerprint fingerprint) {
        return new Embedder() {
            public EmbeddingFingerprint.Model model() { return fingerprint.model(); }
            public float[] embed(String text, Role role) { return vector(""); }
            public void close() { }
        };
    }

    /** Each record has one block; records named in {@code signatureOnly} have only a signature, so no passage. */
    private void open(Map<String, String> texts, Set<String> signatureOnly) {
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
                String label = signatureOnly.contains(name) ? "signature" : "description";
                store.putDocumented(tuple, record, CitedRetrievalTest.payload(id, List.of(new DocumentationPayload.Section("body", "Documentation", locator,
                        List.of(new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, label, text, List.of()))))));
            });
        }
        source = new SqliteSymbolSource(path);
        LuceneLexicalIndex.build(temp.resolve("lexical"), source);
        lexical = new LuceneLexicalIndex(temp.resolve("lexical"), LexicalIndex.Binding.of(source));
        var binding = VectorIndex.Binding.of(source, HybridRetrievalTest.fingerprint("a"));
        LuceneVectorIndex.build(temp.resolve("vectors"), source, binding, (record, sections) -> {
            var block = sections.getFirst().blocks().getFirst();
            return block.text().contains("@") ? List.of(new VectorIndex.Entry(new EmbeddingPassage("body", block.label(), block.text(), block.text()), vector(block.text()))) : List.of();
        });
        vectors = new LuceneVectorIndex(temp.resolve("vectors"), binding);
    }

    @AfterEach void close() { if (vectors != null) { vectors.close(); lexical.close(); source.close(); } }

    private CitedRetrieval service(Optional<Reranker> reranker) {
        var fingerprint = HybridRetrievalTest.fingerprint("a");
        return new CitedRetrieval(source, source, lexical, Optional.of(new CitedRetrieval.Vectors(embedder(fingerprint), vectors, fingerprint)), reranker, KEY);
    }
    private static CitedRetrieval.Request request(String text, int page, String cursor, Mode mode) {
        return new CitedRetrieval.Request(text, Map.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                new CitedRetrieval.Limits(1000, 5000, 5000, page, 1_048_576), cursor, mode);
    }
    private List<String> names(CitedRetrieval.Page page) { return page.items().stream().map(i -> ids.get(i.record().id())).toList(); }
    private static int score(String text) { var m = SCORE.matcher(text); return m.find() ? Integer.parseInt(m.group(1)) : -1; }

    /** The rule of the spec, applied to a fused order; names without a score keep their places. */
    private static List<String> expected(List<String> fused, Map<String, String> texts, int pinned) {
        var window = fused.subList(pinned, Math.min(fused.size(), pinned + CitedRetrieval.RERANK_WINDOW));
        var scored = new ArrayList<Integer>();
        for (int i = 0; i < window.size(); i++) if (score(texts.get(window.get(i))) >= 0) scored.add(i);
        var byModel = new ArrayList<>(scored);
        byModel.sort(Comparator.comparing((Integer i) -> -score(texts.get(window.get(i)))).thenComparing(i -> i));
        var fusion = new HashMap<Integer, Double>();
        for (int r = 0; r < byModel.size(); r++) fusion.put(byModel.get(r), 1d / (61 + byModel.get(r)) + 1d / (61 + r));
        var order = new ArrayList<>(scored);
        order.sort(Comparator.comparing((Integer i) -> -fusion.get(i)).thenComparing(i -> i));
        var out = new ArrayList<>(fused.subList(0, pinned));
        var next = order.iterator();
        for (int i = 0; i < window.size(); i++) out.add(window.get(scored.contains(i) ? next.next() : i));
        out.addAll(fused.subList(pinned + window.size(), fused.size()));
        return out;
    }

    /** 40 records that all match "labelling" by keyword and by vector; the model prefers the ones fusion ranks low. */
    private static Map<String, String> corpus() {
        var texts = new LinkedHashMap<String, String>();
        for (int i = 0; i < 40; i++) texts.put("Item" + i, "labelling " + "item ".repeat(i % 5) + "s=" + (100 + i) + " @" + (40 - i) * 10);
        return texts;
    }

    @Test void reordersTheTopThirtyByFusingTheModelRankWithTheFusedRank() {
        var texts = corpus();
        open(texts, Set.of());
        var off = service(Optional.empty()).search(request("labelling", 50, "", Mode.HYBRID));
        var fake = new Fake("m1");
        var on = service(Optional.of(fake)).search(request("labelling", 50, "", Mode.HYBRID));
        assertEquals(40, names(off).size());
        assertEquals(expected(names(off), texts, 0), names(on));
        assertNotEquals(names(off), names(on));
        assertEquals(names(off).subList(30, 40), names(on).subList(30, 40), "later hits keep their order");
        assertEquals(30, fake.seen.size(), "one matched passage per candidate in the window");
        // Matched-by, snippets, scores and counts are those of the fused hit.
        var before = new HashMap<String, CitedRetrieval.Item>();
        off.items().forEach(i -> before.put(i.record().id(), i));
        for (var item : on.items()) assertEquals(before.get(item.record().id()), item);
        assertEquals(off.matchedCount(), on.matchedCount());
        assertEquals(off.reason(), on.reason());
    }

    @Test void smallCaseFollowsTheRuleWithTiesByFusedRank() {
        // Fused order A, B, C; the model reverses it. A: 1/61+1/63, B: 2/62, C: 1/63+1/61; A and C tie, A was first.
        var texts = new LinkedHashMap<String, String>();
        texts.put("A", "labelling labelling labelling s=1 @10");
        texts.put("B", "labelling labelling s=2 @20");
        texts.put("C", "labelling s=3 @30");
        open(texts, Set.of());
        assertEquals(List.of("A", "B", "C"), names(service(Optional.empty()).search(request("labelling", 10, "", Mode.HYBRID))));
        assertEquals(List.of("A", "C", "B"), names(service(Optional.of(new Fake("m"))).search(request("labelling", 10, "", Mode.HYBRID))));
    }

    @Test void exactSymbolStaysFirstAndUnscored() {
        var texts = corpus();
        open(texts, Set.of());
        var fake = new Fake("m");
        var on = service(Optional.of(fake)).search(request("p.Item7", 50, "", Mode.HYBRID));
        var off = service(Optional.empty()).search(request("p.Item7", 50, "", Mode.HYBRID));
        assertEquals("Item7", names(on).getFirst());
        assertTrue(on.items().getFirst().exactIdentity());
        assertTrue(fake.seen.stream().noneMatch(p -> p.contains("s=107 ")), "the exact hit is not scored");
        assertEquals(expected(names(off), texts, 1), names(on));
    }

    @Test void offIsIdenticalAndKeywordModeIsNeverScored() {
        var texts = corpus();
        open(texts, Set.of());
        var fake = new Fake("m");
        var fingerprint = HybridRetrievalTest.fingerprint("a");
        var before = new CitedRetrieval(source, source, lexical, Optional.of(new CitedRetrieval.Vectors(embedder(fingerprint), vectors, fingerprint)), KEY);
        for (String query : List.of("labelling", "p.Item3", "absent"))
            assertEquals(before.search(request(query, 10, "", Mode.HYBRID)), service(Optional.empty()).search(request(query, 10, "", Mode.HYBRID)));
        for (String query : List.of("labelling", "p.Item3", ""))
            assertEquals(before.search(request(query, 10, "", Mode.LEXICAL)), service(Optional.of(fake)).search(request(query, 10, "", Mode.LEXICAL)), query);
        // An empty query (browse) is never scored either.
        assertEquals(before.search(request("", 10, "", Mode.HYBRID)), service(Optional.of(fake)).search(request("", 10, "", Mode.HYBRID)));
        assertEquals(List.of(), fake.seen);
    }

    @Test void hitWithoutPassageKeepsItsFusedRankUnscored() {
        var texts = corpus();
        open(texts, Set.of("Item37", "Item30"));
        var off = names(service(Optional.empty()).search(request("labelling", 50, "", Mode.HYBRID)));
        var fake = new Fake("m");
        var on = names(service(Optional.of(fake)).search(request("labelling", 50, "", Mode.HYBRID)));
        for (String name : List.of("Item37", "Item30")) {
            assertTrue(off.indexOf(name) < 30, name + " must be in the window for this test");
            assertEquals(off.indexOf(name), on.indexOf(name), name);
        }
        var unscored = new HashMap<>(texts);
        unscored.put("Item37", "no score");
        unscored.put("Item30", "no score");
        assertEquals(expected(off, unscored, 0), on);
        assertTrue(fake.seen.stream().noneMatch(p -> p.contains("s=137 ") || p.contains("s=130 ")));
    }

    @Test void pagesKeepTheRerankedOrderAndTokensAreBoundToTheModel() {
        open(corpus(), Set.of());
        var reranked = service(Optional.of(new Fake("m1")));
        var all = names(reranked.search(request("labelling", 50, "", Mode.HYBRID)));
        var paged = new ArrayList<String>();
        String cursor = "";
        do {
            var page = reranked.search(request("labelling", 7, cursor, Mode.HYBRID));
            paged.addAll(names(page));
            cursor = page.continuation();
        } while (!cursor.isEmpty());
        assertEquals(all, paged);
        String token = reranked.search(request("labelling", 7, "", Mode.HYBRID)).continuation();
        assertFalse(token.isEmpty());
        for (var other : List.of(service(Optional.of(new Fake("m2"))), service(Optional.empty())))
            assertEquals(CitedRetrieval.Failure.INVALID_CONTINUATION, assertThrows(CitedRetrieval.RetrievalException.class,
                    () -> other.search(request("labelling", 7, token, Mode.HYBRID))).failure());
        // A keyword-only token does not depend on the reranker.
        String keyword = service(Optional.empty()).search(request("labelling", 7, "", Mode.LEXICAL)).continuation();
        assertFalse(keyword.isEmpty());
        assertEquals(service(Optional.empty()).search(request("labelling", 7, keyword, Mode.LEXICAL)), reranked.search(request("labelling", 7, keyword, Mode.LEXICAL)));
    }

    @Test void scoringFailureKeepsTheFusedOrder() {
        open(corpus(), Set.of());
        var off = service(Optional.empty()).search(request("labelling", 50, "", Mode.HYBRID));
        var thrown = new Fake("m");
        thrown.failure = new IllegalStateException("RERANK_FAILED: broken");
        var wrong = new Fake("m");
        wrong.wrongLength = true;
        for (var fake : List.of(thrown, wrong)) {
            var on = service(Optional.of(fake)).search(request("labelling", 50, "", Mode.HYBRID));
            assertEquals(off.items(), on.items());
            assertFalse(fake.seen.isEmpty());
        }
    }

    @Test void aSlowModelStopsBeforeTheDeadlineAndTheFusedOrderIsServed() {
        open(corpus(), Set.of());
        var limits = new CitedRetrieval.Limits(1000, 5000, 2000, 50, 1_048_576);
        var request = new CitedRetrieval.Request("labelling", Map.of(), Optional.empty(), Optional.empty(), Optional.empty(), limits, "", Mode.HYBRID);
        var off = service(Optional.empty()).search(request);
        // 30 passages make two batches. The first takes 900 ms; a second as long would end after the 1,600 ms mark
        // (the last fifth of 2,000 ms is kept for page assembly), so it is not started.
        var slow = new Fake("m");
        slow.sleepMillis = 900;
        var on = service(Optional.of(slow)).search(request);
        assertEquals(CitedRetrieval.RERANK_BATCH, slow.seen.size(), "only the first batch was scored");
        assertEquals(off.items(), on.items());
        assertEquals(off.reason(), on.reason());
        // A first batch that runs into the reserve still leaves time to assemble the page; no second batch starts.
        var slower = new Fake("m");
        slower.sleepMillis = 1700;
        assertEquals(off.items(), service(Optional.of(slower)).search(request).items());
        assertEquals(CitedRetrieval.RERANK_BATCH, slower.seen.size());
    }

    private static CitedRetrieval.Request timed(int millis, int page, String cursor) {
        return new CitedRetrieval.Request("labelling", Map.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                new CitedRetrieval.Limits(1000, 5000, millis, page, 1_048_576), cursor, Mode.HYBRID);
    }

    /** The corpus plus {@code kw} keyword-only records (no vector) and {@code vec} vector-only ones (no query word). */
    private static Map<String, String> withHidden(int kw, int vec) {
        var texts = corpus();
        for (int i = 0; i < kw; i++) texts.put("Kw" + i, "labelling labelling labelling labelling s=" + (500 + i));
        for (int i = 0; i < vec; i++) texts.put("Vec" + i, "other words s=" + (600 + i) + " @" + (i + 1));
        return texts;
    }

    @Test void aKeywordOnlyRecordFusedBelowThirtyIsAlsoScoredAndMovesUp() {
        var texts = withHidden(1, 0);
        open(texts, Set.of());
        var off = names(service(Optional.empty()).search(request("labelling", 50, "", Mode.HYBRID)));
        assertEquals(41, off.size());
        assertEquals("Kw0", off.getLast(), "fused last: it is in the keyword list only");
        var fake = new Fake("m");
        var on = names(service(Optional.of(fake)).search(request("labelling", 50, "", Mode.HYBRID)));
        assertEquals("Kw0", on.getFirst(), "keyword rank 1 and model rank 1");
        assertEquals(31, fake.seen.size(), "30 in the window and the added one");
        assertEquals(41, on.size());
        assertEquals(41, new HashSet<>(on).size(), "no record is listed twice");
        assertEquals(off.subList(30, 40), on.subList(31, 41), "the other hits below 30 keep their order");
    }

    @Test void aVectorOnlyRecordIsAddedToo() {
        open(withHidden(0, 1), Set.of());
        var on = names(service(Optional.of(new Fake("m"))).search(request("labelling", 50, "", Mode.HYBRID)));
        assertEquals("Vec0", on.getFirst());
        assertEquals(41, new HashSet<>(on).size());
    }

    @Test void aRecordAlreadyInTheTopThirtyIsNotScoredTwice() {
        var texts = corpus();
        open(texts, Set.of());
        var fake = new Fake("m");
        service(Optional.of(fake)).search(request("labelling", 50, "", Mode.HYBRID));
        assertEquals(30, fake.seen.size());
        assertEquals(30, new HashSet<>(fake.seen).size());
    }

    @Test void anAddedRecordWithoutPassageIsNotAdded() {
        open(withHidden(1, 0), Set.of("Kw0"));
        var off = names(service(Optional.empty()).search(request("labelling", 50, "", Mode.HYBRID)));
        var fake = new Fake("m");
        var on = names(service(Optional.of(fake)).search(request("labelling", 50, "", Mode.HYBRID)));
        assertEquals(30, fake.seen.size());
        assertEquals(off.indexOf("Kw0"), on.indexOf("Kw0"), "it stays at its fused place");
    }

    @Test void candidatesAreCappedAtFiftyAndExactHitsAreNotAdded() {
        var texts = withHidden(10, 10);
        open(texts, Set.of());
        var off = names(service(Optional.empty()).search(request("labelling", 50, "", Mode.HYBRID)));
        var fake = new Fake("m");
        var on = names(service(Optional.of(fake)).search(request("labelling", 50, "", Mode.HYBRID)));
        assertEquals(50, fake.seen.size(), "30 + 10 keyword + 10 vector");
        assertEquals(off.size(), on.size());
        assertEquals(off.size(), new HashSet<>(on).size());
        // The reranked block holds the scored candidates; the model prefers the highest "s=", so a Vec (s=6xx) leads.
        assertTrue(on.getFirst().startsWith("Vec"), on.getFirst());
        // An exact symbol that is also in a list stays first and is not scored again.
        var exactFake = new Fake("m");
        var exact = names(service(Optional.of(exactFake)).search(request("p.Kw3", 50, "", Mode.HYBRID)));
        assertEquals("Kw3", exact.getFirst());
        assertTrue(exactFake.seen.stream().noneMatch(p -> p.contains("s=503")), "the exact hit is not scored");
    }

    @Test void aStopAfterTheTopThirtyAreScoredKeepsThemAndReturnsLaterAddedRecordsToTheirPlaces() {
        open(withHidden(10, 10), Set.of());
        var off = names(service(Optional.empty()).search(timed(2000, 50, "")));
        var slow = new Fake("m");
        slow.sleepMillis = 600;
        var page = service(Optional.of(slow)).search(timed(2000, 50, ""));
        var on = names(page);
        // 50 passages make four batches; the third would end after the 1,600 ms mark, so two batches (32 passages) ran:
        // the 30 window passages and the first two added candidates.
        assertEquals(32, slow.seen.size());
        var added = off.subList(30, off.size()).stream().filter(n -> !n.startsWith("Item")).toList();
        assertEquals(10, added.size(), "a page holds 50 hits, so the last ten fused hits are on page two");
        var scored = new HashSet<>(off.subList(0, 30));
        scored.addAll(added.subList(0, 2));
        assertEquals(scored, new HashSet<>(on.subList(0, 32)));
        var rest = new ArrayList<>(off.subList(30, off.size()));
        rest.removeAll(added.subList(0, 2));
        assertEquals(rest.subList(0, on.size() - 32), on.subList(32, on.size()), "added candidates not scored are back in their fused places");
        assertEquals("", page.continuation(), "a stopped rerank issues no continuation");
    }

    @Test void aStoppedOrFailedRerankIssuesNoContinuation() {
        open(corpus(), Set.of());
        var off = service(Optional.empty()).search(timed(2000, 7, ""));
        assertFalse(off.continuation().isEmpty());
        var slow = new Fake("m");
        slow.sleepMillis = 900;
        var stopped = service(Optional.of(slow)).search(timed(2000, 7, ""));
        assertEquals(CitedRetrieval.RERANK_BATCH, slow.seen.size(), "stopped after the first batch");
        assertEquals(off.items(), stopped.items());
        assertEquals("", stopped.continuation(), "another page could be ordered differently");
        var broken = new Fake("m");
        broken.failure = new IllegalStateException("RERANK_FAILED: broken");
        var failed = service(Optional.of(broken)).search(timed(2000, 7, ""));
        assertEquals(off.items(), failed.items());
        assertEquals("", failed.continuation());
    }

    @Test void pageTwoContinuesTheRerankedOrderOfPageOne() {
        open(corpus(), Set.of());
        var reranked = service(Optional.of(new Fake("m")));
        var all = names(reranked.search(request("labelling", 50, "", Mode.HYBRID)));
        assertNotEquals(names(service(Optional.empty()).search(request("labelling", 50, "", Mode.HYBRID))).subList(0, 14), all.subList(0, 14));
        var first = reranked.search(request("labelling", 7, "", Mode.HYBRID));
        assertFalse(first.continuation().isEmpty());
        var second = reranked.search(request("labelling", 7, first.continuation(), Mode.HYBRID));
        var both = new ArrayList<>(names(first));
        both.addAll(names(second));
        assertEquals(all.subList(0, 14), both);
    }

    @Test void anEarlierSlowRequestMakesTheNextSkipRerankingInsteadOfFailing() {
        open(corpus(), Set.of());
        var slow = new Fake("m");
        slow.sleepMillis = 1300;
        var service = service(Optional.of(slow));
        // 3 s limit: the first batch takes 1.3 s; a second would end after the 2.4 s mark, so it is not started.
        service.search(timed(3000, 50, ""));
        assertEquals(CitedRetrieval.RERANK_BATCH, slow.seen.size());
        // 1 s limit: without the earlier estimate the first batch would start and run past the deadline.
        var next = service.search(timed(1000, 50, ""));
        assertEquals(CitedRetrieval.RERANK_BATCH, slow.seen.size(), "no batch was started");
        assertEquals(service(Optional.empty()).search(timed(1000, 50, "")).items(), next.items());
        // The skip halved the estimate (1.3 s to 0.65 s), so once the model is fast again reranking resumes.
        slow.sleepMillis = 0;
        service.search(timed(1000, 50, ""));
        assertTrue(slow.seen.size() > CitedRetrieval.RERANK_BATCH, "reranking resumed");
    }

    @Test void concurrentSearchesMatchSerialOnes() throws Exception {
        open(corpus(), Set.of());
        var service = service(Optional.of(new Fake("m")));
        var queries = List.of("labelling", "p.Item3", "p.Item11", "labelling");
        var serial = new ArrayList<List<String>>();
        for (String q : queries) serial.add(names(service.search(request(q, 50, "", Mode.HYBRID))));
        var pool = Executors.newFixedThreadPool(4);
        try {
            for (int round = 0; round < 5; round++) {
                var futures = new ArrayList<Future<List<String>>>();
                for (String q : queries) futures.add(pool.submit(() -> names(service.search(request(q, 50, "", Mode.HYBRID)))));
                for (int i = 0; i < queries.size(); i++) assertEquals(serial.get(i), futures.get(i).get(30, TimeUnit.SECONDS));
            }
        } finally { pool.shutdownNow(); }
    }
}
