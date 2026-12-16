package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteCatalogStore;
import com.luciadmcp.knowledge.cli.BundleRepository;
import com.luciadmcp.knowledge.cli.preparation.ApprovedAnalysis;
import com.luciadmcp.knowledge.domain.IndexManifest;
import com.luciadmcp.knowledge.mcp.Wire;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Records, links and report coverage copied from a published bundle made from the same inputs, whatever its
 * embedding model. The stages that would read the sources are skipped and their recorded failures carried over.
 * Derived indexes name their build, so they are rebuilt. The source bundle is only read.
 *
 * <p>A bundle that differs only in its approved explanation batch, with the same frozen context, is also
 * reused: its explanations are dropped from the copy and the new batch is compiled into it.
 */
final class ReusedRecords {
    static final String FILE = "reused-records.json";
    static final String EXPLANATIONS_DONE = "explanations-compiled";
    static final Set<PipelineStage> STAGES = Set.of(PipelineStage.CATALOG, PipelineStage.RELATIONSHIPS, PipelineStage.EXAMPLES_WORKFLOWS);

    record Failure(PipelineStage stage, String file, String message) { }
    /** Written before the catalog is moved into place, so a marker without a catalog is an unfinished copy. */
    private record Marker(String buildId, String source, List<Failure> failures, boolean recompileExplanations) { }

    private final Marker marker;

    private ReusedRecords(Marker marker) { this.marker = marker; }

    /** Whether the copy dropped the source's explanations, so the new batch must be compiled into it. */
    boolean recompileExplanations() { return marker.recompileExplanations(); }

    /** Compiles this build's approved batch into the copied catalog, once. */
    static void compileExplanations(BuildContext context, java.util.function.Consumer<StageFailure> failures) {
        Path done = context.stagingDir().resolve(EXPLANATIONS_DONE);
        if (Files.exists(done)) return;
        try {
            deleteTree(context.stagingDir().resolve(ApprovedAnalysis.DIRECTORY));
            com.luciadmcp.knowledge.cli.preparation.ExplanationCompiler.stage(context);
        } catch (IOException | RuntimeException e) {
            failures.accept(StageFailure.of(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.BUILD_INVALIDATING,
                    "EXPLANATION_COMPILATION_FAILED: " + e));
            return;
        }
        try {
            SampleDescriptionLinks.relinkExplanations(context, failures);
        } catch (RuntimeException e) {
            failures.accept(StageFailure.of(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.BUILD_INVALIDATING,
                    "SAMPLE_DESCRIPTION_LINKS_FAILED: " + e));
            return;
        }
        try { Files.writeString(done, context.buildId()); }
        catch (IOException e) {
            failures.accept(StageFailure.of(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.BUILD_INVALIDATING,
                    "EXPLANATIONS_MARKER_UNWRITABLE: " + e));
        }
    }

    /** Writes the sample applications' file links into the copied catalog; they are replaced every time. */
    static void linkApplications(BuildContext context, java.util.function.Consumer<StageFailure> failures) {
        try {
            SampleDescriptionLinks.relinkApplications(context, failures);
        } catch (RuntimeException e) {
            failures.accept(StageFailure.of(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.BUILD_INVALIDATING,
                    "APPLICATION_FILE_LINKS_FAILED: " + e));
        }
    }

    List<StageFailure> failures(PipelineStage stage) {
        return marker.failures().stream().filter(f -> f.stage() == stage).map(f -> new StageFailure(stage, FailureSeverity.RECOVERABLE,
                Optional.ofNullable(f.file()).map(Path::of), f.message())).toList();
    }

    /** The finished copy staged for this build, if any. */
    static Optional<ReusedRecords> restore(BuildContext context) {
        Path file = context.stagingDir().resolve(FILE);
        if (!Files.isRegularFile(file)) return Optional.empty();
        try {
            if (!Files.isRegularFile(context.catalogDbPath())) {
                Files.delete(file);
                return Optional.empty();
            }
            var marker = read(file);
            if (!marker.buildId().equals(context.buildId())) throw new IOException("marker names another build");
            return Optional.of(new ReusedRecords(marker));
        } catch (IOException e) { throw refused("UNREADABLE_STAGED_COPY", file.toString()); }
    }

