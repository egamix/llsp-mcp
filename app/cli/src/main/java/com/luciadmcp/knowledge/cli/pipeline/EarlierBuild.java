package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteCatalogStore;
import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.domain.IndexManifest;
import com.luciadmcp.knowledge.mcp.Wire;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Work a build takes from an earlier build of the same {@code --out} folder instead of doing it again.
 *
 * <p>The build ID covers every input and the code, so a build folder only ever resumes its own work. A build with
 * other inputs or code still shares its first two stages with an earlier build when their {@link #STAGES} key matches
 * (same Javadoc, picture descriptions, scope and code): the earlier build's catalog as it was after RELATIONSHIPS is
 * copied, with the files and the recoverable failures those stages left. When no earlier build matches, or a copy
 * fails, the stages run.
 *
 * <p>Each build folder keeps: the key ({@link #KEY_FILE}), the catalog after RELATIONSHIPS ({@link #SNAPSHOT}) and the
 * recoverable failures of every finished stage ({@link #FAILURES_FILE}).
 */
final class EarlierBuild {
    static final String KEY_FILE = "stage-keys.json";
    static final String FAILURES_FILE = "stage-failures.json";
    static final String SNAPSHOT = "catalog-after-relationships.sqlite";
    static final List<PipelineStage> STAGES = List.of(PipelineStage.CATALOG, PipelineStage.RELATIONSHIPS);

    record Keys(String javadoc, String javadocFrom) { }
    record Failure(String file, String message) { }

    private EarlierBuild() { }

    /** Writes this build's key, keeping the build it copied from when the key is the same. */
    static void writeKey(BuildContext context, String javadocKey) {
        var from = keys(context.stagingDir()).filter(k -> k.javadoc().equals(javadocKey)).map(Keys::javadocFrom).orElse(null);
        write(context.stagingDir().resolve(KEY_FILE), new Keys(javadocKey, from));
    }

    /** The build the Javadoc stages were copied from, for the report. */
    static Optional<String> source(Path stagingDir) { return keys(stagingDir).map(Keys::javadocFrom); }

    static Optional<Keys> keys(Path stagingDir) {
        Path file = stagingDir.resolve(KEY_FILE);
        if (!Files.isRegularFile(file)) return Optional.empty();
        try { return Optional.of(Wire.JSON.readValue(file.toFile(), Keys.class)); }
        catch (IOException | RuntimeException e) { return Optional.empty(); }
    }

    /** Saves the catalog as it is after RELATIONSHIPS, for later builds to start from. */
    static void snapshot(BuildContext context) {
        Path target = snapshotPath(context.stagingDir(), context.sdkVersion());
        try {
            Path temporary = Files.createTempFile(target.getParent(), "snapshot-", ".tmp");
            try {
                Files.copy(context.catalogDbPath(), temporary, StandardCopyOption.REPLACE_EXISTING);
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temporary); }
        } catch (IOException e) { throw new UncheckedIOException("CATALOG_SNAPSHOT_FAILED", e); }
    }

    /** Records the recoverable failures of a finished stage, so a resume or a later copy reports them again. */
    static void recordFailures(BuildContext context, PipelineStage stage, List<StageFailure> failures) {
        var all = readFailures(context.stagingDir());
        all.put(stage, failures.stream().map(f -> new Failure(f.file().map(Path::toString).orElse(null), f.message())).toList());
        write(context.stagingDir().resolve(FAILURES_FILE), all);
    }

    /** The recorded failures of a finished stage, empty when it had none or none were recorded. */
    static List<StageFailure> failures(Path stagingDir, PipelineStage stage) {
        return readFailures(stagingDir).getOrDefault(stage, List.of()).stream()
                .map(f -> new StageFailure(stage, FailureSeverity.RECOVERABLE, Optional.ofNullable(f.file()).map(Path::of), f.message())).toList();
    }

    /**
     * Copies CATALOG and RELATIONSHIPS from the newest earlier build of the same output folder with the same key,
     * into a build that has not run them. Returns the build copied from; empty when none matched, so the stages run.
     */
    static Optional<String> copyJavadocStages(BuildContext context, String javadocKey, CheckpointStore checkpoint) {
        if (STAGES.stream().anyMatch(checkpoint::isCompleted) || Files.exists(context.catalogDbPath())) return Optional.empty();
        for (Path donor : candidates(context, javadocKey)) {
            try {
                copy(donor, context);
                var failures = readFailures(donor);
                var own = readFailures(context.stagingDir());
                for (PipelineStage stage : STAGES) own.put(stage, failures.getOrDefault(stage, List.of()));
                write(context.stagingDir().resolve(FAILURES_FILE), own);
                String from = donor.getFileName().toString();
                write(context.stagingDir().resolve(KEY_FILE), new Keys(javadocKey, from));
                for (PipelineStage stage : STAGES) checkpoint.markCompleted(stage);
                return Optional.of(from);
            } catch (IOException | RuntimeException e) {
                // When in doubt, run: undo a partial copy and try the next build, then none.
                System.err.println("warning: could not copy stages from " + donor.getFileName() + " (" + e.getMessage() + "); trying the next");
                undo(context);
            }
        }
        return Optional.empty();
    }

    private static List<Path> candidates(BuildContext context, String javadocKey) {
        Path staging = context.stagingDir().getParent();
        if (!Files.isDirectory(staging)) return List.of();
        try (var builds = Files.list(staging)) {
            return builds.filter(p -> !p.equals(context.stagingDir()) && Files.isDirectory(p))
                    .filter(p -> keys(p).filter(k -> k.javadoc().equals(javadocKey)).isPresent())
                    .filter(p -> Files.isRegularFile(snapshotPath(p, context.sdkVersion())) && finished(p))
                    .sorted(Comparator.comparing((Path p) -> modified(p.resolve(KEY_FILE))).reversed().thenComparing(Path::toString))
                    .toList();
        } catch (IOException e) { return List.of(); }
    }

    /** Both stages are in the build's checkpoint and its failures are recorded. */
    private static boolean finished(Path build) {
        try {
            var lines = Files.readAllLines(build.resolve(CheckpointStore.CHECKPOINT_FILE), StandardCharsets.UTF_8);
            var failures = readFailures(build);
            return STAGES.stream().allMatch(s -> lines.contains("stage=" + s.name()) && failures.containsKey(s));
        } catch (IOException | RuntimeException e) { return false; }
    }

    private static void copy(Path donor, BuildContext context) throws IOException {
        String donorId = donor.getFileName().toString();
        var donorContext = new BuildContext(donorId, donorId.substring(2), donor, context.sdkVersion());
        var coverage = CoverageSnapshot.restore(donorContext).orElseThrow(() -> new IOException("no coverage in " + donorId));
        Path catalog = context.catalogDbPath();
        Files.createDirectories(catalog.getParent());
        Path snapshot = snapshotPath(donor, context.sdkVersion()), own = snapshotPath(context.stagingDir(), context.sdkVersion());
        Path temporary = Files.createTempFile(catalog.getParent(), "catalog-", ".tmp");
        try {
            Files.copy(snapshot, temporary, StandardCopyOption.REPLACE_EXISTING);
            // The identity a full run's stages bind (IngestPipelineRunner.openBuildCatalog).
            SqliteCatalogStore.rebind(temporary, IndexManifest.withDocumentation(context.buildId(), context.sdkVersion(),
                    ContentHashes.runtimeFingerprint(), context.analysis().isPresent(), context.embedding().isPresent()));
            // The snapshot is never changed, so a link serves as this build's own.
            Files.deleteIfExists(own);
            try { Files.createLink(own, snapshot); }
            catch (IOException | UnsupportedOperationException e) { Files.copy(snapshot, own); }
            coverage.write(context);
            Path pictures = donor.resolve(JavadocPicturesReport.FILE);
            if (Files.isRegularFile(pictures)) Files.copy(pictures, context.stagingDir().resolve(JavadocPicturesReport.FILE), StandardCopyOption.REPLACE_EXISTING);
            Files.move(temporary, catalog, StandardCopyOption.ATOMIC_MOVE);
        } finally { Files.deleteIfExists(temporary); }
    }

    private static void undo(BuildContext context) {
        try {
            Files.deleteIfExists(context.catalogDbPath());
            Files.deleteIfExists(snapshotPath(context.stagingDir(), context.sdkVersion()));
            Files.deleteIfExists(context.stagingDir().resolve(CoverageSnapshot.FILE));
            Files.deleteIfExists(context.stagingDir().resolve(JavadocPicturesReport.FILE));
        } catch (IOException e) { throw new UncheckedIOException("COPY_UNDO_FAILED", e); }
    }

    static Path snapshotPath(Path stagingDir, String sdkVersion) { return stagingDir.resolve(sdkVersion).resolve(SNAPSHOT); }

    private static Map<PipelineStage, List<Failure>> readFailures(Path stagingDir) {
        Path file = stagingDir.resolve(FAILURES_FILE);
        var result = new EnumMap<PipelineStage, List<Failure>>(PipelineStage.class);
        if (!Files.isRegularFile(file)) return result;
        try {
            var node = Wire.JSON.readTree(file.toFile());
            for (var entry : node.properties()) {
                var list = new ArrayList<Failure>();
                for (var f : entry.getValue()) list.add(new Failure(f.path("file").isNull() || f.path("file").isMissingNode() ? null : f.path("file").asText(), f.path("message").asText()));
                result.put(PipelineStage.valueOf(entry.getKey()), list);
            }
            return result;
        } catch (IOException | RuntimeException e) { throw new IllegalStateException("BUILD_INVALID: STAGE_FAILURES_UNREADABLE: " + file, e); }
    }

    private static void write(Path file, Object value) {
        try {
            Files.createDirectories(file.getParent());
            Path temporary = Files.createTempFile(file.getParent(), file.getFileName() + "-", ".tmp");
            try {
                Files.write(temporary, Wire.bytes(value));
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temporary); }
        } catch (IOException e) { throw new UncheckedIOException("STAGE_FILE_WRITE_FAILED: " + file, e); }
    }

    private static FileTime modified(Path file) {
        try { return Files.getLastModifiedTime(file); } catch (IOException e) { return FileTime.fromMillis(0); }
    }
}
