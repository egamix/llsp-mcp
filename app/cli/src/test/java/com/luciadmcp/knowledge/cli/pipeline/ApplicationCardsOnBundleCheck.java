package com.luciadmcp.knowledge.cli.pipeline;

import static com.luciadmcp.knowledge.mcp.Wire.map;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore;
import com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource;
import com.luciadmcp.knowledge.cli.preparation.ContextSnapshotStore;
import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.mcp.ReadTools;
import com.luciadmcp.knowledge.mcp.Wire;
import com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Local check of part F on a copy of a published bundle (Work Item 5.9): the application links are written into the copy of
 * its catalog, then 218 cards are fetched. Runs only with {@code -Dluciad.bundle=<bundle folder>} and the local analysis
 * context (a 900 MB copy and a keyword index build take minutes), so the normal test run skips it.
 */
class ApplicationCardsOnBundleCheck {
    @TempDir Path temp;

    @Test void cardsOfARealBundle() throws Exception {
        String bundle = System.getProperty("luciad.bundle");
        assumeTrue(bundle != null && !bundle.isBlank(), "no bundle given");
        Path context = Path.of(System.getProperty("luciad.context", "D:/workspace/luciad-mcp/local/analysis/context/b4b63ab099ced39c89dab1d796f23e53540786a4c58278d5e2c0d2a57b22127e"));
        Path copy = temp.resolve("catalog.sqlite");
        Files.copy(Path.of(bundle, "catalog.sqlite"), copy);
        String buildId = Path.of(bundle).getFileName().toString();
        var units = ContextSnapshotStore.open(context).context().units();
        var failures = new ArrayList<StageFailure>();
        SampleDescriptionLinks.relinkApplications(copy, "2024.0", units, failures::add);
        System.out.println("CHECK failures " + failures.stream().map(StageFailure::message).toList());
        // Writing again replaces the links instead of doubling them.
        var again = new ArrayList<StageFailure>();
        SampleDescriptionLinks.relinkApplications(copy, "2024.0", units, again::add);
        Path lexical = temp.resolve("lexical");
        try (var source = new SqliteSymbolSource(copy)) { LuceneLexicalIndex.build(lexical, source, ParentText.from(source)); }
        try (var source = new SqliteSymbolSource(copy); var graph = new SqliteRelationshipStore(copy, buildId, new RelationshipScope("2024.0"), new byte[32]);
                var index = new LuceneLexicalIndex(lexical, LexicalIndex.Binding.of(source))) {
            var tools = new ReadTools(source, source, index, graph, null, new byte[32], true, "");
            var cards = source.describedSamples().stream().map(SqliteSymbolSource.DescribedSample::source).distinct().toList();
            var sizes = new ArrayList<Integer>();
            int fileCount = 0, withoutOutline = 0;
            Map<String, Object> trajectory = null;
            int biggest = 0;
            for (String card : cards) {
                var response = tools.call("get_record", map("contractVersion", "read-tools/5", "recordIds", List.of(card)));
                var found = ((List<Map<String, Object>>) ((Map<String, Object>) response.get("data")).get("records")).getFirst();
                var application = (Map<String, Object>) found.get("application");
                if (application == null) { withoutOutline++; continue; }
                int bytes = Wire.bytes(application).length;
                sizes.add(bytes);
                var files = (List<Map<String, Object>>) application.get("files");
                fileCount += files.size();
                if (files.size() > biggest) biggest = files.size();
                if (files.stream().anyMatch(f -> f.get("path").toString().endsWith("samples/lucy/trajectory/Main.java"))) trajectory = application;
            }
            Collections.sort(sizes);
            System.out.println("CHECK cards " + cards.size() + ", with outline " + sizes.size() + ", without " + withoutOutline + ", files " + fileCount
                    + ", median bytes " + sizes.get(sizes.size() / 2) + ", max bytes " + sizes.getLast() + ", most files " + biggest);
            assertNotNull(trajectory);
            System.out.println("CHECK trajectory " + ((List<?>) trajectory.get("files")).size() + " files, outline " + Wire.bytes(trajectory).length + " bytes: "
                    + new String(Wire.bytes(trajectory), java.nio.charset.StandardCharsets.UTF_8));
            var hits = (List<Map<String, Object>>) ((Map<String, Object>) tools.uncompacted("search_knowledge",
                    map("contractVersion", "read-tools/5", "query", "TrajectoryCreateControllerModel create", "mode", "LEXICAL", "pageSize", 20)).get("data")).get("hits");
            for (var hit : hits) {
                var citations = (List<Map<String, Object>>) hit.get("citations");
                String path = ((Map<String, Object>) citations.getFirst().get("locator")).get("relativePath").toString();
                var linked = (List<Map<String, Object>>) hit.getOrDefault("linked", List.of());
                System.out.println("CHECK hit " + hit.get("recordType") + " " + path + " " + hit.get("recordId").toString().substring(0, 8) + " linked "
                        + linked.stream().map(l -> l.get("relation") + " " + l.get("direction")).toList());
            }
            var card = ((Map<String, Object>) ((List<?>) ((Map<String, Object>) tools.uncompacted("get_record", map("contractVersion", "read-tools/5",
                    "recordIds", List.of(cards.getFirst()))).get("data")).get("records")).getFirst());
            System.out.println("CHECK first card has application " + card.containsKey("application"));
        }
    }
}
