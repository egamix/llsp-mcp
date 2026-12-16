package com.luciadmcp.knowledge.cli.pipeline;

import static com.luciadmcp.knowledge.mcp.Wire.map;
import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.catalog.sqlite.*;
import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.mcp.ReadTools;
import com.luciadmcp.knowledge.mcp.Wire;
import com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A sample card lists its application's files; an example's card is linked (Work Item 5.9, part F). */
class ApplicationOutlineTest {
    @TempDir Path temp;
    static final String BUILD = "b-" + "a".repeat(64), SDK = "1";
    static final KnowledgeRecord.Governance GOV = new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED, "o", "p", "e");
    static final KnowledgeRecord.Applicability APP = new KnowledgeRecord.Applicability("LuciadLightspeed", List.of(SDK), List.of());

    private static void put(SqliteCatalogStore store, String id, KnowledgeRecord.RecordType type, String path, int first, int last, DocumentationPayload.Block... blocks) {
        var locator = new SourceLocator(SourceLocator.Kind.SOURCE, path, Optional.empty(), "", Optional.of(new SourceLocator.LineRange(first, last)), Optional.empty());
        var record = new KnowledgeRecord(id, SDK, type, KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT, Optional.empty(), locator, GOV, APP);
        var sections = List.of(new DocumentationPayload.Section("s0", "Section", locator, List.of(blocks)));
        store.putNarrative(record, new DocumentationPayload(id, "a".repeat(64), sections, ContentHashes.contentHash(DocumentationPayload.canonicalFields(sections))));
    }
    private static DocumentationPayload.Block para(String label, String text) { return new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, label, text, List.of()); }
    private static DocumentationPayload.Block code(String text) { return new DocumentationPayload.Block(DocumentationPayload.BlockKind.CODE, "source", text, List.of()); }

    static String example(String path, String type, String member) { return KnowledgeRecord.exampleId(SDK, path, type, member); }

    @Test void theCardListsItsFilesAndAnExampleLinksItsCard() {
        Path db = temp.resolve("catalog.sqlite"), lexical = temp.resolve("lexical");
        String card = KnowledgeRecord.guideId(SDK, "docs/samples.html", "samples.a.Main");
        String main = example("samples/a/Main.java", "samples.a.Main", ""), helper = example("samples/a/Helper.java", "samples.a.Helper", "");
        String run = example("samples/a/Main.java", "samples.a.Main", "run()");
        try (var store = new SqliteCatalogStore(db)) {
            store.bindManifest(IndexManifest.withDocumentation(BUILD, SDK, ContentHashes.runtimeFingerprint()));
            put(store, card, KnowledgeRecord.RecordType.GUIDE, "docs/samples.html", 2, 6, para("text", "Create trajectories visually. More text."));
            put(store, main, KnowledgeRecord.RecordType.EXAMPLE, "samples/a/Main.java", 1, 40, para("summary", "Starts the trajectory sample."), code("class Main {}"));
            put(store, helper, KnowledgeRecord.RecordType.EXAMPLE, "samples/a/Helper.java", 1, 20, code("class Helper {}"));
            put(store, run, KnowledgeRecord.RecordType.EXAMPLE, "samples/a/Main.java", 10, 20, para("summary", "Runs the sample zebra."), code("void run() {}"));
        }
        try (var graph = new SqliteRelationshipStore(db)) {
            graph.putRecordLink(SDK, card, RelationshipType.DESCRIBES_SAMPLE, main, "docs/samples.html:2 samples.a.Main");
            graph.putRecordLink(SDK, card, RelationshipType.APPLICATION_FILE, main, "LAUNCHER samples/a/Main.java");
            graph.putRecordLink(SDK, card, RelationshipType.APPLICATION_FILE, helper, "OWN samples/a/Helper.java");
            graph.putRecordLink(SDK, card, RelationshipType.APPLICATION_FILE, main, "SHARED_FOLDER 42 samples/common/");
            graph.putRecordLink(SDK, card, RelationshipType.APPLICATION_FILE, main, "SHARED_FOLDER 3 samples/lucy/");
        }
        try (var source = new SqliteSymbolSource(db)) { LuceneLexicalIndex.build(lexical, source); }
        try (var source = new SqliteSymbolSource(db); var graph = new SqliteRelationshipStore(db, BUILD, new RelationshipScope(SDK), new byte[32]);
                var index = new LuceneLexicalIndex(lexical, LexicalIndex.Binding.of(source))) {
            var tools = new ReadTools(source, source, index, graph, null, new byte[32], true, "");
            for (boolean compact : List.of(false, true)) {
                var request = map("recordIds", List.of(card), "includeContent", true);
                var response = compact ? tools.call("get_record", request) : tools.uncompacted("get_record", request);
                assertNull(response.get("error"), response.toString());
                var found = ((List<Map<String, Object>>) ((Map<String, Object>) response.get("data")).get("records")).getFirst();
                var application = (Map<String, Object>) found.get("application");
                var files = (List<Map<String, Object>>) application.get("files");
                assertEquals(List.of("samples/a/Helper.java", "samples/a/Main.java"), files.stream().map(f -> f.get("path")).toList(), "path order");
                assertEquals(List.of("OWN", "LAUNCHER"), files.stream().map(f -> f.get("role")).toList());
                assertEquals("Starts the trajectory sample.", files.get(1).get("summary"));
                assertTrue(files.get(0).get("summary").toString().startsWith("class Helper"), "no Javadoc: the first code line");
                assertEquals(List.of(map("folder", "samples/common/", "files", 42), map("folder", "samples/lucy/", "files", 3)), application.get("sharedFolders"));
                assertEquals(compact ? 16 : 64, files.get(0).get("recordId").toString().length());
            }
            // The card's own search hit does not list its files in `linked`; a method-level example links the card.
            var hits = (List<Map<String, Object>>) ((Map<String, Object>) tools.uncompacted("search_knowledge",
                    map("contractVersion", "read-tools/5", "query", "zebra", "mode", "LEXICAL")).get("data")).get("hits");
            var linked = (List<Map<String, Object>>) hits.getFirst().get("linked");
            assertEquals(run, hits.getFirst().get("recordId"));
            assertEquals(List.of(card), linked.stream().filter(l -> l.get("relation").equals("APPLICATION_FILE")).map(l -> l.get("recordId")).toList());
            assertEquals("IN", linked.stream().filter(l -> l.get("relation").equals("APPLICATION_FILE")).findFirst().orElseThrow().get("direction"));
            var cardHits = (List<Map<String, Object>>) ((Map<String, Object>) tools.uncompacted("search_knowledge",
                    map("contractVersion", "read-tools/5", "query", "trajectories", "mode", "LEXICAL")).get("data")).get("hits");
            assertEquals(card, cardHits.getFirst().get("recordId"));
            assertTrue(((List<Map<String, Object>>) cardHits.getFirst().get("linked")).stream().noneMatch(l -> l.get("relation").equals("APPLICATION_FILE")));
            // get_relationships serves the type in both directions.
            for (var direction : List.of("OUT", "IN")) {
                var graphResponse = tools.uncompacted("get_relationships", map("contractVersion", "read-tools/5", "seed", direction.equals("OUT") ? card : helper,
                        "family", "CONTEXTUAL", "direction", direction, "types", List.of("APPLICATION_FILE")));
                assertNull(graphResponse.get("error"), graphResponse.toString());
                var edges = (List<Map<String, Object>>) ((Map<String, Object>) graphResponse.get("data")).get("edges");
                // The two shared-folder notes on the launcher link are not edges.
                assertEquals(direction.equals("OUT") ? List.of(helper, main).stream().sorted().toList() : List.of(helper),
                        edges.stream().map(e -> (String) (direction.equals("OUT") ? e.get("targetId") : e.get("targetId"))).sorted().toList(), graphResponse.toString());
                assertTrue(edges.stream().allMatch(e -> e.get("type").equals("APPLICATION_FILE")));
            }
            var launcherIn = (List<Map<String, Object>>) ((Map<String, Object>) tools.uncompacted("get_relationships", map("contractVersion", "read-tools/5", "seed", main,
                    "family", "CONTEXTUAL", "direction", "IN", "types", List.of("APPLICATION_FILE"))).get("data")).get("edges");
            assertEquals(1, launcherIn.size(), launcherIn.toString());
        }
    }

    @Test void aCardWithoutApplicationFilesHasNoOutline() {
        Path db = temp.resolve("catalog.sqlite"), lexical = temp.resolve("lexical");
        String card = KnowledgeRecord.guideId(SDK, "docs/samples.html", "samples.b.Main");
        try (var store = new SqliteCatalogStore(db)) {
            store.bindManifest(IndexManifest.withDocumentation(BUILD, SDK, ContentHashes.runtimeFingerprint()));
            put(store, card, KnowledgeRecord.RecordType.GUIDE, "docs/samples.html", 2, 6, para("text", "A sample."));
        }
        try (var graph = new SqliteRelationshipStore(db)) { assertNotNull(graph); }
        try (var source = new SqliteSymbolSource(db)) { LuceneLexicalIndex.build(lexical, source); }
        try (var source = new SqliteSymbolSource(db); var graph = new SqliteRelationshipStore(db, BUILD, new RelationshipScope(SDK), new byte[32]);
                var index = new LuceneLexicalIndex(lexical, LexicalIndex.Binding.of(source))) {
            var tools = new ReadTools(source, source, index, graph, null, new byte[32], true, "");
            var response = tools.uncompacted("get_record", map("contractVersion", "read-tools/5", "recordIds", List.of(card)));
            var found = ((List<Map<String, Object>>) ((Map<String, Object>) response.get("data")).get("records")).getFirst();
            assertFalse(found.containsKey("application"));
            Wire.validate("get_record.response", response);
        }
    }

    @Test void applicationLinksAreDeletedBeforeTheyAreWrittenAgain() {
        Path db = temp.resolve("catalog.sqlite");
        String card = KnowledgeRecord.guideId(SDK, "docs/samples.html", "samples.c.Main");
        String main = example("samples/c/Main.java", "samples.c.Main", "");
        try (var store = new SqliteCatalogStore(db)) {
            store.bindManifest(IndexManifest.withDocumentation(BUILD, SDK, ContentHashes.runtimeFingerprint()));
            put(store, card, KnowledgeRecord.RecordType.GUIDE, "docs/samples.html", 2, 6, para("text", "A sample."));
            put(store, main, KnowledgeRecord.RecordType.EXAMPLE, "samples/c/Main.java", 1, 9, code("class Main {}"));
        }
        try (var graph = SqliteRelationshipStore.batchedWriter(db)) {
            graph.putRecordLink(SDK, card, RelationshipType.DESCRIBES_SAMPLE, main, "docs/samples.html:2 samples.c.Main");
            graph.putRecordLink(SDK, card, RelationshipType.APPLICATION_FILE, main, "LAUNCHER samples/c/Main.java");
            graph.putRecordLink(SDK, card, RelationshipType.APPLICATION_FILE, main, "SHARED_FOLDER 1 samples/x/");
            assertEquals(2, graph.deleteRecordLinks(SDK, RelationshipType.APPLICATION_FILE));
            assertEquals(0, graph.deleteRecordLinks(SDK, RelationshipType.APPLICATION_FILE));
            graph.putRecordLink(SDK, card, RelationshipType.APPLICATION_FILE, main, "LAUNCHER samples/c/Main.java");
        }
        try (var source = new SqliteSymbolSource(db)) {
            assertEquals(List.of(RelationshipType.DESCRIBES_SAMPLE, RelationshipType.APPLICATION_FILE),
                    source.contentLinks(card).stream().map(SqliteSymbolSource.LinkEvidence::type).sorted(Comparator.comparing(t -> t == RelationshipType.APPLICATION_FILE)).toList());
        }
    }
}
