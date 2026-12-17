package com.luciadmcp.knowledge.cli.pipeline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.luciadmcp.knowledge.cli.IngestArguments;
import com.luciadmcp.knowledge.mcp.Wire;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Part 2 of spec-ingest-parallel: a build copies the Javadoc stages of an earlier build with the same key. */
class EarlierBuildTest {
    @TempDir Path temp;

    @Test
    void guideChangeCopiesTheJavadocStagesAndGivesTheSameCatalog() throws Exception {
        IngestArguments args = inputs(temp.resolve("a"));
        var first = run(args);
        assertEquals(Map.of(), copied(args, first), "no earlier build: every stage runs");

        Files.writeString(args.guides().resolve("decks/Demo deck.md"), GuidesRoundtripTest.DECK.replace("More slide text.", "Other slide text."));
        var second = run(args);
        assertNotEquals(first.manifest().buildId(), second.manifest().buildId());
        assertEquals(Map.of("CATALOG", "COPIED", "RELATIONSHIPS", "COPIED"), copied(args, second));
        assertEquals(first.manifest().buildId(), report(args, second).path("reusedFrom").asText());

        // The same inputs, built from nothing in another folder.
        IngestArguments fresh = inputs(temp.resolve("b"));
        Files.writeString(fresh.guides().resolve("decks/Demo deck.md"), GuidesRoundtripTest.DECK.replace("More slide text.", "Other slide text."));
        var full = run(fresh);
        assertEquals(full.manifest().buildId(), second.manifest().buildId());
        assertEquals(tables(fresh, full), tables(args, second), "a copy and a full run write the same catalog");
        assertEquals(report(fresh, full).path("failures"), report(args, second).path("failures"));
        assertEquals(report(fresh, full).path("coverage"), report(args, second).path("coverage"));
    }

    @Test
    void javadocChangeRunsEveryStage() throws Exception {
        IngestArguments args = inputs(temp.resolve("a"));
        run(args);
        Path page = args.javadoc().resolve("com/luciad/demo/TLcdDemo.html");
        Files.writeString(page, Files.readString(page).replace("The TLcdDemo", "A changed TLcdDemo"));
        var second = run(args);
        assertEquals(Map.of(), copied(args, second));
        assertFalse(report(args, second).has("reusedFrom"));
    }

    @Test
    void resumeAfterACopyKeepsTheSource() throws Exception {
        IngestArguments args = inputs(temp.resolve("a"));
        var first = run(args);
        Files.writeString(args.guides().resolve("decks/Demo deck.md"), GuidesRoundtripTest.DECK.replace("More slide text.", "Other slide text."));
        run(args);
        var again = run(args);
        assertEquals(first.manifest().buildId(), report(args, again).path("reusedFrom").asText());
        assertTrue(copied(args, again).values().stream().allMatch("COPIED"::equals));
    }

    private static IngestArguments inputs(Path root) throws Exception {
        IngestArguments args = StructuredDocumentationRoundtripTest.args(root);
        StructuredDocumentationRoundtripTest.copy(StructuredDocumentationRoundtripTest.fixtures().resolve("modern"), args.javadoc());
        Path demo = Files.createDirectories(args.javadoc().resolve("com/luciad/demo"));
        Files.writeString(demo.resolve("TLcdDemo.html"), "<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class TLcdDemo</h1>"
                + "<section class=\"class-description\" id=\"type-doc\"><div class=\"type-signature\">public class TLcdDemo</div>"
                + "<div class=\"block\"><p>The TLcdDemo in com.luciad.demo.</p></div></section></body></html>");
        Files.createDirectories(args.guides().resolve("decks"));
        Files.writeString(args.guides().resolve("guides-allowlist.txt"), "decks/*.md\n");
        Files.writeString(args.guides().resolve("decks/Demo deck.md"), GuidesRoundtripTest.DECK);
        return args;
    }

    private static PipelineResult run(IngestArguments args) {
        return IngestPipelineRunner.withCatalogStage(FailurePolicy.COLLECT_AND_CONTINUE, args).runToResult(args);
    }

    private static JsonNode report(IngestArguments args, PipelineResult result) throws Exception {
        return Wire.JSON.readTree(args.out().resolve(result.manifest().buildId()).resolve(IngestPipelineRunner.REPORT_FILE).toFile());
    }

    /** Stage name to "COPIED" for the stages this run copied, from the times file. */
    private static Map<String, String> copied(IngestArguments args, PipelineResult result) throws Exception {
        var times = Wire.JSON.readTree(args.out().resolve(result.manifest().buildId()).resolve(IngestPipelineRunner.TIMES_FILE).toFile());
        var copied = new TreeMap<String, String>();
        for (JsonNode step : times.get("steps"))
            if ("COPIED".equals(step.path("skipped").asText())) copied.put(step.get("step").asText(), "COPIED");
        return copied;
    }

    /** Every row of every table, sorted, so two catalogs compare by content. */
    private static Map<String, List<String>> tables(IngestArguments args, PipelineResult result) throws Exception {
        Path db = result.buildContext().catalogDbPath();
        var all = new TreeMap<String, List<String>>();
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + db.toAbsolutePath()); var names = c.createStatement()
                .executeQuery("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name")) {
            var tables = new ArrayList<String>();
            while (names.next()) tables.add(names.getString(1));
            for (String table : tables) {
                var rows = new ArrayList<String>();
                try (var r = c.createStatement().executeQuery("SELECT * FROM \"" + table + "\"")) {
                    int n = r.getMetaData().getColumnCount();
                    while (r.next()) {
                        var row = new StringBuilder();
                        for (int i = 1; i <= n; i++) {
                            Object v = r.getObject(i);
                            row.append(v instanceof byte[] b ? new String(b, StandardCharsets.ISO_8859_1) : String.valueOf(v)).append('|');
                        }
                        rows.add(row.toString());
                    }
                }
                rows.sort(null);
                all.put(table, rows);
            }
        }
        return all;
    }
}
