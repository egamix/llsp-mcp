package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.domain.DocumentationStore;
import com.luciadmcp.knowledge.domain.RelationshipStore;
import com.luciadmcp.knowledge.domain.SourceAdmission;
import com.luciadmcp.knowledge.domain.StoredCatalogRecord;
import com.luciadmcp.knowledge.ingest.examples.ConfigFileExtractor;
import com.luciadmcp.knowledge.ingest.examples.ExampleLinker;
import com.luciadmcp.knowledge.ingest.examples.JavaExampleExtractor;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Stores every file under the {@code --config} root as one example record (Lucy add-on lists and {@code .cfg} files,
 * properties, schemas, SLD styles, build and launch scripts), then links each record to the API types it names by
 * their fully qualified names (USES_TYPE). The root holds copies of the SDK files under their install-relative paths,
 * made by {@code tools/config-files/collect.py}, so the citation is the path in the SDK install.
 * Per-file problems are recoverable.
 */
public final class ConfigFilesStage implements Stage {
    private final Path root;
    private final Function<BuildContext, DocumentationStore> store;
    private final Function<BuildContext, List<StoredCatalogRecord>> catalog;
    private final Function<BuildContext, RelationshipStore> relationships;
    private final ConfigFileExtractor extractor = new ConfigFileExtractor();

    private record Stored(Path file, JavaExampleExtractor.Example example) {}

    public ConfigFilesStage(Path root, Function<BuildContext, DocumentationStore> store,
            Function<BuildContext, List<StoredCatalogRecord>> catalog, Function<BuildContext, RelationshipStore> relationships) {
        this.root = root;
        this.store = store;
        this.catalog = catalog;
        this.relationships = relationships;
    }

    @Override public void execute(BuildContext context, Consumer<StageFailure> failures) {
        var files = SourceAdmission.enumerate(root).stream().sorted().toList();
        if (files.isEmpty()) return;
        var stored = new ArrayList<Stored>();
        try (var out = store.apply(context)) {
            for (Path file : files) {
                String relative = SourceAdmission.relative(root, file);
                try {
                    var result = extractor.extract(context.sdkVersion(), relative, SourceAdmission.read(file));
                    for (String issue : result.issues())
                        failures.accept(StageFailure.ofFile(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE, file, issue));
                    if (result.example().isEmpty()) continue;
                    var example = result.example().get();
                    if (out.putAtomically(example.record(), example.payload()) == DocumentationStore.WriteStatus.IDENTITY_CLASH)
                        failures.accept(StageFailure.ofFile(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE, file,
                                relative + ": configuration identity clash"));
                    else stored.add(new Stored(file, example));
                } catch (IOException | RuntimeException e) {
                    failures.accept(StageFailure.ofFile(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE, file,
                            relative + ": configuration file not stored: " + e.getMessage()));
                }
            }
        }
        var keys = catalog.apply(context).stream().map(r -> r.record().canonicalKey()).toList();
        var linker = new ExampleLinker(keys, Map.of());
        try (var graph = relationships.apply(context)) {
            for (var file : stored) {
                try {
                    for (var link : linker.link("", List.of(), file.example().usages()))
                        if (graph.putRecordLink(context.sdkVersion(), file.example().record().id(), link.type(), link.targetKey(), link.evidence())
                                .status() == RelationshipStore.PutStatus.IDENTITY_CLASH)
                            failures.accept(StageFailure.ofFile(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE, file.file(),
                                    "configuration link identity clash: " + link.evidence()));
                } catch (RuntimeException e) {
                    failures.accept(StageFailure.ofFile(PipelineStage.EXAMPLES_WORKFLOWS, FailureSeverity.RECOVERABLE, file.file(),
                            "configuration links not stored: " + e.getMessage()));
                }
            }
        }
    }
}