    /** The build whose records were copied, for the report. */
    static Optional<String> source(Path stagingDir) {
        Path file = stagingDir.resolve(FILE);
        try { return Files.isRegularFile(file) ? Optional.of(read(file).source()) : Optional.empty(); }
        catch (IOException e) { throw new UncheckedIOException("REUSE_MARKER_UNREADABLE", e); }
    }

    private static Marker read(Path file) throws IOException { return Wire.JSON.readValue(file.toFile(), Marker.class); }

    static void copy(Path bundle, BuildContext.Inputs inputs, BuildContext context, IndexManifest target) {
        IndexManifest source;
        try (var handle = BundleRepository.inspectRecords(bundle)) { source = handle.manifest; }
        catch (IllegalStateException e) { throw refused("INVALID_BUNDLE", bundle + ": " + e.getMessage()); }
        var model = Optional.ofNullable(source.embedding()).map(embedding -> embedding.model());
        if (!source.sdkVersion().equals(context.sdkVersion()))
            throw refused("SDK_VERSION", source.buildId() + " is " + source.sdkVersion() + ", not " + context.sdkVersion());
        if (!source.toolchainFingerprint().equals(IngestPipelineRunner.toolchainFingerprint(model)))
            throw refused("TOOL_VERSION", source.buildId() + " was made by another version of the ingestion code");
        boolean recompile = false;
        if (!source.inputDigest().equals(inputs.digest(model))) {
            if (!onlyExplanationsDiffer(bundle, inputs, context, source, model))
                throw refused("INPUTS", source.buildId() + " was made from other inputs");
            recompile = true;
        }

        if (Files.exists(context.catalogDbPath())) {
            // A finished copy of the same build needs no second one; anything else is not replaced.
            if (restore(context).filter(r -> r.marker.source().equals(source.buildId())).isPresent()) return;
            throw refused("ALREADY_STAGED", context.buildId() + " already has records from elsewhere in " + context.stagingDir()
                    + "; repeat ingest without --reuse to continue it, or use another --out");
        }
        try {
            JsonNode report;
            try (var in = Files.newInputStream(bundle.resolve("ingestion-report.json"))) {
                report = Wire.parse(in.readNBytes(Wire.MAX_REPORT_BYTES + 1), Wire.MAX_REPORT_BYTES);
            }
            var failures = failures(report, source.buildId());
            Files.createDirectories(context.catalogDbPath().getParent());
            coverage(report.path("coverage"), source.buildId()).write(context);
            if (report.path("guides").isObject())
                Files.writeString(context.stagingDir().resolve(GuidesReport.FILE), Wire.JSON.writeValueAsString(report.path("guides")), StandardCharsets.UTF_8);
            Path approved = context.stagingDir().resolve(ApprovedAnalysis.DIRECTORY);
            deleteTree(approved);
            if (!recompile && source.capabilities().contains(IndexManifest.EXPLANATIONS)) copyTree(bundle.resolve(ApprovedAnalysis.DIRECTORY), approved);
            Path temporary = Files.createTempFile(context.stagingDir(), "catalog-", ".tmp");
            try {
                Files.copy(bundle.resolve("catalog.sqlite"), temporary, StandardCopyOption.REPLACE_EXISTING);
                SqliteCatalogStore.rebind(temporary, target);
                if (recompile) SqliteCatalogStore.dropExplanations(temporary);
                Files.deleteIfExists(context.stagingDir().resolve(EXPLANATIONS_DONE));
                Files.write(context.stagingDir().resolve(FILE), Wire.bytes(new Marker(context.buildId(), source.buildId(), failures, recompile)));
                Files.move(temporary, context.catalogDbPath(), StandardCopyOption.ATOMIC_MOVE);
            } finally { Files.deleteIfExists(temporary); }
        } catch (IOException e) { throw refused("COPY_FAILED", e.toString()); }
    }

