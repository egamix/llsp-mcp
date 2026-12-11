package com.luciadmcp.knowledge.cli.pipeline;

import static com.luciadmcp.knowledge.mcp.Wire.map;
import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource;
import com.luciadmcp.knowledge.cli.BundleRepository;
import com.luciadmcp.knowledge.cli.CliMain;
import com.luciadmcp.knowledge.cli.IngestArguments;
import com.luciadmcp.knowledge.cli.embed.EmbeddingRun;
import com.luciadmcp.knowledge.cli.embed.EmbeddingSelection;
import com.luciadmcp.knowledge.cli.embed.PassageEmbedder;
import com.luciadmcp.knowledge.cli.embed.PictureEmbeddingRun;
import com.luciadmcp.knowledge.cli.testsupport.EgressGuard;
import com.luciadmcp.knowledge.config.ApplicationConfig;
import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.embeddings.onnx.EmbeddingProbe;
import com.luciadmcp.knowledge.embeddings.onnx.EmbeddingText;
import com.luciadmcp.knowledge.embeddings.onnx.ModelFolder;
import com.luciadmcp.knowledge.embeddings.onnx.OnnxEmbedder;
import com.luciadmcp.knowledge.embeddings.onnx.RerankerFolder;
import com.luciadmcp.knowledge.mcp.Wire;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Builds, publishes and serves vectors with a small fake model; the model files are placeholders. */
class HybridBuildTest {
    private static final PrintStream SILENT = new PrintStream(OutputStream.nullOutputStream());
    @TempDir Path temp;

