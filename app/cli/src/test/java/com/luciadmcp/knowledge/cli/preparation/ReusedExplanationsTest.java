package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.cli.BundleRepository;
import com.luciadmcp.knowledge.cli.CliMain;
import com.luciadmcp.knowledge.cli.IngestArguments;
import com.luciadmcp.knowledge.cli.pipeline.FailurePolicy;
import com.luciadmcp.knowledge.cli.pipeline.IngestPipelineRunner;
import com.luciadmcp.knowledge.cli.pipeline.PipelineResult;
import com.luciadmcp.knowledge.config.ApplicationConfig;
import com.luciadmcp.knowledge.domain.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** A new approved batch over the same frozen context reuses a published build instead of reading the sources. */
class ReusedExplanationsTest {
    @TempDir Path temp;
    private static final String SDK = "2023.5";

    @Test void anotherBatchIsCompiledIntoTheCopiedCatalog() throws Exception {
        Path root = temp.resolve("in"), docs = Files.createDirectories(root.resolve("javadoc/com/example"));
        Path fixtures = RubricSupport.rubric();
        while (!Files.isDirectory(fixtures.resolve("app"))) fixtures = fixtures.getParent();
        Files.copy(fixtures.resolve("app/ingest-javadoc/src/test/resources/javadoc-fixtures/extract/jdk17/Widget.html"), docs.resolve("Widget.html"));
        Path samples = Files.createDirectories(root.resolve("samples/demo"));
        Files.writeString(samples.resolve("Use.java"), "package demo;\n\nimport com.example.Widget;\n\npublic class Use {\n  void run(Widget w) {\n    w.doThing(1, \"x\");\n    w.contains(1, 2);\n  }\n}\n");
        // A sample card in the guides, so sample descriptions link to the explanations that cite the sample.
        Path guides = Files.createDirectories(root.resolve("guides/docs"));
        Files.writeString(root.resolve("guides/guides-allowlist.txt"), "docs/samples.html\n");
        Files.writeString(guides.resolve("samples.html"), """
                <div class="media"><div class="media-body">
                  <h4 class="media-heading">Widget use <small>demo.Use</small></h4>
                  <p>Calls a widget.</p>
                  <p><button data-sample="demo.Use">Run sample</button></p>
                </div></div>
                """);
        Path layout = Files.writeString(temp.resolve("layout.json"), "{\"version\":\"sample-layout/1\",\"roots\":[\"demo\"],\"shared\":[]}");
        var out = new ByteArrayOutputStream();
        assertEquals(0, CliMain.run(new String[]{"prepare-context", "--samples", root.resolve("samples").toString(), "--layout", layout.toString(),
                "--out", temp.resolve("contexts").toString(), "--sdk-version", SDK}, new PrintStream(out), System.err));
        var store = ContextSnapshotStore.open(Path.of(out.toString().strip()));

        var first = batch(store, "first", "Use calls doThing on a Widget.");
        // The second batch adds a topic over two ideas and a relation between them (Story 3.14).
        var second = batch(store, "second", "Use checks whether a Widget contains a point.", "other", "topic", "rel");
        var old = ingest(args(root, "old", first, Optional.empty()));
        assertFalse(old.aborted(), old.failures().toString());
        var config = new ApplicationConfig(temp.resolve("index"), SDK, 8080, true);
        var repo = new BundleRepository(config);
        try (var writer = BundleRepository.writer(config.indexRoot())) { repo.publish(old); }
        Path bundle = config.indexRoot().resolve(SDK).resolve(old.manifest().buildId());
        // The old build has no idea groups; the new batch adds them and still reuses it.
        second = withGroups(second, query(old.buildContext().catalogDbPath(), "SELECT record_id FROM knowledge_records WHERE record_type='GUIDE'").getFirst(),
                query(old.buildContext().catalogDbPath(), "SELECT canonical_key FROM records WHERE canonical_key NOT LIKE '%#%' ORDER BY canonical_key").getFirst());

        var reused = ingest(args(root, "reused", second, Optional.of(bundle)));
        assertFalse(reused.aborted(), reused.failures().toString());
        var read = ingest(args(root, "read", second, Optional.empty()));
        assertFalse(read.aborted(), read.failures().toString());

        assertEquals(read.manifest(), reused.manifest());
        assertEquals(List.of("1"), query(reused.buildContext().catalogDbPath(), "SELECT count(*) FROM edges WHERE type='DESCRIBES_SAMPLE'"));
        // Every claim of the second batch cites the sample.
        assertEquals(List.of("4"), query(reused.buildContext().catalogDbPath(), "SELECT count(*) FROM edges WHERE type='RELATED_EXPLANATION'"));
        // The idea links to its group's members and to the record that shows its picture, and back.
        assertEquals(List.of("IDEA_MEMBER|GUIDE|B1: vector + names sample", "IDEA_PICTURE|API|B1 picture " + PICTURE + ": shared API"),
                query(reused.buildContext().catalogDbPath(), "SELECT e.type||'|'||COALESCE(k.record_type,'API')||'|'||e.evidence FROM edges e"
                        + " LEFT JOIN knowledge_records k ON k.record_id=e.target_id WHERE e.type IN ('IDEA_MEMBER','IDEA_PICTURE') ORDER BY e.type"));
        assertEquals(List.of("IDEA_NARROWER|2", "IDEA_RELATED|3"), query(reused.buildContext().catalogDbPath(),
                "SELECT type||'|'||count(*) FROM edges WHERE type IN ('IDEA_NARROWER','IDEA_RELATED') GROUP BY type ORDER BY type"));
        assertTrue(Files.exists(reused.buildContext().stagingDir().resolve(ApprovedAnalysis.DIRECTORY).resolve(IdeaGroups.FILE)));
        // Publication rechecks the links against the retained groups; the tools follow them both ways.
        try (var writer = BundleRepository.writer(config.indexRoot())) { repo.publish(reused); repo.activate(SDK, reused.manifest().buildId()); }
        String idea = query(reused.buildContext().catalogDbPath(), "SELECT source_id FROM edges WHERE type='IDEA_MEMBER'").getFirst();
        String topic = query(reused.buildContext().catalogDbPath(), "SELECT DISTINCT source_id FROM edges WHERE type='IDEA_NARROWER'").getFirst();
        String other = query(reused.buildContext().catalogDbPath(), "SELECT target_id FROM edges WHERE type='IDEA_RELATED' AND source_id='" + idea + "'").getFirst();
        String card = query(reused.buildContext().catalogDbPath(), "SELECT target_id FROM edges WHERE type='IDEA_MEMBER'").getFirst();
        try (var service = new BundleRepository.Serving(repo); var lease = service.lease()) {
            for (var direction : List.of("OUT", "IN")) {
                var body = lease.tools().uncompacted("get_relationships", new HashMap<String, Object>(Map.of(
                        "contractVersion", "read-tools/5", "seed", direction.equals("OUT") ? idea : card,
                        "family", "CONTEXTUAL", "direction", direction, "types", List.of("IDEA_MEMBER", "IDEA_PICTURE"))));
                com.luciadmcp.knowledge.mcp.Wire.validate("get_relationships.response", body);
                String graph = body.get("data").toString();
                assertTrue(graph.contains("IDEA_MEMBER") && graph.contains(idea) && graph.contains(card), graph);
                assertEquals(direction.equals("OUT"), graph.contains("IDEA_PICTURE"), graph);
            }
            // Down from the topic, up from an idea, and across to the related idea.
            for (var step : List.of(List.of(topic, "OUT", "IDEA_NARROWER", idea), List.of(idea, "IN", "IDEA_NARROWER", topic),
                    List.of(idea, "OUT", "IDEA_RELATED", other))) {
                var body = lease.tools().uncompacted("get_relationships", new HashMap<String, Object>(Map.of(
                        "contractVersion", "read-tools/5", "seed", step.get(0), "family", "CONTEXTUAL", "direction", step.get(1),
                        "types", List.of(step.get(2)))));
                com.luciadmcp.knowledge.mcp.Wire.validate("get_relationships.response", body);
                String graph = body.get("data").toString();
                assertTrue(graph.contains(step.get(2)) && graph.contains(step.get(3)), step + " " + graph);
            }
        }
        assertNotEquals(old.manifest().buildId(), reused.manifest().buildId());
        assertEquals(rows(read.buildContext().catalogDbPath()), rows(reused.buildContext().catalogDbPath()));
        assertNotEquals(rows(old.buildContext().catalogDbPath()), rows(reused.buildContext().catalogDbPath()));
        assertEquals(files(read.buildContext().stagingDir().resolve(ApprovedAnalysis.DIRECTORY)),
                files(reused.buildContext().stagingDir().resolve(ApprovedAnalysis.DIRECTORY)));

        // A compile that did not record its end is repeated on the next run and changes nothing.
        var before = rows(reused.buildContext().catalogDbPath());
        Files.delete(reused.buildContext().stagingDir().resolve("explanations-compiled"));
        var repeated = ingest(args(root, "reused", second, Optional.of(bundle)));
        assertFalse(repeated.aborted(), repeated.failures().toString());
        assertTrue(Files.exists(reused.buildContext().stagingDir().resolve("explanations-compiled")));
        assertEquals(before, rows(reused.buildContext().catalogDbPath()));

        // A batch over another frozen context is still refused.
        Files.writeString(samples.resolve("Use.java"), Files.readString(samples.resolve("Use.java")) + "// changed\n");
        var changedOut = new ByteArrayOutputStream();
        assertEquals(0, CliMain.run(new String[]{"prepare-context", "--samples", root.resolve("samples").toString(), "--layout", layout.toString(),
                "--out", temp.resolve("contexts").toString(), "--sdk-version", SDK}, new PrintStream(changedOut), System.err));
        var changed = batch(ContextSnapshotStore.open(Path.of(changedOut.toString().strip())), "third", "Use calls doThing on a Widget.");
        var refused = assertThrows(IllegalStateException.class, () -> ingest(args(root, "refused", changed, Optional.of(bundle))));
        assertTrue(refused.getMessage().startsWith("BUILD_INVALID: REUSE_REFUSED: INPUTS"), refused.getMessage());
    }

