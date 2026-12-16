package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore;
import com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource;
import com.luciadmcp.knowledge.domain.BuildValidator;
import com.luciadmcp.knowledge.domain.KnowledgeRecord;
import com.luciadmcp.knowledge.domain.PreparationContext;
import com.luciadmcp.knowledge.domain.RelationshipStore;
import com.luciadmcp.knowledge.domain.RelationshipType;
import com.luciadmcp.knowledge.ingest.guides.GuideSection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.function.Consumer;

final class SampleDescriptionLinks {
    private record Link(String description, RelationshipType type, String target, String evidence) {}

    static void stage(BuildContext context, List<GuideSection> descriptions, Consumer<StageFailure> failures) {
        if (descriptions.isEmpty() || context.sdkVersion().equals(IngestPipelineRunner.STUB_SDK_VERSION)) return;
        List<Link> links;
        try (var source = new SqliteSymbolSource(context.catalogDbPath(), BuildValidator.Operation.CLI)) {
            var units = context.analysis().map(batch -> batch.context().context().units()).orElseGet(List::of);
            links = prepare(context.sdkVersion(), descriptions, units, source, failures);
        }
        write(context, links, failures);
    }

    /**
     * Links sample descriptions to the explanations compiled into a reused catalog. The descriptions
     * and their DESCRIBES_SAMPLE links come from the copied build, so the guides are not read again.
     */
    static void relinkExplanations(BuildContext context, Consumer<StageFailure> failures) {
        if (context.sdkVersion().equals(IngestPipelineRunner.STUB_SDK_VERSION)) return;
        List<Link> links;
        try (var source = new SqliteSymbolSource(context.catalogDbPath(), BuildValidator.Operation.CLI)) {
            var byLauncher = new HashMap<String, String>();
            for (var described : source.describedSamples()) {
                String launcher = described.evidence().substring(described.evidence().lastIndexOf(' ') + 1);
                if (byLauncher.put(launcher, described.source()) != null)
                    throw new IllegalStateException("SAMPLE_DESCRIBED_TWICE: " + launcher);
            }
            if (byLauncher.isEmpty()) return;
            var units = context.analysis().map(batch -> batch.context().context().units()).orElseGet(List::of);
            links = new ArrayList<>(explanationLinks(units, byLauncher, source));
            links.addAll(applicationLinks(context.sdkVersion(), units, byLauncher, source, failures));
        }
        write(context, links, failures);
    }

    private static void write(BuildContext context, List<Link> links, Consumer<StageFailure> failures) {
        // Release the read snapshot before opening the batched writer on this SQLite file.
        try (var graph = SqliteRelationshipStore.batchedWriter(context.catalogDbPath())) {
            // Application links come from the context alone: written again every time, also on --reuse.
            graph.deleteRecordLinks(context.sdkVersion(), RelationshipType.APPLICATION_FILE);
            for (var link : links) {
                if (graph.putRecordLink(context.sdkVersion(), link.description(), link.type(),
                        link.target(), link.evidence()).status() == RelationshipStore.PutStatus.IDENTITY_CLASH) {
                    failures.accept(StageFailure.of(PipelineStage.EXAMPLES_WORKFLOWS,
                            FailureSeverity.BUILD_INVALIDATING, "Sample description link identity clash: " + link.evidence()));
                }
            }
        }
    }