    /** Bag of words on 768 dimensions, with one synonym so meaning and keywords differ. */
    private static float[] vector(String input) {
        float[] vector = new float[768];
        String text = input.startsWith("title: ") ? input.substring(7).replaceFirst(" \\| text: ", " ")
                : input.replaceFirst("^task: search result \\| query: ", "");
        for (String word : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
            if (!word.isEmpty()) vector[Math.floorMod((word.equals("rotor") ? "spins" : word).hashCode(), 768)]++;
        return OnnxEmbedder.normalized(vector);
    }

    private static final class Fake implements PassageEmbedder {
        final AtomicInteger embedded = new AtomicInteger();
        final EmbeddingFingerprint.Producer producer;
        int failAfter = Integer.MAX_VALUE;
        float skew;
        boolean changed;
        Fake(String version) {
            producer = new EmbeddingFingerprint.Producer(EmbeddingFingerprint.Runtime.OLLAMA, "fake", "e".repeat(64), version, EmbeddingProbe.DIGEST);
        }
        public EmbeddingFingerprint.Producer producer() { return producer; }
        public List<float[]> embed(List<String> inputs) {
            return inputs.stream().map(input -> {
                if (!EmbeddingProbe.INPUTS.contains(input) && embedded.incrementAndGet() > failAfter) throw new IllegalStateException("interrupted");
                float[] vector = vector(input);
                vector[0] += skew;
                return OnnxEmbedder.normalized(vector);
            }).toList();
        }
        public void verifyUnchanged() { if (changed) throw new IllegalStateException("changed"); }
        public int workers() { return 1; }
        public int batch() { return 2; }
        public void close() { }
    }

    private static Embedder queryEmbedder(ModelFolder folder) {
        return new Embedder() {
            public EmbeddingFingerprint.Model model() { return folder.model(); }
            public float[] embed(String text, Role role) { return vector(EmbeddingText.query(text)); }
            public void close() { }
        };
    }

    private IngestArguments args(String name) throws Exception {
        var base = StructuredDocumentationRoundtripTest.args(temp.resolve(name));
        StructuredDocumentationRoundtripTest.copy(StructuredDocumentationRoundtripTest.fixtures().resolve("modern"), base.javadoc());
        Files.writeString(base.javadoc().resolve("p/U.html"), MvpConnectionTest.SUBTYPE);
        Files.createDirectories(base.samples().resolve("demo"));
        Files.writeString(base.samples().resolve("demo/Spinner.java"),
                "package demo;\nimport p.T;\n/** Spins a widget. */\npublic class Spinner {\n  void spinWidget(T t) {\n    t.run();\n    t.run();\n  }\n}\n");
        try (var files = Files.walk(base.javadoc())) {
            for (Path p : files.filter(Files::isRegularFile).toList()) Files.writeString(p, Files.readString(p).replace("<a href=\"\">Empty</a>", "Empty"));
        }
        Path model = modelFolder(temp.resolve(name).resolve("model"));
        return new IngestArguments(base.javadoc(), base.samples(), base.guides(), model, base.out(), base.trainings(), base.sdkVersion());
    }

    private static Path modelFolder(Path root) throws Exception {
        Files.createDirectories(root.resolve("onnx"));
        for (String file : List.of("tokenizer.json", "onnx/model_quantized.onnx", "onnx/model_quantized.onnx_data")) Files.writeString(root.resolve(file), file);
        return root;
    }

    private static IngestArguments withoutModel(IngestArguments a, Path none) {
        return new IngestArguments(a.javadoc(), a.samples(), a.guides(), none, a.out(), a.trainings(), a.sdkVersion());
    }

    private static PipelineResult ingest(IngestArguments args) {
        return IngestPipelineRunner.withCatalogStage(FailurePolicy.COLLECT_AND_CONTINUE, args).runToResult(args);
    }

    private static EmbeddingFingerprint embed(IngestArguments args, BuildContext context, PassageEmbedder embedder) {
        return embed(args, context, embedder, false);
    }

    private static EmbeddingFingerprint embed(IngestArguments args, BuildContext context, PassageEmbedder embedder, boolean newTextVectors) {
        Function<List<String>, List<float[]>> reference = inputs -> inputs.stream().map(HybridBuildTest::vector).toList();
        try (var source = new SqliteSymbolSource(context.catalogDbPath())) {
            return EmbeddingRun.execute(args.out(), context.stagingDir(), source, ModelFolder.open(args.model()).model(), embedder, reference, newTextVectors, SILENT);
        }
    }

    /** A complete build: ingest stops for vectors, embed saves them, ingest finishes. */
    private PipelineResult build(IngestArguments args) {
        var stopped = ingest(args);
        embed(args, stopped.buildContext(), new Fake("1"));
        var result = ingest(args);
        assertFalse(result.aborted(), result.failures().toString());
        return result;
    }

    private ApplicationConfig config(Path model, boolean fallback) {
        return new ApplicationConfig(temp.resolve("index"), "synthetic", 8770, false, Optional.ofNullable(model), fallback);
    }

    private ApplicationConfig published(PipelineResult result, Path model) {
        var config = config(model, false);
        var repository = new BundleRepository(config);
        try (var writer = BundleRepository.writer(config.indexRoot())) { repository.publish(result); repository.activate("1", result.manifest().buildId()); }
        return config;
    }

    private static Map<String, Object> call(BundleRepository.Serving service, String tool, Object... pairs) {
        var request = map("contractVersion", "read-tools/4");
        for (int i = 0; i < pairs.length; i += 2) request.put((String) pairs[i], pairs[i + 1]);
        try (var lease = service.lease()) {
            var response = lease.tools().call(tool, request);
            Wire.validate(tool + ".response", response);
            return response;
        }
    }

    private static List<Map<String, Object>> hits(Map<String, Object> response) {
        assertNull(response.get("error"), response.toString());
        return (List<Map<String, Object>>) ((Map<?, ?>) response.get("data")).get("hits");
    }
    private static Map<String, Object> vectorSearch(BundleRepository.Serving service) {
        return (Map<String, Object>) ((Map<?, ?>) call(service, "index_status").get("data")).get("vectorSearch");
    }
    private static String errorCode(Map<String, Object> response) { return Wire.JSON.valueToTree(response).path("error").path("code").asText(); }

    @Test void ingestWithoutSavedVectorsStopsAndResumesAfterEmbed() throws Exception {
        var args = args("input");
        var stopped = ingest(args);
        assertTrue(stopped.aborted());
        var failure = stopped.failures().getLast();
        assertEquals(PipelineStage.EMBEDDINGS, failure.stage());
        assertTrue(failure.message().contains("run the embed command for build " + stopped.manifest().buildId()), failure.message());
        assertThrows(IllegalStateException.class, () -> new BundleRepository(config(args.model(), false)).publish(stopped));
        String aborted = Files.readString(args.out().resolve(stopped.manifest().buildId()).resolve("ingestion-report.json"));
        assertTrue(aborted.contains("{\"stage\": \"VECTOR_INDEX\", \"status\": \"NOT_RUN\"}"), aborted);

        // An interrupted embed keeps what it saved but selects nothing.
        var interrupted = new Fake("1");
        interrupted.failAfter = 4;
        assertThrows(IllegalStateException.class, () -> embed(args, stopped.buildContext(), interrupted));
        assertTrue(EmbeddingSelection.read(stopped.buildContext().stagingDir()).isEmpty());
        assertTrue(ingest(args).aborted());
        var resumed = new Fake("1");
        var fingerprint = embed(args, stopped.buildContext(), resumed);
        var repeated = new Fake("1");
        assertEquals(fingerprint, embed(args, stopped.buildContext(), repeated));
        assertEquals(0, repeated.embedded.get(), "saved vectors are reused");
        assertTrue(resumed.embedded.get() > 0);

        EgressGuard.assertInstalledAndTrips();
        EgressGuard.arm();
        PipelineResult result;
        try { result = ingest(args); } finally { EgressGuard.disarm(); }
        assertEquals(List.of(), EgressGuard.violations());
        assertFalse(result.aborted(), result.failures().toString());
        assertEquals(fingerprint, result.manifest().embedding());
        assertTrue(result.manifest().capabilities().contains("vector-search"));
        var report = Wire.JSON.readTree(args.out().resolve(result.manifest().buildId()).resolve("ingestion-report.json").toFile());
        Wire.validate("ingestion-report", report);
        assertEquals(fingerprint.digest(), report.path("embeddings").path("fingerprint").asText());
        assertTrue(report.path("embeddings").path("recordsEmbedded").asLong() > 0);
        var skipped = report.path("embeddings").path("recordsSkipped");
        long records = report.path("embeddings").path("recordsEmbedded").asLong() + skipped.path("signatureOnly").asLong()
                + skipped.path("navigation").asLong() + skipped.path("empty").asLong();
        try (var source = new SqliteSymbolSource(result.buildContext().catalogDbPath())) {
            assertEquals(source.documentationIdsAfter("", 128).size(), records, "every record is embedded or counted as skipped");
        }
    }

    @Test void otherVectorsSelectedLaterRebuildTheIndex() throws Exception {
        var args = args("input");
        var first = build(args);
        // Another Ollama version is another text identity: every passage would be embedded again, so it needs the flag.
        var refused = new Fake("2");
        String reason = assertThrows(IllegalStateException.class, () -> embed(args, first.buildContext(), refused)).getMessage();
        assertTrue(reason.startsWith("TEXT_VECTORS_NOT_REUSED: saved text vectors are from fake 1 ("), reason);
        assertTrue(reason.contains("this run uses fake 2"), reason);
        assertEquals(0, refused.embedded.get());
        var changed = embed(args, first.buildContext(), new Fake("2"), true);
        var second = ingest(args);
        assertFalse(second.aborted(), second.failures().toString());
        assertEquals(first.manifest().buildId(), second.manifest().buildId());
        assertEquals(changed, second.manifest().embedding());
        assertNotEquals(first.manifest().embedding().digest(), changed.digest());
        published(second, args.model());
    }

    @Test void aSealedBundleRefusesOtherVectorsAndAcceptsTheSameOnes() throws Exception {
        var args = args("input");
        var first = build(args);
        var repository = new BundleRepository(published(first, args.model()));
        repository.publish(first);
        var other = new Fake("2");
        other.skew = 0.01f;
        embed(args, first.buildContext(), other, true);
        var second = ingest(args);
        assertFalse(second.aborted(), second.failures().toString());
        assertEquals(first.manifest().buildId(), second.manifest().buildId());
        String message = assertThrows(IllegalStateException.class, () -> repository.publish(second)).getMessage();
        assertTrue(message.startsWith("BUILD_INVALID: EMBEDDING_DIFFERS: " + first.manifest().buildId()), message);
        try (var sealed = repository.validate("1", first.manifest().buildId())) {
            assertEquals(first.manifest().embedding(), sealed.manifest.embedding());
        }
        // Selecting the published vectors again makes the build publishable again.
        embed(args, first.buildContext(), new Fake("1"));
        repository.publish(ingest(args));
    }

    @Test void vectorsFromAnUnprovenOrChangedRuntimeAreRefused() throws Exception {
        var args = args("input");
        var context = ingest(args).buildContext();
        var skewed = new Fake("1");
        skewed.skew = 3;
        assertTrue(assertThrows(IllegalArgumentException.class, () -> embed(args, context, skewed)).getMessage().startsWith("EMBEDDING_NOT_EQUIVALENT"));
        assertEquals(0, skewed.embedded.get(), "nothing is saved before the probe passes");
        var changed = new Fake("1");
        changed.changed = true;
        assertThrows(IllegalStateException.class, () -> embed(args, context, changed));
        assertTrue(EmbeddingSelection.read(context.stagingDir()).isEmpty());
        var again = new Fake("1");
        embed(args, context, again);
        assertTrue(again.embedded.get() > 0, "vectors of the changed run were dropped");
    }

    @Test void buildIdentityFollowsTheModelOnlyWhenOneIsGiven() throws Exception {
        var with = args("input");
        String keyword = BuildContext.forInputs(withoutModel(with, temp.resolve("none"))).buildId(), vectors = BuildContext.forInputs(with).buildId();
        assertNotEquals(keyword, vectors);
        Files.writeString(with.model().resolve("tokenizer.json"), "changed");
        assertNotEquals(vectors, BuildContext.forInputs(with).buildId());
        Files.delete(with.model().resolve("tokenizer.json"));
        assertThrows(IllegalStateException.class, () -> BuildContext.forInputs(with), "a partial model folder is never ignored");
    }

    @Test void servesFusedResultsAndEveryMode() throws Exception {
        var args = args("input");
        var config = published(build(args), args.model());
        EgressGuard.assertInstalledAndTrips();
        EgressGuard.arm();
        try (var service = new BundleRepository.Serving(new BundleRepository(config, HybridBuildTest::queryEmbedder))) {
            var status = (Map<?, ?>) call(service, "index_status").get("data");
            assertEquals("HYBRID", status.get("mode"));
            assertEquals("ACTIVE", vectorSearch(service).get("state"));
            assertTrue(((List<?>) status.get("capabilities")).contains("vector-search"));

            // "rotor" appears nowhere; only the fake model's synonym finds the sample that spins.
            assertEquals(List.of(), hits(call(service, "search_knowledge", "query", "rotor", "mode", "LEXICAL")));
            var fused = hits(call(service, "search_knowledge", "query", "rotor"));
            assertEquals("EXAMPLE", fused.getFirst().get("recordType"));
            assertEquals("VECTOR", fused.getFirst().get("matchedBy"));
            assertEquals(fused, hits(call(service, "search_knowledge", "query", "rotor", "mode", "HYBRID")));
            var both = hits(call(service, "search_knowledge", "query", "spins a widget"));
            assertEquals("LEXICAL_AND_VECTOR", both.getFirst().get("matchedBy"));
            assertEquals(both.size(), both.stream().map(h -> h.get("recordId")).distinct().count());

            var exact = hits(call(service, "search_knowledge", "query", "p.T#run()"));
            assertEquals("COORDINATE", exact.getFirst().get("matchedBy"));
            assertTrue(exact.size() > 1);
            for (var hit : hits(call(service, "search_knowledge", "query", "spins", "kinds", List.of("AUTHORITATIVE_FACT"))))
                assertEquals("AUTHORITATIVE_FACT", hit.get("knowledgeKind"));
            assertEquals(List.of(), hits(call(service, "search_knowledge", "query", "rotor", "sourceKind", "pdf")));
            assertFalse(hits(call(service, "search_knowledge", "query", "", "mode", "BROWSE")).isEmpty());

            // Earlier contract versions stay keyword-only.
            for (String version : List.of("read-tools/2", "read-tools/3")) {
                assertEquals(List.of(), hits(call(service, "search_knowledge", "contractVersion", version, "query", "rotor")));
                assertEquals("INVALID_REQUEST", errorCode(call(service, "search_knowledge", "contractVersion", version, "query", "rotor", "mode", "HYBRID")));
                var earlier = (Map<?, ?>) call(service, "index_status", "contractVersion", version).get("data");
                assertFalse(earlier.containsKey("vectorSearch"));
                assertEquals("LEXICAL", earlier.get("mode"));
            }
            String token = (String) call(service, "search_knowledge", "query", "widget", "pageSize", 1).get("continuation");
            assertNotNull(token);
            assertEquals(1, hits(call(service, "search_knowledge", "query", "widget", "pageSize", 1, "continuation", token)).size());
            assertEquals("INVALID_CONTINUATION", errorCode(call(service, "search_knowledge", "query", "widget", "pageSize", 1, "mode", "LEXICAL", "continuation", token)));
        } finally { EgressGuard.disarm(); }
        assertEquals(List.of(), EgressGuard.violations());
    }

    /** A multimodal fake: text as {@link #vector}, every picture as the words in {@code seen}. */
    private static final class FakePictures implements PictureEmbeddingRun.PictureEmbedder {
        final AtomicInteger pictures = new AtomicInteger();
        final EmbeddingFingerprint.Producer producer =
                new EmbeddingFingerprint.Producer(EmbeddingFingerprint.Runtime.OLLAMA, "fake-vision", "f".repeat(64), "1", EmbeddingProbe.DIGEST);
        float skew;
        public EmbeddingFingerprint.Producer producer() { return producer; }
        public List<float[]> embed(List<String> texts) {
            return texts.stream().map(t -> { float[] v = vector(t); v[0] += skew; return OnnxEmbedder.normalized(v); }).toList();
        }
        public List<float[]> embedPictures(List<byte[]> files) {
            pictures.addAndGet(files.size());
            return files.stream().map(f -> vector("gearbox")).toList();
        }
        public void verifyUnchanged() { }
    }

    /** --picture-descriptions puts each written description into the picture block of a Javadoc page and of a guide. */
    @Test void pictureDescriptionsReachTheJavadocAndGuidePictureBlocks() throws Exception {
        var args = args("described");
        Path page = args.javadoc().resolve("p/T.html");
        Files.writeString(page, Files.readString(page).replace("<p>Second caveat.</p>", "<p>Second caveat.</p><p><img src=\"doc-files/t.png\" alt=\"Diagram\"></p>"));
        Path diagram = Files.createDirectories(args.javadoc().resolve("p/doc-files")).resolve("t.png");
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(200, 120, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", diagram.toFile());
        Files.createDirectories(args.guides());
        Files.writeString(args.guides().resolve("guides-allowlist.txt"), "articles/**/*.html\n");
        Path map = Files.createDirectories(args.guides().resolve("articles/x/images")).resolve("map.png");
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(300, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB), "png", map.toFile());
        Files.writeString(args.guides().resolve("articles/x/labels.html"), """
                <html><body><div id="content"><div class="sect1"><h2 id="_labels">Labels</h2><div class="sectionbody">
                  <div class="paragraph"><p>Labels are placed on the map.</p></div>
                  <div class="imageblock"><div class="content"><img src="images/map.png" alt="map"></div><div class="title">Figure 1. Labels on the map</div></div>
                </div></div></div></body></html>
                """);
        Path descriptions = Files.createDirectories(temp.resolve("descriptions"));
        Files.writeString(descriptions.resolve("batch-01.jsonl"),
                "{\"sha256\": \"" + sha256(diagram) + "\", \"kind\": \"UML class diagram\", \"summary\": \"Boxes for the T class.\", \"description\": \"T calls run.\", \"searchTerms\": [\"widget\"]}\n"
                + "{\"sha256\": \"" + sha256(map) + "\", \"kind\": \"rendered map\", \"summary\": \"Roads with their labels.\", \"description\": \"Street names along roads.\"}\n");

        var described = new IngestArguments(args.javadoc(), args.samples(), args.guides(), temp.resolve("none"), args.out(), args.trainings(),
                args.sdkVersion(), Optional.empty(), Optional.empty(), false, Optional.of(descriptions));
        var result = ingest(described);
        assertFalse(result.aborted(), result.failures().toString());
        var texts = new ArrayList<String>();
        try (var source = new SqliteSymbolSource(result.buildContext().catalogDbPath(), BuildValidator.Operation.CLI)) {
            for (var ids = source.documentationIdsAfter("", 256); !ids.isEmpty(); ids = source.documentationIdsAfter(ids.getLast(), 256))
                for (String id : ids)
                    for (var section : source.sections(id, 0, 256))
                        for (var block : section.blocks()) if (block.picture().isPresent()) texts.add(section.locator().relativePath() + " " + block.text());
        }
        assertTrue(texts.stream().anyMatch(t -> t.startsWith("p/T.html") && t.contains("Picture (UML class diagram): Boxes for the T class. T calls run. Search terms: widget.")), texts.toString());
        assertTrue(texts.stream().anyMatch(t -> t.startsWith("articles/x/labels.html") && t.contains("Roads with their labels. Street names along roads.")), texts.toString());
    }

    private static String sha256(Path file) throws Exception {
        return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    }

    @Test void picturesAreEmbeddedBesideTheTextAndFoundBySearch() throws Exception {
        var args = args("input");
        // A class diagram in the type description of p.T; its caption has no word of the query.
        Path page = args.javadoc().resolve("p/T.html");
        Files.writeString(page, Files.readString(page).replace("<p>Second caveat.</p>", "<p>Second caveat.</p><p><img src=\"doc-files/t.png\" alt=\"Diagram\"></p>"));
        Files.createDirectories(args.javadoc().resolve("p/doc-files"));
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(200, 120, java.awt.image.BufferedImage.TYPE_INT_RGB), "png",
                args.javadoc().resolve("p/doc-files/t.png").toFile());

        var stopped = ingest(args);
        assertEquals(List.of(PipelineStage.EMBEDDINGS), stopped.failures().stream().map(f -> f.stage()).distinct().toList(), stopped.failures().toString());
        var context = stopped.buildContext();
        var text = embed(args, context, new Fake("1"));
        Function<List<String>, List<float[]>> reference = inputs -> inputs.stream().map(HybridBuildTest::vector).toList();
        var folders = new PictureEmbeddingRun.Folders(List.of(args.javadoc()));

        EmbeddingFingerprint fingerprint;
        try (var source = new SqliteSymbolSource(context.catalogDbPath())) {
            // A model whose text vectors differ from the in-app model is refused before any picture is embedded.
            var other = new FakePictures();
            other.skew = 1;
            assertThrows(IllegalArgumentException.class, () -> PictureEmbeddingRun.execute(args.out(), source, text, other, reference, folders, SILENT));
            assertEquals(0, other.pictures.get());
            // Without the picture file the run fails before saving anything.
            var empty = new PictureEmbeddingRun.Folders(List.of(Files.createDirectories(temp.resolve("empty"))));
            var unreadable = assertThrows(IllegalStateException.class,
                    () -> PictureEmbeddingRun.execute(args.out(), source, text, new FakePictures(), reference, empty, SILENT));
            assertTrue(unreadable.getMessage().startsWith("PICTURES_UNREADABLE: 1 picture files"), unreadable.getMessage());

            var model = new FakePictures();
            fingerprint = PictureEmbeddingRun.execute(args.out(), source, text, model, reference, folders, SILENT);
            assertEquals(1, model.pictures.get());
            var again = new FakePictures();
            assertEquals(fingerprint, PictureEmbeddingRun.execute(args.out(), source, text, again, reference, folders, SILENT));
            assertEquals(0, again.pictures.get(), "saved picture vectors are reused");
        }
        // Text vectors keep their identity; the build identity covers both.
        assertEquals(text.digest(), fingerprint.textDigest());
        assertNotEquals(text.digest(), fingerprint.digest());
        EmbeddingSelection.write(context.stagingDir(), fingerprint);

        var result = ingest(args);
        assertFalse(result.aborted(), result.failures().toString());
        assertEquals(fingerprint, result.manifest().embedding());
        var report = Wire.JSON.readTree(args.out().resolve(result.manifest().buildId()).resolve("ingestion-report.json").toFile());
        Wire.validate("ingestion-report", report);
        assertEquals(fingerprint.digest(), report.path("embeddings").path("fingerprint").asText());
        assertEquals(1, report.path("embeddings").path("pictures").path("passages").asLong());
        assertEquals("fake-vision", report.path("embeddings").path("pictures").path("model").asText());

        var config = published(result, args.model());
        try (var service = new BundleRepository.Serving(new BundleRepository(config, HybridBuildTest::queryEmbedder))) {
            assertEquals("ACTIVE", vectorSearch(service).get("state"));
            assertEquals(fingerprint.digest(), vectorSearch(service).get("fingerprint"));
            assertEquals(List.of(), hits(call(service, "search_knowledge", "query", "gearbox", "mode", "LEXICAL")));
            // Only the picture matches; the hit is the page section that shows it.
            var found = hits(call(service, "search_knowledge", "query", "gearbox")).getFirst();
            assertEquals(hits(call(service, "search_knowledge", "query", "p.T")).getFirst().get("recordId"), found.get("recordId"));
            assertEquals("VECTOR", found.get("matchedBy"));
            assertEquals("Diagram", found.get("snippet"));
        }
    }

