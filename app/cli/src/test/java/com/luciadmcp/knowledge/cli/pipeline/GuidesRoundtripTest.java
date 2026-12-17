package com.luciadmcp.knowledge.cli.pipeline;

import static com.luciadmcp.knowledge.cli.pipeline.MvpConnectionTest.request;
import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore;
import com.luciadmcp.knowledge.cli.BundleRepository;
import com.luciadmcp.knowledge.cli.IngestArguments;
import com.luciadmcp.knowledge.config.ApplicationConfig;
import com.luciadmcp.knowledge.domain.ReferenceResolution;
import com.luciadmcp.knowledge.domain.RelationshipScope;
import com.luciadmcp.knowledge.mcp.Wire;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Story 3.5: allowlisted guides are ingested, served with complete citations and linked to the catalog. */
class GuidesRoundtripTest {
    @TempDir Path temp;

    static final String ARTICLE = """
            <!DOCTYPE html><html><head><title>Demo</title><script>App.page();</script></head><body>
            <nav><a href="../../../index.html">Getting Started</a></nav>
            <div id="header"><div class="alert alert-warning hidden">Not available</div><h1>Working with demo layers</h1></div>
            <div id="content">
              <div id="preamble"><div class="sectionbody"><div class="paragraph">
                <p>Create a TLcdDemo first. TLcdTwin exists twice and TLcdMissing not at all.</p></div></div></div>
              <div class="sect1"><h2 id="_running">Running the demo</h2><div class="sectionbody">
                <div class="paragraph"><p>Call <a href="../../../reference/LuciadLightspeed/p/T.html#run-real"><code>run</code></a> on a
                  <a href="../../../reference/LuciadLightspeed/p/T.html"><code>T</code></a>, or see
                  <a href="../../../reference/LuciadLightspeed/com/luciad/gone/TLcdGone.html"><code>TLcdGone</code></a>.</p></div>
                <div class="listingblock"><div class="content"><pre><code data-lang="java">TLcdDemo demo = new TLcdDemo();
            demo.start();</code></pre></div></div>
              </div></div>
            </div>
            <footer>LuciadLightspeed 2024.0</footer></body></html>
            """;

    static final String DECK = """
            ---
            source: "Demo deck.pdf"
            sourceSha256: "0000000000000000000000000000000000000000000000000000000000000000"
            converter: "docling 2.145.0"
            worker: "docling-convert/1"
            models:
              - "heron"
            sourceKind: "pdf"
            ---

            <!-- page: 1 -->

            ## Demo layer basics

            Layers wrap a TLcdDemo model.

            <!-- notes -->

            Mention the twin TLcdTwin.

            <!-- /notes -->

            <!-- page: 2 -->

            More slide text.
            """;

    private static String type(String pkg, String name) {
        return "<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class " + name + "</h1><section class=\"class-description\" id=\"type-doc\">"
                + "<div class=\"type-signature\">public class " + name + "</div><div class=\"block\"><p>The " + name + " in " + pkg + ".</p></div></section></body></html>";
    }

    private PipelineResult ingest(Path root, java.util.function.Consumer<Path> guides) throws Exception {
        IngestArguments args = StructuredDocumentationRoundtripTest.args(root);
        StructuredDocumentationRoundtripTest.copy(StructuredDocumentationRoundtripTest.fixtures().resolve("modern"), args.javadoc());
        try (var files = Files.walk(args.javadoc())) {
            for (Path p : files.filter(Files::isRegularFile).toList()) Files.writeString(p, Files.readString(p).replace("<a href=\"\">Empty</a>", "Empty"));
        }
        for (String[] t : new String[][] {{"com/luciad/demo", "TLcdDemo"}, {"com/luciad/a", "TLcdTwin"}, {"com/luciad/b", "TLcdTwin"}}) {
            Files.createDirectories(args.javadoc().resolve(t[0]));
            Files.writeString(args.javadoc().resolve(t[0]).resolve(t[1] + ".html"), type(t[0].replace('/', '.'), t[1]));
        }
        guides.accept(args.guides());
        return IngestPipelineRunner.withCatalogStage(FailurePolicy.COLLECT_AND_CONTINUE, args).runToResult(args);
    }

