package com.luciadmcp.knowledge.cli.embed;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.DocumentationSource;
import com.luciadmcp.knowledge.domain.EmbeddingPassage;
import com.luciadmcp.knowledge.domain.KnowledgeRecord;
import com.luciadmcp.knowledge.domain.ParentText;
import com.luciadmcp.knowledge.domain.PicturePassages;
import com.luciadmcp.knowledge.domain.VectorIndex;
import com.luciadmcp.knowledge.embeddings.onnx.EmbeddingText;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/** Matches a build's prepared passages to saved vectors. Reads files only. */
public final class SavedVectors {
    private SavedVectors() { }

    /** Record and passage counts of one build; {@code missing} maps the key of each unsaved passage to its input. */
    public record Coverage(long embedded, Map<EmbeddingPassage.Skip, Long> skipped, long passages, Map<String, String> missing) { }

    public static Coverage coverage(DocumentationSource source, VectorCache cache) {
        var text = new EmbeddingText(ParentText.from(source));
        long[] counts = new long[2];
        var skipped = new EnumMap<EmbeddingPassage.Skip, Long>(EmbeddingPassage.Skip.class);
        for (var skip : EmbeddingPassage.Skip.values()) skipped.put(skip, 0L);
        var missing = new HashMap<String, String>();
        source.forEachRecord((record, sections) -> {
            var prepared = text.prepare(record, sections);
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

    /**
     * Picture passages and distinct picture files of one build; {@code missing} maps the key of each unsaved
     * picture to the picture ({@code cache} null: nothing is saved yet).
     */
    public record PictureCoverage(long passages, long files, Map<String, DocumentationPayload.Picture> missing) { }

    public static PictureCoverage pictureCoverage(DocumentationSource source, VectorCache cache) {
        long[] passages = new long[1];
        var files = new HashMap<String, DocumentationPayload.Picture>();
        source.forEachRecord((record, sections) -> {
            for (var p : PicturePassages.of(record, sections)) {
                passages[0]++;
                files.putIfAbsent(VectorCache.key(p.passage().input()), p.picture());
            }
        });
        var missing = new HashMap<String, DocumentationPayload.Picture>();
        files.forEach((key, picture) -> { if (cache == null || !cache.contains(key)) missing.put(key, picture); });
        return new PictureCoverage(passages[0], files.size(), missing);
    }

    /** Supplies index entries; fails on the first passage without a saved vector. */
    public static BiFunction<KnowledgeRecord, List<DocumentationPayload.Section>, List<VectorIndex.Entry>> entries(DocumentationSource source, VectorCache cache) {
        return entries(source, cache, null);
    }

    /** As {@link #entries(DocumentationSource, VectorCache)}, followed by one entry per picture when {@code pictures} is given. */
    public static BiFunction<KnowledgeRecord, List<DocumentationPayload.Section>, List<VectorIndex.Entry>> entries(DocumentationSource source, VectorCache cache, VectorCache pictures) {
        var text = new EmbeddingText(ParentText.from(source));
        return (record, sections) -> {
            var result = new ArrayList<VectorIndex.Entry>();
            for (var passage : text.prepare(record, sections).passages())
                result.add(new VectorIndex.Entry(passage, cache.get(VectorCache.key(passage.input()))));
            if (pictures != null) for (var p : PicturePassages.of(record, sections))
                result.add(new VectorIndex.Entry(p.passage(), pictures.get(VectorCache.key(p.passage().input()))));
            return result;
        };
    }
}