    private static List<Map<String, Object>> linked(Map<String, Object> hit) { return (List<Map<String, Object>>) hit.get("linked"); }

    @Test void searchResultsCarryTheirLinkedRecords() throws Exception {
        var args = args("input");
        var config = published(build(args), args.model());
        try (var service = new BundleRepository.Serving(new BundleRepository(config, HybridBuildTest::queryEmbedder))) {
            var api = hits(call(service, "search_knowledge", "query", "p.T")).getFirst();
            var sample = linked(api).stream().filter(l -> "EXAMPLE".equals(l.get("recordType"))).findFirst().orElseThrow();
            assertEquals("IN", sample.get("direction"));
            assertTrue(((Map<?, ?>) sample.get("citation")).get("relativePath").toString().endsWith("demo/Spinner.java"), sample.toString());
            assertNotNull(sample.get("title"));
            var record = ((List<?>) ((Map<?, ?>) call(service, "get_record", "recordIds", List.of(sample.get("recordId"))).get("data")).get("records")).getFirst();
            assertEquals("FOUND", ((Map<?, ?>) record).get("status"), record.toString());

            var example = hits(call(service, "search_knowledge", "query", "spins a widget", "pageSize", 5)).stream()
                    .filter(h -> h.get("recordId").equals(sample.get("recordId"))).findFirst().orElseThrow();
            assertTrue(linked(example).stream().anyMatch(l -> "OUT".equals(l.get("direction")) && "API".equals(l.get("recordType"))), example.toString());
            assertEquals(false, example.get("linkedTruncated"));

            assertFalse(linked(hits(call(service, "search_knowledge", "query", "p.T", "mode", "LEXICAL")).getFirst()).isEmpty(), "keyword search has links too");
            for (String version : List.of("read-tools/2", "read-tools/3"))
                for (var earlier : hits(call(service, "search_knowledge", "contractVersion", version, "query", "p.T")))
                    assertFalse(earlier.containsKey("linked") || earlier.containsKey("linkedTruncated"));
            var all = hits(call(service, "search_knowledge", "query", "", "mode", "BROWSE", "pageSize", 50));
            assertTrue(all.size() > 5);
            assertTrue(all.stream().limit(5).allMatch(h -> h.containsKey("linked")) && all.stream().skip(5).noneMatch(h -> h.containsKey("linked")));
        }
    }

