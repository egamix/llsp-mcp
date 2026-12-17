package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteCatalogStore;
import com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore;
import com.luciadmcp.knowledge.cli.IngestArguments;
import com.luciadmcp.knowledge.cli.IngestPipeline;
import com.luciadmcp.knowledge.cli.preparation.ExplanationCompiler;
import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.domain.IndexManifest;
import com.luciadmcp.knowledge.ingest.javadoc.JavadocCatalogSource;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The multi-stage, resumable ingestion pipeline with a configurable failure policy.
 *
 * <p>This is the orchestration skeleton (Story 1.3), extended in Story 1.4 to carry the manifest's
 * toolchain fingerprint and to emit a machine-readable JSON ingestion report on every run. It owns
 * the run loop, checkpoint/resume, and the failure-policy decision; it does not do real stage work —
 * the {@link Stage}s it runs are no-ops in production and Epics 2+ fill them in.
 *
 * <p>AD-17: the coordinator computes the single {@link BuildContext} once per invocation and passes
 * it to every stage. AD-25: resume state lives only in the coordinator-owned staging directory. AD-9:
 * no path here — including resume and report-writing — performs a network request.
 *
 * <h2>Failure handling</h2>
 * <ul>
 *   <li>A {@link FailureSeverity#RECOVERABLE} failure is governed by the {@link FailurePolicy}:
 *       under {@link FailurePolicy#FAIL_FAST} the run aborts on the first one; under
 *       {@link FailurePolicy#COLLECT_AND_CONTINUE} it is recorded and the run continues.</li>
 *   <li>A {@link FailureSeverity#BUILD_INVALIDATING} failure always aborts the run and blocks
 *       activation, regardless of policy (AD-5). The {@link PipelineStage#ACTIVATION} stage does not
 *       run and no manifest is activated.</li>
 * </ul>
 *
 * <h2>Ingestion report</h2>
 * <p>Every run that reaches a return point — clean or aborted — attempts to write
 * {@code {out}/{buildId}/ingestion-report.json} before returning, so a failed build is diagnosable
 * from a machine-readable artifact rather than logs (AC 6, 7). The report is deterministic:
 * identical inputs produce byte-identical report content. A run that crashes with an uncaught
 * exception before reaching a return point (see {@link Stage}) writes no report.
 */
public final class IngestPipelineRunner implements IngestPipeline {

    /**
     * Default SDK-version label used when no {@code --sdk-version} is supplied (AD-12). The version is
     * optional: {@link BuildContext} resolves an absent input to this label, and the {@link CatalogStage}
     * scopes records under it (the version column and {@code (sdkVersion, canonicalKey)} uniqueness still
     * apply) — an absent version does not abort the build. An explicit {@code --sdk-version} overrides it.
     */
    static final String STUB_SDK_VERSION = "0.0.0-stub";

    // Placeholder toolchain component versions. Each real value arrives with the stage that owns it
    // (parser/schema in Epic 2, normalizer/relationship-rules in Epic 3, embedding config in Epic 4);
    // they are distinct stub identifiers now so the fingerprint is a genuine function of five inputs.
    static final String STUB_PARSER_VERSION = "javadoc-parser/3";
    static final String STUB_SCHEMA_VERSION = "schema/5";
    static final String STUB_NORMALIZER_VERSION = "qualified-normalizer/1";
    static final String STUB_RELATIONSHIP_RULES_VERSION = "relationship-rules/2";
    static final String STUB_EMBEDDING_CONFIG_ID = "embedding/disabled";

    /** Fixed name of the machine-readable report, under the per-build output directory. */
    static final String REPORT_FILE = "ingestion-report.json";
    /** Wall time of each step, next to the report; kept out of the report so equal inputs still give an equal report. */
    static final String TIMES_FILE = "ingestion-times.json";

    private final List<Stage> stages;
    private final FailurePolicy policy;
    private java.util.Set<PipelineStage> unsupported = java.util.Set.of();
    private StepTimes times = new StepTimes();
    /** Whether the Javadoc stages may be copied from an earlier build: only with the real stages wired. */
    private boolean copiesStages;

    /**
     * @param stages exactly one stage per {@link PipelineStage}, in {@link PipelineStage} order
     * @param policy the failure policy governing recoverable failures
     */
    public IngestPipelineRunner(List<Stage> stages, FailurePolicy policy) {
        PipelineStage[] all = PipelineStage.values();
        if (stages == null || stages.size() != all.length) {
            throw new IllegalArgumentException(
                    "expected exactly " + all.length + " stages, one per PipelineStage");
        }
        if (stages.contains(null)) {
            throw new IllegalArgumentException("stages must not contain null");
        }
        if (policy == null) {
            throw new IllegalArgumentException("policy must not be null");
        }
        this.stages = List.copyOf(stages);
        this.policy = policy;
    }

    /** Wires the eight production no-op stages with the given policy. */
    public static IngestPipelineRunner withDefaultStages(FailurePolicy policy) {
        PipelineStage[] all = PipelineStage.values();
        List<Stage> noOps = new ArrayList<>(all.length);
        for (int i = 0; i < all.length; i++) {
            noOps.add(Stage.noOp());
        }
        return new IngestPipelineRunner(noOps, policy);
    }

    /** Wires the eight production no-op stages with the default policy ({@link FailurePolicy#DEFAULT}). */
    public static IngestPipelineRunner withDefaultStages() {
        return withDefaultStages(FailurePolicy.DEFAULT);
    }

    /**
     * Production wiring for Stories 2.4&ndash;2.5: a real {@link CatalogStage} at the
     * {@link PipelineStage#CATALOG} position and a real {@link RelationshipsStage} at the
     * {@link PipelineStage#RELATIONSHIPS} position, with the other six stages still no-ops (real
     * index/embedding work is Epic 3+). Both stages reach the stores only through {@code domain} ports;
     * the concrete SQLite stores are opened per build from the shared
     * {@link BuildContext#catalogDbPath()} — the catalog writes {@code records}, the relationship graph
     * writes {@code edges} into the same build-scoped file.
     *
     * @param policy the failure policy governing recoverable failures
     * @param args   the validated ingest inputs (javadoc root + optional SDK version)
     */
    public static IngestPipelineRunner withCatalogStage(FailurePolicy policy, IngestArguments args) {
        JavadocCatalogSource source = new JavadocCatalogSource();
        var pictureDescriptions = args.pictureDescriptions().map(PictureDescriptions::load).orElse(java.util.Map.of());
        // The examples stage times its parts into the runner's step times.
        StepTimes times = new StepTimes();
        // The catalog and relationship stages are each the build file's only writer while their store is
        // open, so they bulk-load through batched writers instead of one transaction per row.
        Stage catalog = new CatalogStage(
                args.javadoc(),
                source,
                ctx -> openBuildCatalog(ctx, SqliteCatalogStore.batchedWriter(ctx.catalogDbPath())),
                pictureDescriptions);
        Stage relationships = new RelationshipsStage(
                args.javadoc(),
                source,
                ctx -> openBuildCatalog(ctx),
                ctx -> SqliteRelationshipStore.batchedWriter(ctx.catalogDbPath()));
        PipelineStage[] all = PipelineStage.values();
        List<Stage> stages = new ArrayList<>(all.length);
        for (PipelineStage stage : all) {
            stages.add(switch (stage) {
                case CATALOG -> catalog;
                case RELATIONSHIPS -> relationships;
                case EXAMPLES_WORKFLOWS -> {
                    // Stories 3.1/3.2 examples, then Story 3.5 guides: one stage, one checkpoint. Each stores its
                    // records, then links them: one writer at a time, so both phases batch too.
                    Stage examples = new ExamplesStage(args.samples(),
                            ctx -> com.luciadmcp.knowledge.catalog.sqlite.SqliteDocumentationStore.batchedWriter(ctx.catalogDbPath()),
                            ctx -> { try (var store = new SqliteCatalogStore(ctx.catalogDbPath())) { return store.allRecords(); } },
                            ctx -> SqliteRelationshipStore.batchedWriter(ctx.catalogDbPath()));
                    var guides = new GuidesStage(args.guides(),
                            ctx -> com.luciadmcp.knowledge.catalog.sqlite.SqliteDocumentationStore.batchedWriter(ctx.catalogDbPath()),
                            ctx -> { try (var store = new SqliteCatalogStore(ctx.catalogDbPath())) { return store.allRecords(); } },
                            ctx -> SqliteRelationshipStore.batchedWriter(ctx.catalogDbPath()),
                            pictureDescriptions);
                    var configFiles = args.config().map(root -> new ConfigFilesStage(root,
                            ctx -> com.luciadmcp.knowledge.catalog.sqlite.SqliteDocumentationStore.batchedWriter(ctx.catalogDbPath()),
                            ctx -> { try (var store = new SqliteCatalogStore(ctx.catalogDbPath())) { return store.allRecords(); } },
                            ctx -> SqliteRelationshipStore.batchedWriter(ctx.catalogDbPath())));
                    yield (ctx, failures) -> {
                        String part = PipelineStage.EXAMPLES_WORKFLOWS.name() + ": ";
                        times.time(part + "examples", () -> examples.execute(ctx, failures));
                        configFiles.ifPresent(config -> times.time(part + "config files", () -> config.execute(ctx, failures)));
                        var sampleDescriptions = new java.util.concurrent.atomic.AtomicReference<java.util.List<com.luciadmcp.knowledge.ingest.guides.GuideSection>>();
                        times.time(part + "guides", () -> sampleDescriptions.set(guides.stage(ctx, failures)));
                        if (ctx.analysis().isPresent()) times.time(part + "explanations", () -> {
                            try {
                                ExplanationCompiler.stage(ctx);
                            } catch (java.io.IOException | RuntimeException e) {
                                failures.accept(StageFailure.of(PipelineStage.EXAMPLES_WORKFLOWS,
                                        FailureSeverity.BUILD_INVALIDATING, "EXPLANATION_COMPILATION_FAILED: " + e.getMessage()));
                            }
                        });
                        times.time(part + "sample links", () -> {
                            try {
                                SampleDescriptionLinks.stage(ctx, sampleDescriptions.get(), failures);
                            } catch (RuntimeException e) {
                                failures.accept(StageFailure.of(PipelineStage.EXAMPLES_WORKFLOWS,
                                        FailureSeverity.BUILD_INVALIDATING, "SAMPLE_DESCRIPTION_LINKS_FAILED: " + e.getMessage()));
                            }
                        });
                    };
                }
                case LEXICAL_INDEX -> new LexicalIndexStage();
                case EMBEDDINGS -> new EmbeddingsStage();
                case VECTOR_INDEX -> new VectorIndexStage();
                case VALIDATION -> new BuildValidationStage(new com.luciadmcp.knowledge.domain.StandardBuildValidator(), ctx -> openBuildCatalog(ctx));
                default -> Stage.noOp();
            });
        }
        IngestPipelineRunner runner = new IngestPipelineRunner(stages, policy);
        runner.times = times;
        runner.copiesStages = true;
        runner.unsupported = java.util.Set.of(PipelineStage.EMBEDDINGS, PipelineStage.VECTOR_INDEX, PipelineStage.ACTIVATION);
        return runner;
    }

    private static SqliteCatalogStore openBuildCatalog(BuildContext context) {
        return openBuildCatalog(context, new SqliteCatalogStore(context.catalogDbPath()));
    }

    private static SqliteCatalogStore openBuildCatalog(BuildContext context, SqliteCatalogStore store) {
        try { store.bindManifest(IndexManifest.withDocumentation(context.buildId(),context.sdkVersion(),ContentHashes.runtimeFingerprint(),context.analysis().isPresent(),context.embedding().isPresent())); return store; }
        catch(RuntimeException e) { store.close(); throw e; }
    }

    @Override
    public void run(IngestArguments args) {
        PipelineResult result = runToResult(args);
        if (result.aborted() || containsSeverity(result.failures(), FailureSeverity.BUILD_INVALIDATING))
            throw new IllegalStateException("BUILD_INVALID: " + decisive(result.failures()));
    }

    /**
     * Runs the pipeline and returns its in-memory outcome. Completed stages are skipped on resume;
     * each newly completed stage is checkpointed before the next begins. A JSON ingestion report is
     * written before every return, including the aborted-return paths.
     *
     * @param args the validated six-path inputs
     * @return the outcome: completed stages, collected failures, and whether activation occurred
     */
    public PipelineResult runToResult(IngestArguments args) {
        times.restart();
        var read = new java.util.concurrent.atomic.AtomicReference<BuildContext.Inputs>();
        times.time("read inputs", () -> read.set(BuildContext.Inputs.read(args)));
        BuildContext.Inputs inputs = read.get();
        long prepareStart = System.nanoTime();
        BuildContext context = inputs.context(args);
        // Without a model folder the build is keyword-only, as before.
        var unsupported = new java.util.HashSet<>(this.unsupported);
        if (context.embedding().isPresent()) unsupported.removeAll(java.util.Set.of(PipelineStage.EMBEDDINGS, PipelineStage.VECTOR_INDEX));
        String toolchainFingerprint = toolchainFingerprint(context.embedding());
        // Story 2.4: the manifest now carries the build's real SDK version threaded through
        // BuildContext (AD-12). STUB_SDK_VERSION survives only as BuildContext.forInputs' fallback
        // when no --sdk-version is supplied — the persisted path uses the real value.
        IndexManifest manifest =
                unsupported.isEmpty() ? new IndexManifest(context.buildId(), context.sdkVersion(), toolchainFingerprint)
                        : IndexManifest.withDocumentation(context.buildId(), context.sdkVersion(), toolchainFingerprint, context.analysis().isPresent(), context.embedding().isPresent());

        if (args.reuse().isPresent()) {
            IndexManifest bound = manifest;
            times.time("prepare: copy reused records", () -> ReusedRecords.copy(args.reuse().get(), inputs, context, bound));
        }
        var reused = ReusedRecords.restore(context);
        CheckpointStore checkpoint = new CheckpointStore(context);
        if (copiesStages && reused.isEmpty()) {
            String javadocKey = inputs.javadocKey(context.embedding());
            EarlierBuild.writeKey(context, javadocKey);
            times.time("prepare: copy " + EarlierBuild.STAGES + " from an earlier build",
                    () -> EarlierBuild.copyJavadocStages(context, javadocKey, checkpoint));
        }

        List<StageFailure> collected = new ArrayList<>();
        PipelineStage[] all = PipelineStage.values();

        // Per-stage throughput for the report; every stage starts NOT_RUN and is updated as reached.
        Map<PipelineStage, StageStatus> statuses = new EnumMap<>(PipelineStage.class);
        for (PipelineStage stage : all) {
            statuses.put(stage, StageStatus.NOT_RUN);
        }

        times.add("prepare", (System.nanoTime() - prepareStart) / 1_000_000, null);
        for (int i = 0; i < all.length; i++) {
            PipelineStage stage = all[i];
            // A stage's time covers its resume checks too; note says why it did not run.
            long stageStart = System.nanoTime();
            String[] note = {null};
            try {
            if (unsupported.contains(stage)) {
                statuses.put(stage, StageStatus.SKIPPED_UNSUPPORTED);
                note[0] = StageStatus.SKIPPED_UNSUPPORTED.name();
                continue;
            }
            if (reused.isPresent() && ReusedRecords.STAGES.contains(stage)) {
                if (stage == PipelineStage.EXAMPLES_WORKFLOWS && reused.get().recompileExplanations()) {
                    var compiled = new ArrayList<StageFailure>();
                    ReusedRecords.compileExplanations(context, compiled::add);
                    collected.addAll(compiled);
                    if (containsSeverity(compiled, FailureSeverity.BUILD_INVALIDATING)) {
                        statuses.put(stage, StageStatus.FAILED);
                        return aborted(args, context, manifest, checkpoint, collected, statuses);
                    }
                }
                if (stage == PipelineStage.EXAMPLES_WORKFLOWS) {
                    // The application links come from the frozen context alone, so every reuse writes them again.
                    var linked = new ArrayList<StageFailure>();
                    ReusedRecords.linkApplications(context, linked::add);
                    collected.addAll(linked);
                    if (containsSeverity(linked, FailureSeverity.BUILD_INVALIDATING)) {
                        statuses.put(stage, StageStatus.FAILED);
                        return aborted(args, context, manifest, checkpoint, collected, statuses);
                    }
                }
                var carried = reused.get().failures(stage);
                collected.addAll(carried);
                // A stage with recorded failures stays FAILED, as it was in the source build's report.
                statuses.put(stage, carried.isEmpty() ? StageStatus.SKIPPED_ON_RESUME : StageStatus.FAILED);
                note[0] = "REUSED";
                if (carried.isEmpty()) checkpoint.markCompleted(stage);
                else if (policy == FailurePolicy.FAIL_FAST) return aborted(args, context, manifest, checkpoint, collected, statuses);
                continue;
            }
            if (stage == PipelineStage.CATALOG && checkpoint.isCompleted(stage) && !unsupported.isEmpty()
                    && CoverageSnapshot.restore(context).isEmpty()) {
                collected.add(StageFailure.of(stage,FailureSeverity.RECOVERABLE,"COVERAGE_UNAVAILABLE: missing, corrupt or mismatched snapshot"));
                if(policy==FailurePolicy.FAIL_FAST) {
                    statuses.put(stage,StageStatus.FAILED);
                    return aborted(args,context,manifest,checkpoint,collected,statuses);
                }
            }
            if (checkpoint.isCompleted(stage) && stages.get(i) instanceof LexicalIndexStage lexical) {
                var failures=new ArrayList<StageFailure>();lexical.validateCompleted(context,failures::add);
                if(!failures.isEmpty()) {
                    checkpoint.markIncomplete(stage);
                    collected.addAll(failures);statuses.put(stage,StageStatus.FAILED);
                    return aborted(args,context,manifest,checkpoint,collected,statuses);
                }
            }
            if (checkpoint.isCompleted(stage) && stages.get(i) instanceof RevalidatedStage revalidated && !stillValid(revalidated, context))
                checkpoint.markIncomplete(stage);
            if (checkpoint.isCompleted(stage) && !(stage == PipelineStage.VALIDATION && !unsupported.isEmpty())) {
                // Resume, or copied from an earlier build: done before. Its recorded failures are reported again,
                // as a run would report them.
                var carried = EarlierBuild.failures(context.stagingDir(), stage);
                collected.addAll(carried);
                statuses.put(stage, carried.isEmpty() ? StageStatus.SKIPPED_ON_RESUME : StageStatus.FAILED);
                note[0] = EarlierBuild.STAGES.contains(stage) && EarlierBuild.source(context.stagingDir()).isPresent()
                        ? "COPIED" : StageStatus.SKIPPED_ON_RESUME.name();
                if (!carried.isEmpty() && policy == FailurePolicy.FAIL_FAST) return aborted(args, context, manifest, checkpoint, collected, statuses);
                continue;
            }

            List<StageFailure> stageFailures = new ArrayList<>();
            stages.get(i).execute(context, stageFailures::add);
            collected.addAll(stageFailures);

            if (containsSeverity(stageFailures, FailureSeverity.BUILD_INVALIDATING)) {
                // Always abort and block activation, regardless of policy (AD-5). The stage is not
                // marked complete and ACTIVATION never runs.
                statuses.put(stage, StageStatus.FAILED);
                return aborted(args, context, manifest, checkpoint, collected, statuses);
            }

            if (policy == FailurePolicy.FAIL_FAST
                    && containsSeverity(stageFailures, FailureSeverity.RECOVERABLE)) {
                // Fail-fast: abort on the first recoverable failure. Stage not marked complete.
                statuses.put(stage, StageStatus.FAILED);
                return aborted(args, context, manifest, checkpoint, collected, statuses);
            }

            // Done, with no failure or only recoverable ones under collect-and-continue. The failures are recorded
            // before the checkpoint, so a resume reports them without running the stage again: the build ID covers
            // the inputs and the code, so a second run would find the same failures.
            EarlierBuild.recordFailures(context, stage, stageFailures);
            if (copiesStages && stage == PipelineStage.RELATIONSHIPS) EarlierBuild.snapshot(context);
            checkpoint.markCompleted(stage);
            statuses.put(stage, stageFailures.isEmpty() ? StageStatus.COMPLETED : StageStatus.FAILED);
            } finally {
                times.add(stage.name(), (System.nanoTime() - stageStart) / 1_000_000, note[0]);
            }
        }

        boolean activationOccurred = checkpoint.isCompleted(PipelineStage.ACTIVATION);
        writeReport(args, manifest, statuses, collected, activationOccurred, false);
        if (manifest.capabilities().contains(IndexManifest.VECTOR_SEARCH))
            manifest = manifest.withEmbedding(EmbeddingsStage.selected(context));
        return new PipelineResult(
                context, manifest, checkpoint.completedStages(), collected, activationOccurred, false);
    }

    static String toolchainFingerprint(java.util.Optional<com.luciadmcp.knowledge.domain.EmbeddingFingerprint.Model> embedding) {
        return ContentHashes.toolchainFingerprint(
                STUB_PARSER_VERSION,
                STUB_SCHEMA_VERSION,
                STUB_NORMALIZER_VERSION,
                STUB_RELATIONSHIP_RULES_VERSION,
                embedding.map(com.luciadmcp.knowledge.domain.EmbeddingFingerprint.Model::digest).orElse(STUB_EMBEDDING_CONFIG_ID));
    }

    /** What stopped the build. A full SDK has thousands of recoverable failures, listed in the report, that would hide it. */
    private static String decisive(List<StageFailure> failures) {
        var invalidating = failures.stream().filter(f -> f.severity() == FailureSeverity.BUILD_INVALIDATING).toList();
        if (invalidating.isEmpty()) return failures.toString();
        int others = failures.size() - invalidating.size();
        return invalidating + (others == 0 ? "" : " and " + others + " recoverable failures");
    }

    private static boolean stillValid(RevalidatedStage stage, BuildContext context) {
        try { return stage.stillValid(context); } catch (RuntimeException stale) { return false; }
    }

    private PipelineResult aborted(
            IngestArguments args,
            BuildContext context,
            IndexManifest manifest,
            CheckpointStore checkpoint,
            List<StageFailure> collected,
            Map<PipelineStage, StageStatus> statuses) {
        writeReport(args, manifest, statuses, collected, false, true);
        return new PipelineResult(
                context, manifest, checkpoint.completedStages(), collected, false, true);
    }

    /** Builds the report from run state and writes it to {@code {out}/{buildId}/ingestion-report.json}. */
    private void writeReport(
            IngestArguments args,
            IndexManifest manifest,
            Map<PipelineStage, StageStatus> statuses,
            List<StageFailure> collected,
            boolean activationOccurred,
            boolean aborted) {
        long reportStart = System.nanoTime();
        // A failed derived index must not modify or invalidate the authoritative source database.
        if (aborted && collected.stream().anyMatch(f -> f.severity()==FailureSeverity.BUILD_INVALIDATING
                && !java.util.Set.of(PipelineStage.LEXICAL_INDEX,PipelineStage.EMBEDDINGS,PipelineStage.VECTOR_INDEX).contains(f.stage()))) {
            Path invalidPath=args.out().resolve(".staging").resolve(manifest.buildId()).resolve(manifest.sdkVersion()).resolve(BuildContext.CATALOG_DB_FILE);
            if(java.nio.file.Files.isRegularFile(invalidPath)) try(var store=new SqliteCatalogStore(invalidPath)) { store.markInvalid(); }
            catch(RuntimeException ignored) { /* Original integrity failure remains the report's authority. */ }
        }
        List<IngestionReport.StageEntry> stageEntries = new ArrayList<>();
        for (PipelineStage stage : PipelineStage.values()) {
            stageEntries.add(new IngestionReport.StageEntry(stage, statuses.get(stage)));
        }

        List<IngestionReport.FailureEntry> failureEntries = new ArrayList<>();
        for (StageFailure f : collected) {
            String file = f.file().map(Path::toString).orElse(null);
            failureEntries.add(new IngestionReport.FailureEntry(
                    f.stage(), f.severity(), file, f.message()));
        }

        IngestionReport.ResolutionSummary resolutionSummary = IngestionReport.ResolutionSummary.empty();
        Path catalogPath = args.out().resolve(".staging").resolve(manifest.buildId()).resolve(manifest.sdkVersion()).resolve(BuildContext.CATALOG_DB_FILE);
        if (java.nio.file.Files.exists(catalogPath)) {
            // Report reads must not rewrite source schema/runtime metadata after index generation.
            // This handle produces no traversal continuations; its key remains local to this read.
            byte[] reportKey=new byte[32];new java.security.SecureRandom().nextBytes(reportKey);
            try (var store = new SqliteRelationshipStore(catalogPath,manifest.buildId(),
                    new com.luciadmcp.knowledge.domain.RelationshipScope(manifest.sdkVersion()),reportKey)) {
                resolutionSummary = IngestionReport.ResolutionSummary.from(store.resolutions(
                        new com.luciadmcp.knowledge.domain.RelationshipScope(manifest.sdkVersion())));
            } catch (RuntimeException e) {
                if (!aborted) throw e;
                // Keep the original handled failure and aborted result even when storage cannot reopen.
                // Null distinguishes unavailable counts from a successfully read empty evidence set.
                resolutionSummary = null;
            }
        }
        IngestionReport report = new IngestionReport(
                manifest,
                aborted,
                activationOccurred,
                stageEntries,
                failureEntries,
                resolutionSummary,
                CoverageSnapshot.restore(new BuildContext(manifest.buildId(), manifest.inputDigest(),
                        args.out().resolve(".staging").resolve(manifest.buildId()),manifest.sdkVersion())).orElse(null),
                GuidesReport.restore(args.out().resolve(".staging").resolve(manifest.buildId())).orElse(null),
                EmbeddingsReport.restore(args.out().resolve(".staging").resolve(manifest.buildId())).orElse(null),
                ReusedRecords.source(args.out().resolve(".staging").resolve(manifest.buildId()))
                        .or(() -> EarlierBuild.source(args.out().resolve(".staging").resolve(manifest.buildId()))).orElse(null),
                JavadocPicturesReport.restore(args.out().resolve(".staging").resolve(manifest.buildId())).orElse(null));

        Path reportPath = args.out().resolve(manifest.buildId()).resolve(REPORT_FILE);
        try {
            report.writeTo(reportPath);
            times.add("write report", (System.nanoTime() - reportStart) / 1_000_000, null);
            java.nio.file.Files.writeString(reportPath.resolveSibling(TIMES_FILE), times.toJson() + "\n");
        } catch (java.io.IOException e) {
            throw new IllegalStateException("BUILD_INVALID: REQUIRED_REPORT_WRITE_FAILED", e);
        } catch (UncheckedIOException e) {
            // The in-memory result (already computed by the caller) is still returned; a report-write
            // failure must not mask a run's actual outcome behind an unrelated I/O exception.
            throw new IllegalStateException("BUILD_INVALID: REQUIRED_REPORT_WRITE_FAILED",e);
        }
    }

    private static boolean containsSeverity(List<StageFailure> failures, FailureSeverity severity) {
        return failures.stream().anyMatch(f -> f.severity() == severity);
    }
}