    /**
     * True when the bundle holds explanations from a batch over the same frozen context and every other
     * input is the same: the bundle's digest is reproduced with its own batch in place of the new one.
     */
    private static boolean onlyExplanationsDiffer(Path bundle, BuildContext.Inputs inputs, BuildContext context, IndexManifest source,
            Optional<com.luciadmcp.knowledge.domain.EmbeddingFingerprint.Model> model) {
        if (inputs.analysis().isEmpty() || !source.capabilities().contains(IndexManifest.EXPLANATIONS)) return false;
        Path retained = bundle.resolve(ApprovedAnalysis.DIRECTORY);
        if (!Files.isDirectory(retained)) return false;
        ApprovedAnalysis old;
        try { old = ApprovedAnalysis.retained(retained, context.sdkVersion()); }
        catch (RuntimeException e) { throw refused("RETAINED_ANALYSIS", source.buildId() + " has an unreadable approved batch: " + e); }
        if (!old.approval().contextDigest().equals(inputs.analysis().get().approval().contextDigest())) return false;
        return source.inputDigest().equals(inputs.digestWithAnalysis(old.identityFields(), model));
    }

    private static List<Failure> failures(JsonNode report, String build) {
        var failed = new java.util.HashSet<PipelineStage>();
        for (var entry : report.path("stages")) {
            var stage = PipelineStage.valueOf(entry.path("stage").asText());
            if (!STAGES.contains(stage)) continue;
            switch (StageStatus.valueOf(entry.path("status").asText())) {
                case COMPLETED, SKIPPED_ON_RESUME -> { }
                case FAILED -> failed.add(stage);
                default -> throw refused("INCOMPLETE_SOURCE", build + " did not run " + stage);
            }
        }
        var failures = new ArrayList<Failure>();
        for (var f : report.path("failures")) {
            var stage = PipelineStage.valueOf(f.path("stage").asText());
            if (STAGES.contains(stage)) failures.add(new Failure(stage, f.path("file").isNull() ? null : f.path("file").asText(), f.path("message").asText()));
        }
        if (failures.stream().map(Failure::stage).collect(java.util.stream.Collectors.toSet()).equals(failed)) return failures;
        throw refused("REPORT", build + " does not list the failures of its failed stages");
    }

    private static CoverageSnapshot coverage(JsonNode c, String build) {
        if (!c.path("availability").asText().equals("AVAILABLE")) throw refused("COVERAGE", build + " has no saved coverage");
        var outcomes = new ArrayList<CoverageSnapshot.Outcome>();
        for (var o : c.path("outcomes"))
            outcomes.add(new CoverageSnapshot.Outcome(o.path("pageType").asText(), o.path("disposition").asText(), o.path("reason").asText(), o.path("count").asLong()));
        var pages = c.path("pages");
        return new CoverageSnapshot(pages.path("discovered").asLong(), pages.path("excluded").asLong(), pages.path("complete").asLong(),
                pages.path("partial").asLong(), pages.path("failed").asLong(), c.path("records").path("emitted").asLong(), c.path("records").path("persisted").asLong(),
                c.path("sections").path("emitted").asLong(), c.path("sections").path("persisted").asLong(), outcomes, c.path("discoveryIssues").asBoolean());
    }

    private static void copyTree(Path from, Path to) throws IOException {
        try (var paths = Files.walk(from)) {
            for (Path p : paths.toList()) {
                Path destination = to.resolve(from.relativize(p).toString());
                if (Files.isDirectory(p)) Files.createDirectories(destination); else Files.copy(p, destination);
            }
        }
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (var paths = Files.walk(root)) { for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
    }

    private static IllegalStateException refused(String reason, String detail) {
        return new IllegalStateException("BUILD_INVALID: REUSE_REFUSED: " + reason + ": " + detail);
    }
}
