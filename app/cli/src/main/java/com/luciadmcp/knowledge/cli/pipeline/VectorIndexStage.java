package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource;
import com.luciadmcp.knowledge.cli.embed.SavedVectors;
import com.luciadmcp.knowledge.cli.embed.VectorCache;
import com.luciadmcp.knowledge.domain.VectorIndex;
import com.luciadmcp.knowledge.search.lucene.LuceneVectorIndex;
import java.util.function.Consumer;

/** Builds the vector index from the admitted SQLite snapshot and the saved vectors. */
final class VectorIndexStage implements Stage, RevalidatedStage {
    @Override public void execute(BuildContext context, Consumer<StageFailure> failures) {
        try {
            var fingerprint = EmbeddingsStage.selected(context);
            try (var source = new SqliteSymbolSource(context.catalogDbPath()); var cache = VectorCache.reader(context.out(), fingerprint);
                    var pictures = fingerprint.pictures() == null ? null : VectorCache.picturesReader(context.out(), fingerprint)) {
                // Each slice gets its own catalog reader and its own passage text; the vector files are read by position, so
                // the threads share them.
                LuceneVectorIndex.build(context.vectorIndexPath(), source, VectorIndex.Binding.of(source, fingerprint),
                        () -> new SqliteSymbolSource(context.catalogDbPath()), reader -> SavedVectors.entries(reader, cache, pictures));
            }
            if (!stillValid(context)) throw new IllegalStateException("vector index did not reopen");
        } catch (RuntimeException failure) {
            failures.accept(StageFailure.of(PipelineStage.VECTOR_INDEX, FailureSeverity.BUILD_INVALIDATING,
                    "VECTOR_INDEX_FAILED: " + failure.getMessage()));
        }
    }

    @Override public boolean stillValid(BuildContext context) {
        try (var source = new SqliteSymbolSource(context.catalogDbPath());
                var index = new LuceneVectorIndex(context.vectorIndexPath(), VectorIndex.Binding.of(source, EmbeddingsStage.selected(context)))) {
            return index.passages() > 0;
        } catch (RuntimeException stale) { return false; }
    }
}
