package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.cli.IngestArguments;
import com.luciadmcp.knowledge.domain.ContentHashes;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The opaque handle the coordinator passes to stages: the single build identity plus the staging
 * directory the run owns.
 *
 * <p>AD-17: {@code cli ingest} is the sole build coordinator. It computes the {@code buildId} once
 * per invocation over the complete ordered input set and hands stages this context. Stages never
 * mint a {@code buildId}. AD-25: the {@code stagingDir} is coordinator-owned, holds the in-progress
 * build's checkpoint, and is invisible to serve.
 *
 * <p>Story 2.4 threads the {@code sdkVersion} (AD-12) so the catalog can version-scope every row, and
 * exposes {@link #catalogDbPath()} — the build- and version-scoped catalog file, kept under the
 * coordinator-owned staging area so an in-progress catalog is never observable until the build is
 * validated and activated (AD-5, AD-25).
 *
 * @param buildId          stable identity of this build, derived from the sealed input digest
 * @param sealedInputDigest deterministic digest over the ordered input set; a resumed run must match
 *                          this before reusing prior work
 * @param stagingDir       coordinator-owned, build-scoped staging directory (checkpoint lives here)
 * @param sdkVersion       the SDK version this build is scoped to (AD-12); every catalog row carries it
 */
public record BuildContext(String buildId, String sealedInputDigest, Path stagingDir, String sdkVersion,
        java.util.Optional<com.luciadmcp.knowledge.cli.preparation.ApprovedAnalysis> analysis,
        java.util.Optional<com.luciadmcp.knowledge.domain.EmbeddingFingerprint.Model> embedding) {

    public BuildContext(String buildId, String sealedInputDigest, Path stagingDir, String sdkVersion) {
        this(buildId, sealedInputDigest, stagingDir, sdkVersion, java.util.Optional.empty(), java.util.Optional.empty());
    }

    /** Fixed name of the build-scoped catalog file under {@link #catalogDbPath()}. */
    public static final String CATALOG_DB_FILE = "catalog.sqlite";

    // A safe single path segment: it becomes a directory name under the staging dir, so it must not be
    // empty, not "." / "..", and contain only characters legal in a filename on every target OS. This
    // keeps a hostile --sdk-version from escaping the coordinator-owned staging area (AD-25) or breaking
    // file creation. Version strings in practice look like "2024.0", "2024.1.2-beta", "1.0.0+build".
    private static final Pattern SAFE_SDK_VERSION_SEGMENT = Pattern.compile("[A-Za-z0-9._+-]+");

    public BuildContext {
        if (buildId == null || buildId.isBlank()) {
            throw new IllegalArgumentException("buildId must not be blank");
        }
        if (sealedInputDigest == null || sealedInputDigest.isBlank()) {
            throw new IllegalArgumentException("sealedInputDigest must not be blank");
        }
        if (stagingDir == null) {
            throw new IllegalArgumentException("stagingDir must not be null");
        }
        // Defensive invariant regardless of entry path: sdkVersion is used as a directory segment in
        // catalogDbPath(), so it must be a safe single path segment (AD-25 — never escape staging).
        if (!isSafeSdkVersionSegment(sdkVersion)) {
            throw new IllegalArgumentException(
                    "sdkVersion must be a safe single path segment (no separators, not '.'/'..', "
                            + "filename-legal characters only): " + sdkVersion);
        }
    }

    /**
     * Whether {@code sdkVersion} is a safe single path segment usable as a directory name: non-blank,
     * not {@code "."}/{@code ".."}, and only filename-legal characters ({@code A-Za-z0-9._+-}). Shared
     * with the argument parser so the same rule is enforced at parse time and as a construction
     * invariant.
     */
    public static boolean isSafeSdkVersionSegment(String sdkVersion) {
        if (sdkVersion == null || sdkVersion.isBlank()) {
            return false;
        }
        if (sdkVersion.equals(".") || sdkVersion.equals("..")) {
            return false;
        }
        return SAFE_SDK_VERSION_SEGMENT.matcher(sdkVersion).matches();
    }

    /**
     * The build- and version-scoped catalog file: {@code {stagingDir}/{sdkVersion}/catalog.sqlite}.
     * It lives under the coordinator-owned staging directory (which already embeds the {@code buildId}),
     * so the in-progress catalog stays invisible to serve until the build is validated and activated
     * (AD-25); the {@code sdkVersion} segment scopes it by version (AD-12). The final immutable
     * {@code {sdkVersion}/{buildId}} activation layout is Epic 6.
     */
    public Path catalogDbPath() {
        return stagingDir.resolve(sdkVersion).resolve(CATALOG_DB_FILE);
    }

    /**
     * Readers per catalog file, for {@link #catalogReader()}: the last few files only. They hold no connection, only
     * the result of a file's check, which a write to the file makes void.
     */
    private static final java.util.Map<Path, com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource.Readers> CATALOG_READERS =
            new java.util.LinkedHashMap<>(8, 0.75f, true) {
                @Override protected boolean removeEldestEntry(java.util.Map.Entry<Path, com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource.Readers> eldest) { return size() > 4; }
            };

    /**
     * A reader of {@link #catalogDbPath()} for one stage or thread; the caller closes it. The catalog is checked in
     * full once and again only after it was written; other readers are plain connections that share that check.
     */
    public com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource catalogReader() {
        com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource.Readers readers;
        synchronized (CATALOG_READERS) {
            readers = CATALOG_READERS.computeIfAbsent(catalogDbPath().toAbsolutePath().normalize(), com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource.Readers::new);
        }
        return readers.reader();
    }

    /** Coordinator-owned derived lexical index, alongside the source SQLite catalog. */
    public Path lexicalIndexPath() { return stagingDir.resolve(sdkVersion).resolve("lexical-index"); }

    /** Coordinator-owned derived vector index; exists only for builds with an embedding model. */
    public Path vectorIndexPath() { return stagingDir.resolve(sdkVersion).resolve("vector-index"); }

    /** The ingestion output root that owns this staging directory. */
    public Path out() { return stagingDir.toAbsolutePath().getParent().getParent(); }

    /**
     * Computes the build identity deterministically from the ordered input set of one invocation.
     *
     * <p>Versioned framed hashing includes profile, governed selection, runtime, SDK version and
     * sorted source-relative file paths/hashes. Absolute input/output roots are operational only.
     * Relocation and enumeration order preserve identity; byte or recipe changes require a new build.
     *
     * @param args the validated six-path inputs
     * @return the coordinator-owned build context for this invocation
     */
    public static BuildContext forInputs(IngestArguments args) {
        return Inputs.read(args).context(args);
    }

    /** One reading of the input set; the embedding model is the only part that varies between builds of it. */
    record Inputs(List<String> beforeModel, List<String> afterModel, String sdkVersion,
            java.util.Optional<com.luciadmcp.knowledge.cli.preparation.ApprovedAnalysis> analysis) {
        static Inputs read(IngestArguments args) { return readInputs(args); }

        /** The sealed input digest of these inputs with the given embedding model, or without one. */
        /**
         * Key of {@link PipelineStage#CATALOG} and {@link PipelineStage#RELATIONSHIPS}: what they read (Javadoc and
         * picture descriptions), the build's scope and the code they can run. Two builds with the same key write the
         * same catalog up to the end of RELATIONSHIPS, so one may start from the other's.
         */
        String javadocKey(java.util.Optional<com.luciadmcp.knowledge.domain.EmbeddingFingerprint.Model> embedding) {
            var fields = new ArrayList<String>();
            for (var list : List.of(beforeModel, afterModel))
                for (String field : list)
                    if (field.startsWith("profile=") || field.startsWith("recipe=") || field.startsWith("runtime=") || field.startsWith("code=")
                            || field.startsWith("sdkVersion=") || field.startsWith("file:javadoc/") || field.startsWith("file:picture-descriptions/"))
                        fields.add(field);
            fields.add("embedding=" + embedding.map(com.luciadmcp.knowledge.domain.EmbeddingFingerprint.Model::digest).orElse("none"));
            return ContentHashes.digest("javadoc-stages/1", fields);
        }

        String digest(java.util.Optional<com.luciadmcp.knowledge.domain.EmbeddingFingerprint.Model> embedding) {
            var ordered = new ArrayList<>(beforeModel);
            // Without a model the identity is the keyword-only build's, unchanged.
            embedding.ifPresent(model -> ordered.add("embedding=" + model.digest()));
            ordered.addAll(afterModel);
            return ContentHashes.digest("build/1", ordered);
        }

        /** The digest these inputs would have with another approved batch in place of their own. */
        String digestWithAnalysis(List<String> otherIdentity, java.util.Optional<com.luciadmcp.knowledge.domain.EmbeddingFingerprint.Model> embedding) {
            var own = analysis.orElseThrow().identityFields();
            int at = java.util.Collections.indexOfSubList(beforeModel, own);
            if (at < 0) throw new IllegalStateException("analysis identity not found in inputs");
            // Batches with and without idea groups have identities of different lengths.
            var swapped = new ArrayList<>(beforeModel.subList(0, at));
            swapped.addAll(otherIdentity);
            swapped.addAll(beforeModel.subList(at + own.size(), beforeModel.size()));
            return new Inputs(swapped, afterModel, sdkVersion, analysis).digest(embedding);
        }

        BuildContext context(IngestArguments args) {
            var embedding = java.util.Optional.ofNullable(args.model())
                    .flatMap(com.luciadmcp.knowledge.embeddings.onnx.ModelFolder::find)
                    .map(com.luciadmcp.knowledge.embeddings.onnx.ModelFolder::model);
            String digest = digest(embedding), buildId = "b-" + digest;
            return new BuildContext(buildId, digest, args.out().resolve(".staging").resolve(buildId), sdkVersion, analysis, embedding);
        }
    }

    private static Inputs readInputs(IngestArguments args) {
        List<String> ordered = new ArrayList<>();
        ordered.add("profile=" + com.luciadmcp.knowledge.domain.ContractVersions.PROFILE);
        ordered.add("recipe=" + ContentHashes.recipeFingerprint(com.luciadmcp.knowledge.domain.ContractVersions.PROFILE, List.of()));
        ordered.add("runtime=" + ContentHashes.runtimeFingerprint());
        // The code is part of the build: a changed extractor is a new build, never a resume of the old one.
        ordered.add("code=" + CodeIdentity.javadocCode());
        ordered.add("examples-code=" + CodeIdentity.examplesCode());
        ordered.add("trainings=" + args.trainings().map(root -> "present").orElse("absent"));
        if (Files.isRegularFile(args.guides().resolve(com.luciadmcp.knowledge.ingest.guides.GuideExtractor.SAMPLE_PAGE_PATH))) {
            ordered.add("sample-page-recipe=sample-cards/1");
            if (args.analysis().isPresent()) ordered.add("sample-citation-labels=1");
        }
        // The SDK version scopes the whole build (AD-12), so it is part of the sealed input set: a
        // different version is a different build, not a resume. The digest folds a distinct "<absent>"
        // marker when no version was supplied, so an explicit "--sdk-version 0.0.0-stub" and an absent
        // version (which resolves the *field* to the stub sentinel) never collide on the same buildId.
        java.util.Optional<String> explicitVersion = args.sdkVersion().filter(v -> !v.isBlank());
        ordered.add("sdkVersion=" + explicitVersion.orElse("<absent>"));
        String sdkVersion = explicitVersion.orElse(IngestPipelineRunner.STUB_SDK_VERSION);
        var analysis = args.analysis().map(input ->
                com.luciadmcp.knowledge.cli.preparation.ApprovedAnalysis.open(input, sdkVersion));
        analysis.ifPresent(batch -> ordered.addAll(batch.identityFields()));

        // Fold in the bytes of every input file under each input root (never the out destination).
        List<String> afterModel = new ArrayList<>();
        try (var hashes = new FileHashes(args.out(), args.verifyHashes())) {
            hashRootFiles(ordered, "javadoc", args.javadoc(), hashes);
            hashRootFiles(ordered, "samples", args.samples(), hashes);
            hashRootFiles(ordered, "guides", args.guides(), hashes);
            // Absent for older builds, so their build IDs stay the same.
            // The record format is part of the build: a changed ConfigFileExtractor is a new build, not a resume.
            args.config().ifPresent(root -> {
                ordered.add("config-record-recipe=" + com.luciadmcp.knowledge.ingest.examples.ConfigFileExtractor.RECIPE);
                hashRootFiles(ordered, "config", root, hashes);
            });
            args.trainings().ifPresent(root -> hashRootFiles(afterModel, "trainings", root, hashes));
            // Descriptions change the picture blocks of the pages that show the pictures.
            args.pictureDescriptions().ifPresent(root -> hashRootFiles(afterModel, "picture-descriptions", root, hashes));
        }
        return new Inputs(ordered, afterModel, sdkVersion, analysis);
    }

    /**
     * Appends one {@code file:<root>/<relpath>=<sourceHash>} entry per regular file under {@code root},
     * in sorted relative-path order. A non-existent root contributes nothing. Reading input files is
     * the only I/O here and never touches the network (AD-9).
     */
    private static void hashRootFiles(List<String> ordered, String label, Path root, FileHashes hashes) {
        if (!Files.isDirectory(root)) {
            return;
        }
        Path base = root.toAbsolutePath().normalize();
        // Files without a saved hash are read in parallel; the entries keep the sorted enumeration order.
        ordered.addAll(com.luciadmcp.knowledge.domain.SourceAdmission.enumerate(base).parallelStream()
                .map(file -> "file:" + label + "/" + relativeKey(base, file) + "=" + hashes.hash(file)).toList());
        hashes.finished(base);
    }

    /** Relative path with '/' separators, so the key is stable across operating systems. */
    private static String relativeKey(Path base, Path file) {
        return base.relativize(file).toString().replace('\\', '/');
    }

}
