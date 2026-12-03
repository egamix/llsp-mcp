package com.luciadmcp.knowledge.cli.embed;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.DocumentationSource;
import com.luciadmcp.knowledge.domain.EmbeddingPassage;
import com.luciadmcp.knowledge.domain.KnowledgeRecord;
import com.luciadmcp.knowledge.domain.VectorIndex;
import com.luciadmcp.knowledge.embeddings.onnx.EmbeddingText;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/** Matches a build's prepared passages to saved vectors. Reads files only. */
public final class SavedVectors {
    private static final EmbeddingText TEXT = new EmbeddingText();

    private SavedVectors() { }

    /** Record and passage counts of one build; {@code missing} maps the key of each unsaved passage to its input. */
    public record Coverage(long embedded, Map<EmbeddingPassage.Skip, Long> skipped, long passages, Map<String, String> missing) { }

    public static Coverage coverage(DocumentationSource source, VectorCache cache) {
        long[] counts = new long[2];
        var skipped = new EnumMap<EmbeddingPassage.Skip, Long>(EmbeddingPassage.Skip.class);
        for (var skip : EmbeddingPassage.Skip.values()) skipped.put(skip, 0L);
        var missing = new HashMap<String, String>();
        source.forEachRecord((record, sections) -> {
            var prepared = TEXT.prepare(record, sections);
            if (prepared.skipped() != null) { skipped.merge(prepared.skipped(), 1L, Long::sum); return; }
            counts[0]++;
            for (var passage : prepared.passages()) {
                counts[1]++;
                String key = VectorCache.key(passage.input());
                if (!cache.contains(key)) missing.put(key, passage.input());
            }
        });
        return new Coverage(counts[0], skipped, counts[1], missing);
    }

    /** Supplies index entries; fails on the first passage without a saved vector. */
    public static BiFunction<KnowledgeRecord, List<DocumentationPayload.Section>, List<VectorIndex.Entry>> entries(VectorCache cache) {
        return (record, sections) -> TEXT.prepare(record, sections).passages().stream()
                .map(passage -> new VectorIndex.Entry(passage, cache.get(VectorCache.key(passage.input())))).toList();
    }
}
