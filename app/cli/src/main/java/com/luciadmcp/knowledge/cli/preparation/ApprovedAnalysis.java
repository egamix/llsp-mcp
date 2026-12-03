package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.cli.IngestArguments;
import com.luciadmcp.knowledge.domain.AnalysisPackage;
import com.luciadmcp.knowledge.domain.KnowledgeRecord;
import com.luciadmcp.knowledge.domain.PreparationContext;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The operator's approval and the immutable inputs it binds. */
public record ApprovedAnalysis(ContextSnapshotStore context, AnalysisPackage output, AnalysisPackage.Approval approval) {
    public static final String DIRECTORY = "approved-analysis";
    private static final String PACKAGE_FILE = "analysis-package.json";
    private static final String APPROVAL_FILE = "analysis-approval.json";

    public static ApprovedAnalysis open(IngestArguments.AnalysisInputs input, String sdk) {
        return read(ContextSnapshotStore.open(input.context()), input.output(), input.approval(), sdk);
    }

    public static ApprovedAnalysis retained(Path directory, String sdk) {
        return read(ContextSnapshotStore.openRetained(directory.resolve("context")),
                directory.resolve(PACKAGE_FILE), directory.resolve(APPROVAL_FILE), sdk);
    }

    private static ApprovedAnalysis read(ContextSnapshotStore store, Path outputFile, Path approvalFile, String sdk) {
        try {
            if (!store.context().sdkVersion().equals(sdk)) throw new IllegalArgumentException("ANALYSIS_SDK_MISMATCH");
            var output = ContextSnapshotStore.readAnalysis(outputFile, store);
            if (output.claims().isEmpty()) throw new IllegalArgumentException("EMPTY_ANALYSIS_BATCH");
            return new ApprovedAnalysis(store, output, ContextSnapshotStore.readApproval(approvalFile, output));
        } catch (IOException e) {
            throw new UncheckedIOException("ANALYSIS_INPUT_UNAVAILABLE", e);
        }
    }

    public List<String> identityFields() {
        return List.of(approval.version(), approval.owner(), approval.outputDigest(), approval.contextDigest(), approval.evidenceDigest());
    }

    public KnowledgeRecord.Governance governance() {
        return new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED, approval.owner(),
                output.version() + "/" + output.digest(),
                approval.version() + "/" + approval.contextDigest() + "/" + approval.evidenceDigest());
    }

    /** Retain the context inventory plus bytes used by the grounding pass and stored citations. */
    public void retain(Path directory) throws IOException {
        Set<String> sources = new HashSet<>();
        for (var claim : output.claims()) {
            claim.evidence().forEach(ref -> sources.add(ref.sourceId()));
            claim.apiMentions().forEach(mention -> mention.evidence().forEach(ref -> sources.add(ref.sourceId())));
        }
        for (var association : output.associations()) {
            sources.add(association.targetSourceId());
            association.evidence().forEach(ref -> sources.add(ref.sourceId()));
        }
        for (var unit : context.context().units())
            if (unit.kind() == PreparationContext.Kind.GUIDE) sources.add(unit.id());
        context.retain(directory.resolve("context"), sources);
        Files.write(directory.resolve(PACKAGE_FILE), ContextSnapshotStore.bytes(output));
        Files.write(directory.resolve(APPROVAL_FILE), ContextSnapshotStore.bytes(approval));
    }
}