    private IngestArguments.AnalysisInputs batch(ContextSnapshotStore store, String name, String summary, String... more) throws Exception {
        var u = store.context().units().getFirst();
        var e = (java.util.function.BiFunction<Integer, Integer, PreparationContext.Evidence>) (a, b) -> new PreparationContext.Evidence(u.id(), u.sourceHash(), a, b, u.descriptor());
        var claim = new AnalysisPackage.Claim("use", AnalysisPackage.Classification.EXPLANATION_CANDIDATE, "component: Widget user", summary,
                List.of(e.apply(5, 9)), List.of(new AnalysisPackage.ApiMention("Widget", List.of(e.apply(6, 6)))));
        Path work = Files.createDirectories(temp.resolve("work-" + name));
        var claims = new ArrayList<>(List.of(claim));
        for (String id : more) claims.add(new AnalysisPackage.Claim(id, AnalysisPackage.Classification.EXPLANATION_CANDIDATE, "component: Widget " + id, summary,
                List.of(e.apply(5, 9)), List.of(new AnalysisPackage.ApiMention("Widget", List.of(e.apply(6, 6))))));
        Files.write(work.resolve("draft.json"), ContextSnapshotStore.bytes(Map.of("version", "analysis-draft/1", "claims", claims, "associations", List.of(), "issues", List.of())));
        Files.write(work.resolve("selection.json"), ContextSnapshotStore.bytes(Map.of("sourceIds", List.of(u.id()))));
        Files.writeString(work.resolve("recipe.txt"), "recipe");
        Path candidate = new AnalysisAcceptanceService().accept(store.directory(), work.resolve("draft.json"), work.resolve("selection.json"),
                "synthetic", "unknown", work.resolve("recipe.txt"), work.resolve("candidates"));
        var analysis = ContextSnapshotStore.readAnalysis(candidate, store);
        Path approval = work.resolve("approval.json");
        Files.write(approval, ContextSnapshotStore.bytes(new AnalysisPackage.Approval("analysis-approval/1", "owner",
                analysis.digest(), analysis.contextDigest(), analysis.evidenceDigest())));
        return new IngestArguments.AnalysisInputs(store.directory(), candidate, approval);
    }