    private static List<Link> prepare(String sdk, List<GuideSection> descriptions, List<PreparationContext.Unit> units,
            SqliteSymbolSource source, Consumer<StageFailure> failures) {
        var links = new ArrayList<Link>();
        var byLauncher = new HashMap<String, String>();
        for (var description : descriptions) {
            String launcher = description.sampleLauncher().orElseThrow();
            String path = launcher.replace('.', '/') + ".java";
            String id = description.record().id();
            String exampleId = KnowledgeRecord.exampleId(sdk, path, launcher, "");
            if (source.knowledgeRecord(exampleId).isEmpty()) {
                failures.accept(StageFailure.of(PipelineStage.EXAMPLES_WORKFLOWS,
                        FailureSeverity.RECOVERABLE, "No indexed sample source for " + launcher));
                continue;
            }
            var locator = description.record().locator();
            String evidence = locator.relativePath() + ":" + locator.lines().orElseThrow().first() + " " + launcher;
            links.add(new Link(id, RelationshipType.DESCRIBES_SAMPLE, exampleId, evidence));
            byLauncher.put(launcher, id);
        }
        links.addAll(explanationLinks(units, byLauncher, source));
        links.addAll(applicationLinks(sdk, units, byLauncher, source, failures));
        return links;
    }

    /**
     * The application files of each sample card as {@code APPLICATION_FILE} links to the file-level example records
     * ({@link ApplicationFiles}). A file with no file-level record gets no link; one failure message counts them.
     */
    private static List<Link> applicationLinks(String sdk, List<PreparationContext.Unit> units, java.util.Map<String, String> byLauncher,
            SqliteSymbolSource source, Consumer<StageFailure> failures) {
        var links = new ArrayList<Link>();
        var missing = new ArrayList<String>();
        for (var application : ApplicationFiles.of(units, byLauncher)) {
            String launcherId = null;
            for (var file : application.files()) {
                String id = KnowledgeRecord.exampleId(sdk, file.path(), ApplicationFiles.typeName(file.path()), "");
                if (source.knowledgeRecord(id).isEmpty()) { missing.add(file.path()); continue; }
                if (file.role() == ApplicationFiles.Role.LAUNCHER) launcherId = id;
                links.add(new Link(application.card(), RelationshipType.APPLICATION_FILE, id, file.role().name() + " " + file.path()));
            }
            // Shared folders are served from the evidence of links to the launcher's file; there is no other place to keep them.
            final String launcherTarget = launcherId;
            if (launcherTarget != null) application.sharedFolders().forEach((folder, count) ->
                    links.add(new Link(application.card(), RelationshipType.APPLICATION_FILE, launcherTarget, ApplicationFiles.SHARED_FOLDER + " " + count + " " + folder)));
        }
        if (!missing.isEmpty()) failures.accept(StageFailure.of(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE,
                "APPLICATION_FILE: " + missing.size() + " application files have no file-level example record and no link: " + missing.stream().limit(20).toList()));
        return links;
    }

    private static List<Link> explanationLinks(List<PreparationContext.Unit> units, java.util.Map<String, String> byLauncher,
            SqliteSymbolSource source) {
        var links = new ArrayList<Link>();
        var ownersByPath = new HashMap<String, String>();
        for (var unit : units) {
            if (unit.kind() != PreparationContext.Kind.JAVA) continue;
            String path = unit.path().startsWith("src/") ? unit.path().substring(4) : unit.path();
            // An entry point identifies its own card. Helper files require a unique frozen application owner.
            String owner = byLauncher.get(path.replace('/', '.').replaceFirst("\\.java$", ""));
            if (owner == null && unit.membership() == PreparationContext.Membership.APPLICATION && unit.entryHints().size() == 1) {
                owner = byLauncher.get(unit.entryHints().getFirst());
            }
            if (owner != null) ownersByPath.put(path, owner);
        }
        for (var explanation : source.explanationIds()) {
            var linkedDescriptions = new HashSet<String>();
            for (var citation : source.contentLinks(explanation)) {
                if (citation.type() != RelationshipType.CITES_SAMPLE) continue;
                String path = source.knowledgeRecord(citation.target()).orElseThrow().locator().relativePath();
                String description = ownersByPath.get(path);
                if (description != null && linkedDescriptions.add(description)) {
                    links.add(new Link(description, RelationshipType.RELATED_EXPLANATION, explanation,
                            path + " " + citation.evidence()));
                }
            }
        }
        return links;
    }
}