    @Test void linksGiveWayBeforeAnySearchResult() throws Exception {
        var args = args("input");
        var config = published(build(args), args.model());
        try (var service = new BundleRepository.Serving(new BundleRepository(config, HybridBuildTest::queryEmbedder))) {
            var full = call(service, "search_knowledge", "query", "p.T");
            int work = ((Number) ((Map<?, ?>) full.get("trace")).get("workCharged")).intValue();
            boolean dropped = false;
            for (int w = work - 1; w > 0; w--) {
                var limited = call(service, "search_knowledge", "query", "p.T", "limits", map("work", w));
                if (limited.get("error") != null || ((List<?>) ((Map<?, ?>) limited.get("data")).get("hits")).size() < hits(full).size()) break;
                assertEquals(hits(full).stream().map(h -> h.get("recordId")).toList(), hits(limited).stream().map(h -> h.get("recordId")).toList());
                for (int i = 0; i < Math.min(5, hits(full).size()); i++)
                    if (linked(hits(limited).get(i)).size() < linked(hits(full).get(i)).size()) assertEquals(true, hits(limited).get(i).get("linkedTruncated"), "missing links are reported");
                dropped |= hits(limited).stream().anyMatch(h -> Boolean.TRUE.equals(h.get("linkedTruncated")));
            }
            assertTrue(dropped, "a smaller work limit drops links while keeping every result");
        }
    }