    private static final String PICTURE = "a".repeat(64);

    /** Links claim "use" to the sample card section and to an API record as the one showing a picture. */
    private IngestArguments.AnalysisInputs withGroups(IngestArguments.AnalysisInputs analysis, String card, String api) throws IOException {
        Path file = Files.write(temp.resolve("idea-groups.json"), ContextSnapshotStore.bytes(new IdeaGroups(IdeaGroups.VERSION, List.of(
                new IdeaGroups.Idea("use", "B1", List.of(new IdeaGroups.Member(card, "vector + names sample")),
                        List.of(new IdeaGroups.Picture(PICTURE, api, "shared API")))),
                List.of(new IdeaGroups.Topic("topic", List.of("use", "other"))),
                List.of(new IdeaGroups.Relation("rel", "use", "other", IdeaGroups.Kind.REQUIRES)))));
        return new IngestArguments.AnalysisInputs(analysis.context(), analysis.output(), analysis.approval(), Optional.of(file));
    }

    private IngestArguments args(Path root, String out, IngestArguments.AnalysisInputs analysis, Optional<Path> reuse) throws IOException {
        return new IngestArguments(root.resolve("javadoc"), root.resolve("samples"), root.resolve("guides"),
                root.resolve("unused-model"), temp.resolve(out), Optional.empty(), Optional.of(SDK), Optional.of(analysis), reuse);
    }

