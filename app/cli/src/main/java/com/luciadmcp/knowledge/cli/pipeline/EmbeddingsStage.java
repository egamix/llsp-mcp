package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource;
import com.luciadmcp.knowledge.cli.embed.EmbeddingSelection;
import com.luciadmcp.knowledge.cli.embed.SavedVectors;
import com.luciadmcp.knowledge.cli.embed.VectorCache;
import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import java.util.function.Consumer;

/** Checks that every passage of the build has a saved vector. Computes none: that is the {@code embed} command's job. */
final class EmbeddingsStage implements Stage, RevalidatedStage {
    @Override public void execute(BuildContext context, Consumer<StageFailure> failures) {
        try {
            var fingerprint = selected(context);
            try (var source = new SqliteSymbolSource(context.catalogDbPath()); var cache = VectorCache.reader(context.out(), fingerprint)) {
                var coverage = SavedVectors.coverage(source, cache);
                if (!coverage.missing().isEmpty())
                    throw new IllegalStateException(coverage.missing().size() + " of " + coverage.passages() + " passages have no saved vector");
                SavedVectors.PictureCoverage pictures = null;
                if (fingerprint.pictures() != null) try (var saved = VectorCache.picturesReader(context.out(), fingerprint)) {
                    pictures = SavedVectors.pictureCoverage(source, saved);
                    if (!pictures.missing().isEmpty())
                        throw new IllegalStateException(pictures.missing().size() + " of " + pictures.files() + " pictures have no saved vector");
                }
                EmbeddingsReport.of(fingerprint, coverage, pictures).write(context);
            }
        } catch (RuntimeException failure) {
            failures.accept(StageFailure.of(PipelineStage.EMBEDDINGS, FailureSeverity.BUILD_INVALIDATING,
                    "VECTORS_MISSING: " + failure.getMessage() + "; run the embed command for build " + context.buildId() + ", then repeat ingest"));
        }
    }

    /** The embedding the operator prepared for this build; it must use the model given to {@code ingest}. */
    static EmbeddingFingerprint selected(BuildContext context) {
        var fingerprint = EmbeddingSelection.read(context.stagingDir())
                .orElseThrow(() -> new IllegalStateException("no vectors were prepared for this build"));
        if (!fingerprint.model().equals(context.embedding().orElseThrow()))
            throw new IllegalStateException("saved vectors use a different embedding model");
        return fingerprint;
    }

    /** A later {@code embed} may have selected other vectors, so the stage must run again. */
    @Override public boolean stillValid(BuildContext context) {
        return EmbeddingsReport.restore(context.stagingDir()).filter(json -> json.contains(selected(context).digest())).isPresent();
    }
}