    @Test void missingCorruptOrDifferentModelFailsStartupUnlessFallbackIsConfigured() throws Exception {
        var args = args("input");
        var config = published(build(args), args.model());
        Path other = modelFolder(temp.resolve("other"));
        Files.writeString(other.resolve("tokenizer.json"), "different tokenizer");
        var cases = new LinkedHashMap<String, Path>();
        cases.put("MODEL_NOT_CONFIGURED", null);
        cases.put("MODEL_UNAVAILABLE", temp.resolve("missing"));
        cases.put("FINGERPRINT_MISMATCH", other);
        for (var entry : cases.entrySet()) {
            String message = assertThrows(IllegalStateException.class, () -> new BundleRepository.Serving(
                    new BundleRepository(config(entry.getValue(), false), HybridBuildTest::queryEmbedder))).getMessage();
            assertTrue(message.startsWith("BUILD_INVALID: VECTOR_SEARCH_UNAVAILABLE: " + entry.getKey()), message);
            try (var service = new BundleRepository.Serving(new BundleRepository(config(entry.getValue(), true), HybridBuildTest::queryEmbedder))) {
                assertEquals("FALLBACK", vectorSearch(service).get("state"));
                assertEquals(entry.getKey(), vectorSearch(service).get("reason"));
                assertFalse(hits(call(service, "search_knowledge", "query", "spins")).isEmpty());
                assertEquals(List.of(), hits(call(service, "search_knowledge", "query", "rotor")));
                assertEquals("INVALID_REQUEST", errorCode(call(service, "search_knowledge", "query", "spins", "mode", "HYBRID")));
            }
        }
        // Placeholder files are not a loadable model: the real loader reports corruption.
        assertTrue(assertThrows(IllegalStateException.class, () -> new BundleRepository.Serving(new BundleRepository(config))).getMessage()
                .startsWith("BUILD_INVALID: VECTOR_SEARCH_UNAVAILABLE: MODEL_UNAVAILABLE"));
    }