    private static PipelineResult ingest(IngestArguments args) {
        return IngestPipelineRunner.withCatalogStage(FailurePolicy.COLLECT_AND_CONTINUE, args).runToResult(args);
    }

    /** Every stored row except the build's own identity. */
    private static Map<String, List<String>> rows(Path catalog) throws Exception {
        var rows = new TreeMap<String, List<String>>();
        try (var db = java.sql.DriverManager.getConnection("jdbc:sqlite:" + catalog); var s = db.createStatement()) {
            var tables = new ArrayList<String>();
            try (var r = s.executeQuery("SELECT name FROM sqlite_master WHERE type='table' AND name<>'build_metadata'")) { while (r.next()) tables.add(r.getString(1)); }
            for (String table : tables) try (var r = s.executeQuery("SELECT * FROM " + table)) {
                var lines = new ArrayList<String>();
                while (r.next()) {
                    var line = new StringBuilder();
                    for (int i = 1; i <= r.getMetaData().getColumnCount(); i++) {
                        byte[] bytes = r.getBytes(i);
                        line.append(bytes == null ? "null" : HexFormat.of().formatHex(bytes)).append('|');
                    }
                    lines.add(line.toString());
                }
                Collections.sort(lines);
                rows.put(table, lines);
            }
        }
        return rows;
    }

    private static List<String> query(Path catalog, String sql) throws Exception {
        try (var db = java.sql.DriverManager.getConnection("jdbc:sqlite:" + catalog); var s = db.createStatement(); var r = s.executeQuery(sql)) {
            var values = new ArrayList<String>();
            while (r.next()) values.add(r.getString(1));
            return values;
        }
    }

    private static Map<String, String> files(Path root) throws Exception {
        var files = new TreeMap<String, String>();
        try (var paths = Files.walk(root)) {
            for (Path p : paths.filter(Files::isRegularFile).toList()) files.put(root.relativize(p).toString(), ContentHashes.sourceFileHash(p));
        }
        return files;
    }
}