    private static void write(Path file, String text) {
        try { Files.createDirectories(file.getParent()); Files.writeString(file, text, StandardCharsets.UTF_8); }
        catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    private static void guides(Path g) {
        write(g.resolve("guides-allowlist.txt"), "# chosen from development tasks\narticles/**/*.html\ndecks/*.md\n");
        write(g.resolve("articles/guide/demo.html"), ARTICLE);
        write(g.resolve("articles/guide/notes.txt"), "TLcdDemo in a text file");
        write(g.resolve("other/unlisted.html"), ARTICLE.replace("Working with demo layers", "Unlisted article"));
        write(g.resolve("decks/Demo deck.md"), DECK);
    }

    private static Map<String, Object> data(Map<String, Object> body) { return (Map<String, Object>) body.get("data"); }

    private static String report(PipelineResult result, Path out) throws Exception {
        return Files.readString(out.resolve(result.manifest().buildId()).resolve(IngestPipelineRunner.REPORT_FILE));
    }

    @Test void officialCardIsSearchableAndLinksToTheJavaEntryPoint() throws Exception {
        String launcher = "samples.terrain.MainPanel";
        String page = "docs/samples.html";
        var result = ingest(temp.resolve("input"), guides -> {
            write(guides.resolve("guides-allowlist.txt"), page + "\n");
            write(guides.resolve(page), """
                    <div class="media"><div class="media-body">
                      <h4 class="media-heading">Terrain wireframe <small>samples.terrain.MainPanel</small></h4>
                      <p>Inspect discontinuities in the elevation mesh.</p>
                      <div class="collapse"><h5>Instructions</h5><ul><li>Toggle the overlay.</li></ul></div>
                      <p><button data-sample="samples.terrain.MainPanel">Run sample</button></p>
                    </div></div>
                    """);
            write(guides.resolveSibling("samples").resolve("samples/terrain/MainPanel.java"), """
                    package samples.terrain;
                    /** Creates the diagnostic terrain layer. */
                    public class MainPanel {}
                    """);
        });
        assertEquals(List.of(), result.failures());
        assertEquals(List.of("2-6"), query(result.buildContext().catalogDbPath(), """
                SELECT source_first_line || '-' || source_last_line FROM knowledge_records
                WHERE source_path = 'docs/samples.html'
                """));
        String description = com.luciadmcp.knowledge.domain.KnowledgeRecord.guideId("1", page, launcher);
        String example = com.luciadmcp.knowledge.domain.KnowledgeRecord.exampleId("1", "samples/terrain/MainPanel.java", launcher, "");
        var config = new ApplicationConfig(temp.resolve("index"), "synthetic", 8766, false);
        var repo = new BundleRepository(config);
        try (var writer = BundleRepository.writer(config.indexRoot())) {
            repo.publish(result);
            repo.activate("1", result.manifest().buildId());
        }
        try (var service = new BundleRepository.Serving(repo); var lease = service.lease()) {
            String search = data(call(lease, "search_knowledge", request("query", "discontinuities elevation mesh"))).toString();
            assertTrue(search.contains(description), search);
            String record = data(call(lease, "get_record", request("recordIds", List.of(description, example), "includeContent", true))).toString();
            assertTrue(record.contains("Toggle the overlay."), record);
            assertTrue(record.contains("Creates the diagnostic terrain layer."), record);
            assertFalse(record.contains("Run sample"), record);
            assertTrue(record.contains(page), record);
            for (var direction : List.of("OUT", "IN")) {
                String seed = direction.equals("OUT") ? description : example;
                var graph = data(call(lease, "get_relationships", request("contractVersion", "read-tools/5", "seed", seed,
                        "family", "CONTEXTUAL", "direction", direction, "types", List.of("DESCRIBES_SAMPLE"))));
                assertTrue(graph.toString().contains("DESCRIBES_SAMPLE"), graph.toString());
                assertTrue(graph.toString().contains(description) && graph.toString().contains(example), graph.toString());
            }
        }
    }

    @Test void allowlistedGuidesAreSearchableFetchableAndLinked() throws Exception {
        var result = ingest(temp.resolve("input"), GuidesRoundtripTest::guides);
        assertFalse(result.aborted(), result.failures().toString());
        assertEquals(List.of(), result.failures());
        var context = result.buildContext();

        List<ReferenceResolution> evidence;
        try (var graph = new SqliteRelationshipStore(context.catalogDbPath())) {
            evidence = graph.guideResolutions(new RelationshipScope("1"));
        }
        var seeAlso = query(context.catalogDbPath(), "SELECT e.type FROM edges e JOIN knowledge_records k ON k.record_id=e.source_id AND k.record_type='GUIDE' ORDER BY e.edge_id");
        assertTrue(seeAlso.stream().allMatch("SEE_ALSO"::equals), seeAlso.toString());
        var byToken = evidence.stream().collect(Collectors.groupingBy(ReferenceResolution::originalToken));
        assertEquals(ReferenceResolution.Status.EXACT, byToken.get("TLcdDemo").getFirst().status());
        assertEquals(ReferenceResolution.Status.AMBIGUOUS, byToken.get("TLcdTwin").getFirst().status());
        assertEquals(2, byToken.get("TLcdTwin").getFirst().candidateIds().size());
        assertEquals(ReferenceResolution.Status.UNRESOLVED, byToken.get("TLcdMissing").getFirst().status());
        assertEquals(ReferenceResolution.Status.UNRESOLVED, byToken.get("TLcdGone").getFirst().status());
        long exact = evidence.stream().filter(r -> r.status() == ReferenceResolution.Status.EXACT).count();
        long ambiguous = evidence.stream().filter(r -> r.status() == ReferenceResolution.Status.AMBIGUOUS).count();
        long unresolved = evidence.stream().filter(r -> r.status() == ReferenceResolution.Status.UNRESOLVED).count();
        assertEquals(exact, seeAlso.size(), "one SEE_ALSO edge per exact name");

        String report = report(result, temp.resolve("input/out"));
        assertTrue(report.contains("\"guides\": {\"allowlist\":\"FOUND\",\"patterns\":2,\"filesSelected\":2,\"filesSkipped\":2,\"filesFailed\":0,\"sectionsStored\":3,"), report);
        assertTrue(report.contains("\"names\":{\"exact\":" + exact + ",\"ambiguous\":" + ambiguous + ",\"unresolved\":" + unresolved + "}"), report);
        assertTrue(report.contains("{\"path\":\"articles/guide/demo.html\",\"status\":\"STORED\",\"sourceKind\":\"guide\",\"originalSource\":null,\"sectionsStored\":2"), report);

        int port;
        try (var socket = new java.net.ServerSocket(0)) { port = socket.getLocalPort(); }
        var config = new ApplicationConfig(temp.resolve("index"), "synthetic", port, false);
        var repo = new BundleRepository(config);
        try (var writer = BundleRepository.writer(config.indexRoot())) { repo.publish(result); repo.activate("1", result.manifest().buildId()); }
        // Serving admits only retained catalog/index data; original inputs are no longer present.
        try(var files=Files.walk(temp.resolve("input/guides"))) { for(Path p:files.filter(Files::isRegularFile).toList())Files.delete(p); }
        try (var service = new BundleRepository.Serving(repo); var lease = service.lease()) {
            Function<Map<String, Object>, Map<String, Object>> search = q -> call(lease, "search_knowledge", q);
            var hits = (List<Map<String, Object>>) data(search.apply(request("query", "Working with demo layers"))).get("hits");
            var guide = hits.stream().filter(h -> "GUIDE".equals(h.get("recordType"))).toList();
            assertFalse(guide.isEmpty(), hits.toString());
            var cited = (Map<String, Object>) ((Map<String, Object>) ((List<?>) guide.getFirst().get("citations")).getFirst()).get("locator");
            assertEquals("articles/guide/demo.html", cited.get("relativePath"));
            var deckHits = (List<Map<String, Object>>) data(search.apply(request("query", "Demo layer basics"))).get("hits");
            assertTrue(deckHits.stream().anyMatch(h -> "GUIDE".equals(h.get("recordType"))), deckHits.toString());

            var filtered=(List<Map<String,Object>>)data(search.apply(request("query","", "mode","BROWSE","sourceKind","pdf"))).get("hits");
            assertEquals(1,filtered.size());assertEquals("pdf",filtered.getFirst().get("sourceKind"));
            var invalid=lease.tools().call("search_knowledge",request("query","layers","sourceKind","ppt"));assertEquals("INVALID_REQUEST",((Map<?,?>)invalid.get("error")).get("code"));
            String running = com.luciadmcp.knowledge.domain.KnowledgeRecord.guideId("1", "articles/guide/demo.html", "_running");
            var fetched = call(lease, "get_record", request("recordIds", List.of(running), "includeContent", true));
            var record = ((List<Map<String, Object>>) data(fetched).get("records")).getFirst();
            assertEquals("FOUND", record.get("status"), fetched.toString());
            String json = Wire.JSON.valueToTree(record).toString();
            assertTrue(json.contains("\"relativePath\":\"articles/guide/demo.html\""), json);
            assertTrue(json.contains("\"anchor\":\"_running\""), json);
            assertTrue(json.contains("\"section\":\"Running the demo\""), json);
            assertTrue(json.contains("demo.start();"), json);
            assertFalse(json.contains("Getting Started") || json.contains("Not available") || json.contains("App.page"), json);

            String deck = com.luciadmcp.knowledge.domain.KnowledgeRecord.guideId("1", "decks/Demo deck.md", "Demo layer basics");
            var deckRecord = Wire.JSON.valueToTree(call(lease, "get_record", request("recordIds", List.of(deck), "includeContent", true))).toString();
            assertTrue(deckRecord.contains("\"label\":\"pages\",\"text\":\"1-2\""), deckRecord);
            assertTrue(deckRecord.contains("\"kind\":\"NOTE\",\"label\":\"notes\""), deckRecord);
            assertTrue(deckRecord.contains("\"original\":{\"sourceKind\":\"pdf\",\"relativePath\":\"Demo deck.pdf\""),deckRecord);
            assertTrue(deckRecord.contains("\"range\":{\"first\":1,\"last\":2}"),deckRecord);
            assertTrue(deckRecord.contains("\"lines\":{\"first\":"), deckRecord);

            var links = call(lease, "get_relationships", request("seed", running, "types", List.of("SEE_ALSO")));
            var edges = (List<Map<String, Object>>) data(links).get("edges");
            // The two exact Javadoc links of the section, and the exact name in its code listing.
            assertEquals(List.of("com.luciad.demo.TLcdDemo", "p.T", "p.T#run()"), edges.stream().map(e -> (String) e.get("targetId")).sorted().toList(), links.toString());
            assertTrue(edges.stream().allMatch(e -> e.get("sourceId").equals(running)));
            var usedBy = call(lease, "get_relationships", request("seed", "com.luciad.demo.TLcdDemo", "direction", "IN", "types", List.of("SEE_ALSO")));
            var sources = ((List<Map<String, Object>>) data(usedBy).get("edges")).stream().map(e -> (String) e.get("sourceId")).toList();
            assertTrue(sources.contains(running), usedBy.toString());
            var summary = MvpConnectionTest.summary(usedBy, running);
            assertEquals("GUIDE", summary.get("recordType"));
            assertEquals(running, summary.get("recordId"));
            assertNull(summary.get("kind"));
            assertEquals("Working with demo layers > Running the demo", summary.get("signature"));
            assertEquals("Call run on a T, or see TLcdGone.", summary.get("summary"));
            assertEquals("_running", ((Map<?, ?>) summary.get("locator")).get("anchor"));
        }
    }

    private static void png(Path file, int width, int height) {
        try {
            Files.createDirectories(file.getParent());
            javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", file.toFile());
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    /** Story 3.13: a stored article picture is listed, with its file hash, when its section is fetched. */
    @Test void articlePicturesAreStoredFetchedAndCounted() throws Exception {
        var result = ingest(temp.resolve("input"), g -> {
            write(g.resolve("guides-allowlist.txt"), "articles/**/*.html\n");
            write(g.resolve("articles/guide/pictures.html"), """
                    <html><body><div class="navbar"><img src="../img/logo.png" alt="Hexagon"></div><div id="content">
                    <div class="sect1"><h2 id="_map">The map</h2><div class="sectionbody">
                    <div class="paragraph"><p>Press <span class="image"><img src="images/icon.png" alt="open icon"></span> to open.</p></div>
                    <div class="imageblock"><div class="content"><img src="images/map.png" alt="map view"></div><div class="title">Figure 1. Labels on a map</div></div>
                    </div></div></div></body></html>
                    """);
            png(g.resolve("articles/img/logo.png"), 120, 40);
            png(g.resolve("articles/guide/images/icon.png"), 16, 16);
            png(g.resolve("articles/guide/images/map.png"), 320, 200);
        });
        assertFalse(result.aborted(), result.failures().toString());
        assertEquals(List.of(), result.failures());
        String report = report(result, temp.resolve("input/out"));
        assertTrue(report.contains("\"pictures\":{\"found\":3,\"stored\":1,\"outsideContent\":1,\"icons\":1,\"unresolved\":0}"), report);

        int port;
        try (var socket = new java.net.ServerSocket(0)) { port = socket.getLocalPort(); }
        var config = new ApplicationConfig(temp.resolve("index"), "synthetic", port, false);
        var repo = new BundleRepository(config);
        try (var writer = BundleRepository.writer(config.indexRoot())) { repo.publish(result); repo.activate("1", result.manifest().buildId()); }
        String hash = com.luciadmcp.knowledge.domain.ContentHashes.sourceHash(Files.readAllBytes(temp.resolve("input/guides/articles/guide/images/map.png")));
        try (var service = new BundleRepository.Serving(repo); var lease = service.lease()) {
            String id = com.luciadmcp.knowledge.domain.KnowledgeRecord.guideId("1", "articles/guide/pictures.html", "_map");
            String json = Wire.JSON.valueToTree(call(lease, "get_record", request("recordIds", List.of(id), "includeContent", true))).toString();
            assertTrue(json.contains("\"kind\":\"PICTURE\",\"label\":\"picture\",\"text\":\"Figure 1. Labels on a map\""), json);
            assertTrue(json.contains("\"picture\":{\"relativePath\":\"articles/guide/images/map.png\",\"sha256\":\"" + hash
                    + "\",\"mediaType\":\"image/png\",\"width\":320,\"height\":200,\"alt\":\"map view\"}"), json);
            assertFalse(json.contains("icon.png") || json.contains("logo.png"), json);
        }
    }

    private static Map<String, Object> call(BundleRepository.Serving.Lease lease, String tool, Map<String, Object> request) {
        var body = lease.tools().uncompacted(tool, request);
        Wire.validate(tool + ".response", body);
        assertNull(body.get("error"), body.toString());
        return body;
    }

    /** Raw rows, read with plain JDBC so example and guide sourced edges are included. */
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

    private record Snapshot(List<String> records, List<String> edges, List<String> evidence) {}

    private static Snapshot snapshot(PipelineResult result) {
        Path db = result.buildContext().catalogDbPath();
        return new Snapshot(query(db, "SELECT record_id,record_type FROM knowledge_records ORDER BY record_id"),
                query(db, "SELECT edge_id,source_id,type,target_id,evidence FROM edges ORDER BY edge_id"),
                query(db, "SELECT source_id,type,token,locator,status,kind,reason,selected_id FROM reference_resolutions ORDER BY source_id,type,token,locator"));
    }

    @Test void guidesWithoutAnAllowlistBuildTheSameAsAnEmptyGuidesFolder() throws Exception {
        var without = ingest(temp.resolve("no-allowlist"), g -> {
            write(g.resolve("articles/guide/demo.html"), ARTICLE);
            write(g.resolve("decks/Demo deck.md"), DECK);
        });
        var empty = ingest(temp.resolve("empty"), g -> { });
        assertEquals(List.of(), without.failures());
        assertNotEquals(without.manifest().buildId(), empty.manifest().buildId());
        var a = snapshot(without);
        var b = snapshot(empty);
        assertEquals(b, a);
        assertTrue(a.records().stream().noneMatch(r -> r.endsWith("|GUIDE")));
        assertFalse(a.records().isEmpty());
        String report = report(without, temp.resolve("no-allowlist/out"));
        assertTrue(report.contains("\"guides\": {\"allowlist\":\"NOT_FOUND\",\"patterns\":0,\"filesSelected\":0,\"filesSkipped\":2,"), report);
        assertTrue(report(empty, temp.resolve("empty/out")).contains("\"allowlist\":\"NOT_FOUND\""));
    }

    @Test void anAllowlistWithOnlyCommentsBuildsTheSameAsAnEmptyGuidesFolder() throws Exception {
        var commented = ingest(temp.resolve("commented"), g -> {
            write(g.resolve("guides-allowlist.txt"), "# nothing chosen yet\n\n   \n# articles/**/*.html\n");
            write(g.resolve("articles/guide/demo.html"), ARTICLE);
            write(g.resolve("decks/Demo deck.md"), DECK);
        });
        var empty = ingest(temp.resolve("empty"), g -> { });
        assertEquals(List.of(), commented.failures());
        assertEquals(snapshot(empty), snapshot(commented));
        String report = report(commented, temp.resolve("commented/out"));
        assertTrue(report.contains("\"guides\": {\"allowlist\":\"FOUND\",\"patterns\":0,\"filesSelected\":0,\"filesSkipped\":2,"), report);
    }

    @Test void storesRejectGuideEdgesAndEvidenceOutsideTheGuideRules() throws Exception {
        var result = ingest(temp.resolve("input"), GuidesRoundtripTest::guides);
        assertEquals(List.of(), result.failures());
        var context = result.buildContext();
        Path db = context.catalogDbPath();
        String running = com.luciadmcp.knowledge.domain.KnowledgeRecord.guideId("1", "articles/guide/demo.html", "_running");
        try (var graph = new SqliteRelationshipStore(db)) {
            assertThrows(IllegalArgumentException.class, () -> graph.putRecordLink("1", running,
                    com.luciadmcp.knowledge.domain.RelationshipType.USES_TYPE, "com.luciad.demo.TLcdDemo", "name TLcdDemo"));
            assertThrows(IllegalArgumentException.class, () -> graph.putRecordLink("1", running,
                    com.luciadmcp.knowledge.domain.RelationshipType.SEE_ALSO, "com.luciad.demo.TLcdDemo", ""));
            var stored = graph.guideResolutions(new RelationshipScope("1")).stream()
                    .filter(r -> r.sourceId().equals(running)).findFirst().orElseThrow();
            assertEquals("_running", stored.sourceAnchor());
            var wrongPath = new ReferenceResolution(stored.sdkVersion(), stored.sourceId(), "articles/guide/other.html", stored.sourceAnchor(),
                    stored.relationshipType(), "TLcdOther", "", ReferenceResolution.Status.UNRESOLVED, ReferenceResolution.Kind.SIMPLE_NAME,
                    ReferenceResolution.Reason.MISSING_NAME, List.of(), "");
            var wrongAnchor = new ReferenceResolution(stored.sdkVersion(), stored.sourceId(), stored.sourcePath(), "_other",
                    stored.relationshipType(), "TLcdOther", "", ReferenceResolution.Status.UNRESOLVED, ReferenceResolution.Kind.SIMPLE_NAME,
                    ReferenceResolution.Reason.MISSING_NAME, List.of(), "");
            assertThrows(IllegalStateException.class, () -> graph.putResolution(wrongPath));
            assertThrows(IllegalStateException.class, () -> graph.putResolution(wrongAnchor));
        }

        java.util.function.Supplier<List<com.luciadmcp.knowledge.domain.BuildValidator.Reason>> validate = () -> {
            try (var catalog = new com.luciadmcp.knowledge.catalog.sqlite.SqliteCatalogStore(db)) {
                return List.copyOf(catalog.validateBuild(new com.luciadmcp.knowledge.domain.StandardBuildValidator(),
                        com.luciadmcp.knowledge.domain.BuildValidator.Operation.CLI, context.buildId(), context.sdkVersion()).reasons());
            } catch (Exception e) { throw new IllegalStateException(e); }
        };
        assertEquals(List.of(), validate.get());
        String target = query(db, "SELECT target_id FROM edges WHERE source_id='" + running + "' ORDER BY edge_id LIMIT 1").getFirst();
        // Edges written past the store API: a guide source with another type, or with empty evidence, fails validation.
        for (Object[] bad : new Object[][] {{com.luciadmcp.knowledge.domain.RelationshipType.USES_TYPE, "name TLcdDemo"},
                {com.luciadmcp.knowledge.domain.RelationshipType.SEE_ALSO, ""}}) {
            var type = (com.luciadmcp.knowledge.domain.RelationshipType) bad[0];
            String evidence = (String) bad[1];
            String edgeId = com.luciadmcp.knowledge.domain.ContentHashes.relationshipHash("1", running, type, target, evidence);
            try (var connection = java.sql.DriverManager.getConnection("jdbc:sqlite:" + db.toAbsolutePath());
                    var insert = connection.prepareStatement("INSERT INTO edges (edge_id, sdk_version, source_id, type, target_id, evidence) VALUES (?,?,?,?,?,?)")) {
                insert.setString(1, edgeId); insert.setString(2, "1"); insert.setString(3, running);
                insert.setString(4, type.name()); insert.setString(5, target); insert.setString(6, evidence);
                insert.executeUpdate();
                assertTrue(validate.get().contains(com.luciadmcp.knowledge.domain.BuildValidator.Reason.INVALID_IDENTITY), type + " '" + evidence + "'");
                try (var delete = connection.prepareStatement("DELETE FROM edges WHERE edge_id=?")) { delete.setString(1, edgeId); delete.executeUpdate(); }
            }
        }
        assertEquals(List.of(), validate.get());
    }

    @Test void aMalformedGuideIsARecoverableFailureAndTheOthersAreStored() throws Exception {
        var result = ingest(temp.resolve("input"), g -> {
            guides(g);
            try { Files.write(g.resolve("articles/guide/broken.html"), new byte[] {'<', 'p', '>', (byte) 0xC3, (byte) 0x28}); }
            catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        });
        assertFalse(result.aborted());
        assertEquals(1, result.failures().size(), result.failures().toString());
        var failure = result.failures().getFirst();
        assertEquals(PipelineStage.EXAMPLES_WORKFLOWS, failure.stage());
        assertEquals(FailureSeverity.RECOVERABLE, failure.severity());
        assertTrue(failure.message().contains("articles/guide/broken.html") && failure.message().contains("not valid UTF-8"), failure.message());
        assertTrue(snapshot(result).records().stream().filter(r -> r.endsWith("|GUIDE")).count() == 3);
        String report = report(result, temp.resolve("input/out"));
        assertTrue(report.contains("\"filesSelected\":3,\"filesSkipped\":2,\"filesFailed\":1,"), report);
        assertTrue(report.contains("{\"path\":\"articles/guide/broken.html\",\"status\":\"FAILED\""), report);
    }
}