    @Test void rerankerReordersOnlyHybridHitsAndABadModelFailsStartupUnlessFallbackIsConfigured() throws Exception {
        var args = args("input");
        var config = published(build(args), args.model());
        Path rerank = temp.resolve("rerank");
        Files.createDirectories(rerank.resolve("onnx"));
        Files.writeString(rerank.resolve("tokenizer.json"), "placeholder");
        Files.writeString(rerank.resolve("onnx/model.onnx"), "placeholder");
        var scored = new AtomicInteger();
        // The fake prefers short passages, which reverses much of the fused order.
        Function<RerankerFolder, Reranker> fake = folder -> new Reranker() {
            public String modelHash() { return folder.modelHash(); }
            public float[] score(String query, List<String> passages) {
                scored.addAndGet(passages.size());
                float[] scores = new float[passages.size()];
                for (int i = 0; i < scores.length; i++) scores[i] = -passages.get(i).length();
                return scores;
            }
            public void close() { }
        };
        Function<Boolean, ApplicationConfig> withReranker = fallback -> new ApplicationConfig(config.indexRoot(), "synthetic", 8770, false,
                config.embeddingModel(), fallback, Optional.of(rerank));
        Map<String, Object> plainStatus;
        List<Map<String, Object>> plain, plainKeyword, plainExact;
        try (var service = new BundleRepository.Serving(new BundleRepository(config, HybridBuildTest::queryEmbedder, fake))) {
            plainStatus = (Map<String, Object>) call(service, "index_status").get("data");
            plain = hits(call(service, "search_knowledge", "query", "spins a widget", "pageSize", 50));
            plainKeyword = hits(call(service, "search_knowledge", "query", "spins", "mode", "LEXICAL"));
            plainExact = hits(call(service, "search_knowledge", "query", "p.T#run()"));
        }
        assertEquals(0, scored.get(), "no rerankModel, no reranking");
        try (var service = new BundleRepository.Serving(new BundleRepository(withReranker.apply(false), HybridBuildTest::queryEmbedder, fake))) {
            assertEquals(plainStatus, call(service, "index_status").get("data"));
            var reranked = hits(call(service, "search_knowledge", "query", "spins a widget", "pageSize", 50));
            assertTrue(scored.get() > 0);
            // Same hits, found by the same lists, possibly in another order (linked records follow the first five).
            Function<List<Map<String, Object>>, Map<Object, Object>> found = list -> {
                var m = new HashMap<Object, Object>();
                list.forEach(h -> m.put(h.get("recordId"), h.get("matchedBy")));
                return m;
            };
            assertEquals(found.apply(plain), found.apply(reranked));
            assertEquals(plain.size(), reranked.size());
            int before = scored.get();
            assertEquals(plainKeyword, hits(call(service, "search_knowledge", "query", "spins", "mode", "LEXICAL")));
            assertFalse(hits(call(service, "search_knowledge", "query", "", "mode", "BROWSE")).isEmpty());
            assertEquals(before, scored.get(), "keyword and browse searches are never scored");
            var exact = hits(call(service, "search_knowledge", "query", "p.T#run()"));
            assertEquals(plainExact.getFirst(), exact.getFirst());
            assertEquals("COORDINATE", exact.getFirst().get("matchedBy"));
        }
        // Missing or unloadable model files stop startup and name the problem, unless fallback is configured.
        Files.delete(rerank.resolve("onnx/model.onnx"));
        String missing = assertThrows(IllegalStateException.class, () -> new BundleRepository.Serving(
                new BundleRepository(withReranker.apply(false), HybridBuildTest::queryEmbedder, fake))).getMessage();
        assertTrue(missing.startsWith("BUILD_INVALID: RERANKER_UNAVAILABLE: RERANK_MODEL_UNAVAILABLE: missing onnx/model.onnx"), missing);
        Files.writeString(rerank.resolve("onnx/model.onnx"), "placeholder");
        String corrupt = assertThrows(IllegalStateException.class, () -> new BundleRepository.Serving(
                new BundleRepository(withReranker.apply(false), HybridBuildTest::queryEmbedder))).getMessage();
        assertTrue(corrupt.startsWith("BUILD_INVALID: RERANKER_UNAVAILABLE: RERANK_MODEL_UNAVAILABLE: " + rerank), corrupt);
        try (var service = new BundleRepository.Serving(new BundleRepository(withReranker.apply(true), HybridBuildTest::queryEmbedder))) {
            assertEquals("ACTIVE", vectorSearch(service).get("state"));
            assertEquals(plain, hits(call(service, "search_knowledge", "query", "spins a widget", "pageSize", 50)));
        }
        // rerankMaxTokens reaches the model folder.
        var limit = new AtomicInteger();
        var shorter = new ApplicationConfig(config.indexRoot(), "synthetic", 8770, false, config.embeddingModel(), false, Optional.of(rerank), 256);
        try (var service = new BundleRepository.Serving(new BundleRepository(shorter, HybridBuildTest::queryEmbedder,
                folder -> { limit.set(folder.maxTokens()); return fake.apply(folder); }))) {
            assertFalse(hits(call(service, "search_knowledge", "query", "spins a widget")).isEmpty());
        }
        assertEquals(256, limit.get());
        // rerankDevice: gpu with the CPU build of ONNX Runtime follows the same rule as a model that cannot load.
        Function<Boolean, ApplicationConfig> onGpu = fallback -> new ApplicationConfig(config.indexRoot(), "synthetic", 8770, false,
                config.embeddingModel(), fallback, Optional.of(rerank), 256, "gpu");
        String noCuda = assertThrows(IllegalStateException.class, () -> new BundleRepository.Serving(
                new BundleRepository(onGpu.apply(false), HybridBuildTest::queryEmbedder))).getMessage();
        assertTrue(noCuda.startsWith("BUILD_INVALID: RERANKER_UNAVAILABLE: RERANK_DEVICE_UNAVAILABLE: this ONNX Runtime build has no CUDA provider"), noCuda);
        try (var service = new BundleRepository.Serving(new BundleRepository(onGpu.apply(true), HybridBuildTest::queryEmbedder))) {
            assertEquals(plain, hits(call(service, "search_knowledge", "query", "spins a widget", "pageSize", 50)));
        }
    }

    @Test void damagedVectorIndexIsRejectedEvenWithFallback() throws Exception {
        var args = args("input");
        var result = build(args);
        published(result, args.model());
        try (var files = Files.list(temp.resolve("index").resolve("1").resolve(result.manifest().buildId()).resolve("vector-index"))) {
            Path file = files.max(Comparator.comparingLong(f -> f.toFile().length())).orElseThrow();
            byte[] bytes = Files.readAllBytes(file);
            bytes[bytes.length / 2] ^= 1;
            Files.write(file, bytes);
        }
        assertThrows(IllegalStateException.class, () -> new BundleRepository.Serving(new BundleRepository(config(args.model(), true), HybridBuildTest::queryEmbedder)));
    }

    private static IngestArguments reusing(IngestArguments a, Path bundle, Path out) {
        return new IngestArguments(a.javadoc(), a.samples(), a.guides(), a.model(), out, a.trainings(), a.sdkVersion(), a.analysis(), Optional.of(bundle));
    }

    private Path bundle(PipelineResult result) { return temp.resolve("index").resolve("1").resolve(result.manifest().buildId()); }

    private static com.fasterxml.jackson.databind.JsonNode report(IngestArguments args, String build) throws Exception {
        return Wire.JSON.readTree(args.out().resolve(build).resolve("ingestion-report.json").toFile());
    }

