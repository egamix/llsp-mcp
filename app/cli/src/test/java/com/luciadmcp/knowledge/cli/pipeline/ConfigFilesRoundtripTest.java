package com.luciadmcp.knowledge.cli.pipeline;

import static com.luciadmcp.knowledge.cli.pipeline.MvpConnectionTest.request;
import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.cli.BundleRepository;
import com.luciadmcp.knowledge.cli.IngestArguments;
import com.luciadmcp.knowledge.config.ApplicationConfig;
import com.luciadmcp.knowledge.domain.KnowledgeRecord;
import com.luciadmcp.knowledge.mcp.Wire;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** SDK configuration files given with {@code --config} are searchable, fetchable and linked to the classes they name. */
class ConfigFilesRoundtripTest {
    @TempDir Path temp;

    static final String ADDONS = """
            <addonConfiguration><addons>
              <addon>
                <priority>data_producer</priority>
                <name>Demo add-on</name>
                <class>com.luciad.demo.TLcdDemo</class>
                <configFile>lucy/demo/TLcdDemoAddOn.cfg</configFile>
              </addon>
            </addons></addonConfiguration>
            """;

    private static String type(String pkg, String name) {
        return "<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class " + name + "</h1><section class=\"class-description\" id=\"type-doc\">"
                + "<div class=\"type-signature\">public class " + name + "</div><div class=\"block\"><p>The " + name + " in " + pkg + ".</p></div></section></body></html>";
    }

    private PipelineResult ingest(Path root, boolean withConfig) throws Exception {
        IngestArguments base = StructuredDocumentationRoundtripTest.args(root);
        StructuredDocumentationRoundtripTest.copy(StructuredDocumentationRoundtripTest.fixtures().resolve("modern"), base.javadoc());
        try (var files = Files.walk(base.javadoc())) {
            for (Path p : files.filter(Files::isRegularFile).toList()) Files.writeString(p, Files.readString(p).replace("<a href=\"\">Empty</a>", "Empty"));
        }
        Files.createDirectories(base.javadoc().resolve("com/luciad/demo"));
        Files.writeString(base.javadoc().resolve("com/luciad/demo/TLcdDemo.html"), type("com.luciad.demo", "TLcdDemo"));
        Path config = root.resolve("config");
        write(config.resolve("config/lucy/addons_data.xml"), ADDONS);
        write(config.resolve("config/lucy/demo/TLcdDemoAddOn.cfg"), "TLcdDemoAddOn.radius=10000\n");
        var args = new IngestArguments(base.javadoc(), base.samples(), base.guides(), base.model(), base.out(), Optional.empty(),
                base.sdkVersion(), Optional.empty(), Optional.empty(), false, Optional.empty(), withConfig ? Optional.of(config) : Optional.empty());
        return IngestPipelineRunner.withCatalogStage(FailurePolicy.COLLECT_AND_CONTINUE, args).runToResult(args);
    }

    private static void write(Path file, String text) throws Exception {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    @Test void configFilesAreSearchableFetchableAndLinkedToTheClassesTheyName() throws Exception {
        var result = ingest(temp.resolve("input"), true);
        assertEquals(List.of(), result.failures());
        String addons = KnowledgeRecord.exampleId("1", "config/lucy/addons_data.xml", "", "config");
        String cfg = KnowledgeRecord.exampleId("1", "config/lucy/demo/TLcdDemoAddOn.cfg", "", "config");
        assertEquals(List.of("USES_TYPE"), query(result.buildContext().catalogDbPath(),
                "SELECT type FROM edges WHERE source_id='" + addons + "'"));

        var config = new ApplicationConfig(temp.resolve("index"), "synthetic", 8766, false);
        var repo = new BundleRepository(config);
        try (var writer = BundleRepository.writer(config.indexRoot())) {
            repo.publish(result);
            repo.activate("1", result.manifest().buildId());
        }
        try (var service = new BundleRepository.Serving(repo); var lease = service.lease()) {
            String search = data(call(lease, "search_knowledge", request("query", "TLcdDemoAddOn.cfg radius"))).toString();
            assertTrue(search.contains(cfg), search);
            String record = data(call(lease, "get_record", request("recordIds", List.of(addons), "includeContent", true))).toString();
            assertTrue(record.contains("config/lucy/addons_data.xml"), record);
            assertTrue(record.contains("lucy/demo/TLcdDemoAddOn.cfg"), record);
            var usedBy = data(call(lease, "get_relationships", request("seed", "com.luciad.demo.TLcdDemo", "direction", "IN", "types", List.of("USES_TYPE"))));
            assertTrue(usedBy.toString().contains(addons), usedBy.toString());
        }
    }

    @Test void aBuildWithoutConfigFilesKeepsItsBuildId() throws Exception {
        String without = ingest(temp.resolve("a"), false).manifest().buildId();
        String again = ingest(temp.resolve("b"), false).manifest().buildId();
        String with = ingest(temp.resolve("c"), true).manifest().buildId();
        assertEquals(without, again);
        assertNotEquals(without, with);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> data(Map<String, Object> body) { return (Map<String, Object>) body.get("data"); }

    private static Map<String, Object> call(BundleRepository.Serving.Lease lease, String tool, Map<String, Object> request) {
        var body = lease.tools().uncompacted(tool, request);
        Wire.validate(tool + ".response", body);
        assertNull(body.get("error"), body.toString());
        return body;
    }

    private static List<String> query(Path db, String sql) {
        var out = new ArrayList<String>();
        try (var connection = java.sql.DriverManager.getConnection("jdbc:sqlite:" + db.toAbsolutePath());
                var statement = connection.createStatement(); var rows = statement.executeQuery(sql)) {
            int columns = rows.getMetaData().getColumnCount();
            while (rows.next()) {
                var row = new ArrayList<String>();
                for (int i = 1; i <= columns; i++) row.add(rows.getString(i));
                out.add(String.join("|", row));
            }
        } catch (java.sql.SQLException e) { throw new IllegalStateException(e); }
        return out;
    }
}
