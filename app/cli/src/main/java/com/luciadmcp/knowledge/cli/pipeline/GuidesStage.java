package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.domain.PictureFiles;
import com.luciadmcp.knowledge.domain.DocumentationStore;
import com.luciadmcp.knowledge.domain.ReferenceResolution;
import com.luciadmcp.knowledge.domain.RelationshipStore;
import com.luciadmcp.knowledge.domain.SourceAdmission;
import com.luciadmcp.knowledge.domain.StoredCatalogRecord;
import com.luciadmcp.knowledge.ingest.guides.GuideAllowlist;
import com.luciadmcp.knowledge.ingest.guides.GuideExtractor;
import com.luciadmcp.knowledge.ingest.guides.GuideLinker;
import com.luciadmcp.knowledge.ingest.guides.GuideSection;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Story 3.5: stores each section of the allowlisted guide files under {@code --guides} as a {@code GUIDE}
 * record, then resolves the Luciad names each section mentions against the catalog: an exact name becomes a
 * {@code SEE_ALSO} edge, and every verdict (exact, ambiguous, unresolved) is stored as reference evidence.
 * Runs inside {@link PipelineStage#EXAMPLES_WORKFLOWS}, after the examples. Without an allowlist file, or when
 * it selects nothing, the stage stores nothing and opens no store, so the build equals one with an empty
 * guides folder. Per-file and per-section problems are recoverable; the guide coverage goes to
 * {@link GuidesReport}.
 */
public final class GuidesStage implements Stage {
    private final Path guides;
    private final Function<BuildContext, DocumentationStore> store;
    private final Function<BuildContext, List<StoredCatalogRecord>> catalog;
    private final Function<BuildContext, RelationshipStore> relationships;
    private final GuideExtractor extractor = new GuideExtractor();
    private final java.util.Map<String, String> pictureDescriptions;

    private record Stored(Path file, String path, List<GuideSection> sections, long failed, List<String> warnings, GuidesReport.Pictures pictures) {}

    public GuidesStage(Path guides, Function<BuildContext, DocumentationStore> store,
            Function<BuildContext, List<StoredCatalogRecord>> catalog, Function<BuildContext, RelationshipStore> relationships) {
        this(guides, store, catalog, relationships, java.util.Map.of());
    }

    /** As above, adding {@code pictureDescriptions} (file hash to text) to the picture blocks of the pages. */
    public GuidesStage(Path guides, Function<BuildContext, DocumentationStore> store,
            Function<BuildContext, List<StoredCatalogRecord>> catalog, Function<BuildContext, RelationshipStore> relationships,
            java.util.Map<String, String> pictureDescriptions) {
        this.pictureDescriptions = java.util.Map.copyOf(pictureDescriptions);
        this.guides = guides;
        this.store = store;
        this.catalog = catalog;
        this.relationships = relationships;
    }

    @Override public void execute(BuildContext context, Consumer<StageFailure> failures) {
        stage(context, failures);
    }

    List<GuideSection> stage(BuildContext context, Consumer<StageFailure> failures) {
        List<Path> files = guides != null && Files.isDirectory(guides) ? SourceAdmission.enumerate(guides) : List.of();
        Path allowlistFile = guides == null ? null : guides.resolve(GuideAllowlist.FILE);
        if (allowlistFile == null || !Files.isRegularFile(allowlistFile)) {
            new GuidesReport("NOT_FOUND", 0, files.size(), List.of()).write(context);
            return List.of();
        }
        GuideAllowlist allowlist;
        try {
            allowlist = GuideAllowlist.parse(SourceAdmission.read(allowlistFile));
        } catch (IOException e) {
            failures.accept(StageFailure.ofFile(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE, allowlistFile,
                    GuideAllowlist.FILE + " not read: " + e.getMessage()));
            allowlist = GuideAllowlist.parse(new byte[0]);
        }
        for (var problem : allowlist.problems())
            failures.accept(StageFailure.ofFile(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE, allowlistFile,
                    GuideAllowlist.FILE + " line " + problem.line() + " ignored ('" + problem.pattern() + "'): " + problem.reason()));
        var selected = new ArrayList<Path>();
        long skipped = 0;
        for (Path file : files) {
            String relative = SourceAdmission.relative(guides, file);
            if (relative.equals(GuideAllowlist.FILE)) continue;
            if (GuideAllowlist.isGuideFile(relative) && allowlist.matches(relative)) selected.add(file); else skipped++;
        }
        var entries = new ArrayList<GuidesReport.FileEntry>();
        var stored = selected.isEmpty() ? List.<Stored>of() : store(context, selected, failures);
        if (!stored.isEmpty()) entries.addAll(link(context, stored, failures));
        new GuidesReport("FOUND", allowlist.patternCount(), skipped, entries).write(context);
        return stored.stream().flatMap(file -> file.sections().stream())
                .filter(section -> section.sampleLauncher().isPresent()).toList();
    }

    private List<Stored> store(BuildContext context, List<Path> selected, Consumer<StageFailure> failures) {
        var out = new ArrayList<Stored>();
        var pictureFiles = PictureFiles.onDisk(guides).describedBy(pictureDescriptions);
        try (var documentation = store.apply(context)) {
            for (Path file : selected) {
                String relative = SourceAdmission.relative(guides, file);
                var kept = new ArrayList<GuideSection>();
                long failed = 0;
                var warnings = new ArrayList<String>();
                var pictures = GuidesReport.Pictures.NONE;
                try {
                    var result = extractor.extract(context.sdkVersion(), relative, SourceAdmission.read(file), pictureFiles);
                    warnings.addAll(result.warnings());
                    var counts = result.pictures();
                    for (String failure : result.failures()) {
                        failed++;
                        failures.accept(StageFailure.ofFile(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE, file, failure));
                    }
                    for (var section : result.sections()) {
                        if (documentation.putAtomically(section.record(), section.payload()) == DocumentationStore.WriteStatus.IDENTITY_CLASH) {
                            failed++;
                            failures.accept(StageFailure.ofFile(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE, file,
                                    relative + ": guide identity clash for section " + section.payload().sections().getFirst().title()));
                        } else kept.add(section);
                    }
                    long stored = kept.stream().flatMap(s -> s.payload().sections().stream()).flatMap(s -> s.blocks().stream())
                            .filter(b -> b.picture().isPresent()).count();
                    pictures = new GuidesReport.Pictures(counts.found(), stored, counts.outsideContent(), counts.icons(), counts.unresolved());
                } catch (IOException | RuntimeException e) {
                    failed++;
                    failures.accept(StageFailure.ofFile(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE, file,
                            relative + ": guide not stored: " + e.getMessage()));
                }
                out.add(new Stored(file, relative, kept, failed, warnings, pictures));
            }
        }
        return out;
    }

    private List<GuidesReport.FileEntry> link(BuildContext context, List<Stored> stored, Consumer<StageFailure> failures) {
        var entries = new ArrayList<GuidesReport.FileEntry>();
        boolean any = stored.stream().anyMatch(s -> !s.sections().isEmpty());
        GuideLinker linker = any ? new GuideLinker(catalog.apply(context), context.sdkVersion()) : null;
        try (var graph = any ? relationships.apply(context) : null) {
            for (var file : stored) {
                long[] counts = new long[3];
                for (var section : file.sections()) {
                    try {
                        for (var link : linker.link(section)) {
                            graph.putResolution(link.resolution());
                            counts[link.resolution().status().ordinal()]++;
                            if (link.targetKey().isPresent() && graph.putRecordLink(context.sdkVersion(), section.record().id(),
                                    link.resolution().relationshipType(), link.targetKey().get(), link.evidence()).status()
                                    == RelationshipStore.PutStatus.IDENTITY_CLASH)
                                failures.accept(StageFailure.ofFile(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE, file.file(),
                                        "guide link identity clash: " + link.evidence()));
                        }
                    } catch (RuntimeException e) {
                        failures.accept(StageFailure.ofFile(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE, file.file(),
                                file.path() + ": guide names not linked for section " + section.payload().sections().getFirst().title() + ": " + e.getMessage()));
                    }
                }
                String status = file.failed() == 0 ? file.sections().isEmpty() ? "EMPTY" : "STORED" : file.sections().isEmpty() ? "FAILED" : "PARTIAL";
                entries.add(new GuidesReport.FileEntry(file.path(), status, file.sections().size(), file.failed(),
                        counts[ReferenceResolution.Status.EXACT.ordinal()], counts[ReferenceResolution.Status.AMBIGUOUS.ordinal()],
                        counts[ReferenceResolution.Status.UNRESOLVED.ordinal()], file.warnings(),file.sections().isEmpty()?"guide":file.sections().getFirst().record().sourceKind().orElseThrow(),
                        file.sections().isEmpty()?null:file.sections().getFirst().record().locator().original().map(com.luciadmcp.knowledge.domain.SourceLocator.OriginalDocument::relativePath).orElse(null),
                        file.pictures()));
            }
        }
        return entries;
    }
}