    private static String stage(com.fasterxml.jackson.databind.JsonNode report, PipelineStage stage) {
        for (var entry : report.path("stages")) if (entry.path("stage").asText().equals(stage.name())) return entry.path("status").asText();
        throw new AssertionError(stage);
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

    private static Map<String, String> bytes(Path root) throws Exception {
        var files = new TreeMap<String, String>();
        try (var paths = Files.walk(root)) {
            for (Path p : paths.filter(Files::isRegularFile).toList()) files.put(root.relativize(p).toString(), ContentHashes.sourceFileHash(p));
        }
        return files;
    }

    private static String refusal(IngestArguments args) {
        String message = assertThrows(IllegalStateException.class, () -> ingest(args)).getMessage();
        assertTrue(message.startsWith("BUILD_INVALID: REUSE_REFUSED: "), message);
        return message;
    }

    @Test void reuseCopiesRecordsAndReportInsteadOfReadingTheSources() throws Exception {
        var args = args("input");
        // A page the parser reports, so the source build has failures to carry over.
        Files.writeString(args.javadoc().resolve("p/Broken.html"), "<html><body>not a javadoc page</body></html>");
        var keyword = ingest(withoutModel(args, temp.resolve("none")));
        assertFalse(keyword.aborted(), keyword.failures().toString());
        assertFalse(keyword.failures().isEmpty(), "the fixture must record a failure");
        published(keyword, null);
        var sealed = bytes(bundle(keyword));

        var reusing = reusing(args, bundle(keyword), temp.resolve("reused"));
        var stopped = ingest(reusing);
        assertTrue(stopped.aborted(), "vectors are still to be made");
        var stoppedReport = report(reusing, stopped.manifest().buildId());
        assertEquals(stage(report(args, keyword.manifest().buildId()), PipelineStage.CATALOG), stage(stoppedReport, PipelineStage.CATALOG));
        assertEquals("SKIPPED_ON_RESUME", stage(stoppedReport, PipelineStage.RELATIONSHIPS));
        embed(reusing, stopped.buildContext(), new Fake("1"));

        // The copied stages are not redone, with or without the option.
        Path catalog = stopped.buildContext().catalogDbPath();
        Object staged = Files.readAttributes(catalog, java.nio.file.attribute.BasicFileAttributes.class).creationTime();
        var plain = new IngestArguments(args.javadoc(), args.samples(), args.guides(), args.model(), reusing.out(), args.trainings(), args.sdkVersion());
        assertFalse(ingest(plain).aborted());
        var result = ingest(reusing);
        assertFalse(result.aborted(), result.failures().toString());
        assertEquals(staged, Files.readAttributes(catalog, java.nio.file.attribute.BasicFileAttributes.class).creationTime());

        var read = build(args);
        assertEquals(read.manifest(), result.manifest());
        assertEquals(rows(read.buildContext().catalogDbPath()), rows(catalog));
        assertEquals(read.failures(), result.failures());
        var reusedReport = report(reusing, result.manifest().buildId());
        var readReport = report(args, read.manifest().buildId());
        Wire.validate("ingestion-report", reusedReport);
        for (String part : List.of("coverage", "failures", "relationshipResolution", "guides", "embeddings", "completion"))
            assertEquals(readReport.path(part), reusedReport.path(part), part);
        assertEquals(keyword.manifest().buildId(), reusedReport.path("reusedFrom").asText());
        assertFalse(readReport.has("reusedFrom"));
        assertEquals(sealed, bytes(bundle(keyword)), "the source bundle is only read");

        var config = published(result, args.model());
        try (var service = new BundleRepository.Serving(new BundleRepository(config, HybridBuildTest::queryEmbedder))) {
            assertEquals("ACTIVE", vectorSearch(service).get("state"));
            assertEquals("VECTOR", hits(call(service, "search_knowledge", "query", "rotor")).getFirst().get("matchedBy"));
        }
    }

    @Test void reuseDropsOrReplacesTheEmbeddingModel() throws Exception {
        var args = args("input");
        var vectors = build(args);
        published(vectors, args.model());
        var keyword = ingest(reusing(withoutModel(args, temp.resolve("none")), bundle(vectors), temp.resolve("keyword")));
        assertFalse(keyword.aborted(), keyword.failures().toString());
        assertNull(keyword.manifest().embedding());
        assertEquals(rows(vectors.buildContext().catalogDbPath()), rows(keyword.buildContext().catalogDbPath()));
        published(keyword, null);

        Files.writeString(args.model().resolve("tokenizer.json"), "changed");
        var other = reusing(args, bundle(vectors), temp.resolve("other"));
        var stopped = ingest(other);
        assertNotEquals(vectors.manifest().buildId(), stopped.manifest().buildId());
        embed(other, stopped.buildContext(), new Fake("1"));
        assertFalse(ingest(other).aborted());
    }

    @Test void reuseRefusesOtherInputsVersionsAndDamagedBundles() throws Exception {
        var args = args("input");
        var keyword = ingest(withoutModel(args, temp.resolve("none")));
        published(keyword, null);
        Path source = bundle(keyword);

        var version = new IngestArguments(args.javadoc(), args.samples(), args.guides(), args.model(), temp.resolve("v"), args.trainings(),
                Optional.of("2"), args.analysis(), Optional.of(source));
        assertTrue(refusal(version).contains("SDK_VERSION"));
        assertTrue(refusal(reusing(args, temp.resolve("input"), temp.resolve("w"))).contains("INVALID_BUNDLE"));

        var occupied = withoutModel(args, temp.resolve("none"));
        assertTrue(refusal(reusing(occupied, source, args.out())).contains("ALREADY_STAGED"));

        Path sample = args.samples().resolve("demo/Spinner.java");
        String original = Files.readString(sample);
        Files.writeString(sample, original + "// changed\n");
        Path out = temp.resolve("changed");
        assertTrue(refusal(reusing(args, source, out)).contains("INPUTS"));
        assertFalse(Files.exists(out.resolve(".staging")), "nothing is staged on refusal");
        Files.writeString(sample, original);

        Path damaged = temp.resolve("damaged");
        try (var paths = Files.walk(source)) { for (Path p : paths.toList()) Files.copy(p, damaged.resolve(source.relativize(p).toString())); }
        Path catalog = damaged.resolve("catalog.sqlite");
        byte[] content = Files.readAllBytes(catalog);
        content[content.length / 2] ^= 1;
        Files.write(catalog, content);
        assertTrue(refusal(reusing(args, damaged, temp.resolve("x"))).contains("BUNDLE_INTEGRITY"));

        var err = new ByteArrayOutputStream();
        assertEquals(CliMain.EXIT_USAGE_ERROR, CliMain.run(new String[] {"ingest", "--javadoc", args.javadoc().toString(), "--samples", args.samples().toString(),
                "--guides", args.guides().toString(), "--out", source.resolve("out").toString(), "--sdk-version", "1", "--reuse", source.toString()},
                SILENT, new PrintStream(err)));
        assertTrue(err.toString().contains("OUTPUT_NESTED_IN_INPUT"), err::toString);
        assertFalse(Files.exists(source.resolve("out")));
    }

    @Test void reuseDoesNotNeedTheSourceKeywordIndex() throws Exception {
        var args = withoutModel(args("input"), temp.resolve("none"));
        var keyword = ingest(args);
        published(keyword, null);
        // The same build with a keyword index this runtime cannot open, sealed again as a valid bundle.
        Path older = temp.resolve("older");
        try (var paths = Files.walk(bundle(keyword))) {
            for (Path p : paths.toList()) Files.copy(p, older.resolve(bundle(keyword).relativize(p).toString()));
        }
        Path lexical = older.resolve("lexical-index");
        try (var paths = Files.list(lexical)) { for (Path p : paths.toList()) Files.delete(p); }
        Files.writeString(lexical.resolve("segments_1"), "an older keyword index format");
        var assets = new TreeMap<String, String>();
        try (var paths = Files.walk(older)) {
            for (Path p : paths.filter(Files::isRegularFile).toList()) {
                String relative = older.relativize(p).toString().replace('\\', '/');
                if (!relative.equals("bundle.json"))
                    assets.put(relative, HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p))));
            }
        }
        Wire.JSON.writeValue(older.resolve("bundle.json").toFile(), Map.of("bundleVersion", 1, "assets", assets));
        assertThrows(IllegalStateException.class, () -> BundleRepository.inspect(older).close(), "serving still needs the keyword index");

        var result = ingest(reusing(args, older, temp.resolve("reused")));
        assertFalse(result.aborted(), result.failures().toString());
        assertEquals(keyword.manifest(), result.manifest());
        assertEquals(rows(keyword.buildContext().catalogDbPath()), rows(result.buildContext().catalogDbPath()));
    }

    @Test void anInterruptedCopyIsRepeatedOrReplacedByReadingTheSources() throws Exception {
        var args = withoutModel(args("input"), temp.resolve("none"));
        var keyword = ingest(args);
        published(keyword, null);
        var reusing = reusing(args, bundle(keyword), temp.resolve("reused"));
        var first = ingest(reusing);
        Path staging = first.buildContext().stagingDir(), catalog = first.buildContext().catalogDbPath(), marker = staging.resolve(ReusedRecords.FILE);
        // Stopped between writing the marker and moving the catalog into place.
        Files.delete(catalog);
        Files.delete(staging.resolve(CheckpointStore.CHECKPOINT_FILE));
        assertFalse(ingest(reusing).aborted());
        assertTrue(Files.exists(marker));
        assertEquals(rows(keyword.buildContext().catalogDbPath()), rows(catalog));

        Files.delete(catalog);
        Files.delete(staging.resolve(CheckpointStore.CHECKPOINT_FILE));
        var plain = new IngestArguments(args.javadoc(), args.samples(), args.guides(), args.model(), reusing.out(), args.trainings(), args.sdkVersion());
        assertFalse(ingest(plain).aborted());
        assertFalse(Files.exists(marker));
        assertFalse(report(plain, first.manifest().buildId()).has("reusedFrom"));
        assertEquals(rows(keyword.buildContext().catalogDbPath()), rows(catalog));
    }

    @Test void buildsWithoutVectorsStayKeywordOnly() throws Exception {
        var args = withoutModel(args("input"), temp.resolve("none"));
        var result = ingest(args);
        assertFalse(result.aborted());
        assertNull(result.manifest().embedding());
        assertFalse(new String(Wire.bytes(result.manifest()), StandardCharsets.UTF_8).contains("embedding"));
        var config = published(result, null);
        try (var service = new BundleRepository.Serving(new BundleRepository(config))) {
            var status = (Map<?, ?>) call(service, "index_status").get("data");
            assertEquals("LEXICAL", status.get("mode"));
            assertEquals(map("state", "NONE", "reason", null, "fingerprint", null), vectorSearch(service));
            assertFalse(((List<?>) status.get("capabilities")).contains("vector-search"));
            var keyword = hits(call(service, "search_knowledge", "query", "spins"));
            assertEquals("LEXICAL", keyword.getFirst().get("matchedBy"));
            assertEquals(keyword, hits(call(service, "search_knowledge", "query", "spins", "mode", "LEXICAL")));
            assertEquals("INVALID_REQUEST", errorCode(call(service, "search_knowledge", "query", "spins", "mode", "HYBRID")));
        }
    }

    @Test void stagedBuildWithVectorsIsPublishedByTheOperatorCommand() throws Exception {
        var args = args("input");
        var result = build(args);
        Path yaml = temp.resolve("application.yaml");
        Files.writeString(yaml, "indexRoot: index\nsourceDefault: synthetic\nembeddingModel: input/model\nlexicalFallback: true\n");
        var err = new ByteArrayOutputStream();
        assertEquals(CliMain.EXIT_OK, CliMain.run(new String[] {"publish-staged", "--config", yaml.toString(), args.out().toString(), "1", result.manifest().buildId()},
                SILENT, new PrintStream(err)), err::toString);
        assertEquals(CliMain.EXIT_OK, CliMain.run(new String[] {"activate", "--config", yaml.toString(), "1", result.manifest().buildId()},
                SILENT, new PrintStream(err)), err::toString);
        try (var service = new BundleRepository.Serving(new BundleRepository(ApplicationConfig.load(yaml), HybridBuildTest::queryEmbedder))) {
            assertEquals("ACTIVE", vectorSearch(service).get("state"));
        }
    }

    @Test void embedRejectsBadOptionsBeforeTouchingAModel() {
        String out = temp.toString(), build = "b-" + "a".repeat(64);
        for (String[] bad : new String[][] {{"embed"}, {"embed", "--nope", "x"},
                {"embed", "--out", out, "--sdk-version", "..", "--build", build, "--model", "m"},
                {"embed", "--out", out, "--sdk-version", "1", "--build", "b", "--model", "m"},
                {"embed", "--out", out, "--sdk-version", "1", "--build", build, "--model", "m", "--ollama-url", "http://127.0.0.1:1"},
                {"embed", "--out", out, "--sdk-version", "1", "--build", build, "--model", "m", "--workers", "0"},
                {"embed", "--out", out, "--sdk-version", "1", "--build", build, "--model", "m", "--picture-model", "v"},
                {"embed", "--out", out, "--sdk-version", "1", "--build", build, "--model", "m", "--javadoc", out},
                {"embed", "--out", out, "--sdk-version", "1", "--build", build, "--model", "m"}})
            assertEquals(CliMain.EXIT_USAGE_ERROR, CliMain.run(bad, SILENT, SILENT), String.join(" ", bad));
    }
}
