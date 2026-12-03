package com.luciadmcp.knowledge.domain;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Nearest-neighbour discovery over saved passage vectors (AD-1). Hits are records, best passage first. */
public interface VectorIndex extends AutoCloseable {
    String RECIPE = "lucene-hnsw/1;dot-product;best-passage";

    /** Ties the index to one catalog build and one embedding space. */
    record Binding(SymbolSourceBinding source, String runtimeFingerprint, String embeddingFingerprint, int dimension, String recipe) {
        public Binding {
            Objects.requireNonNull(source); ExactSymbolQuery.text(runtimeFingerprint); ExactSymbolQuery.text(embeddingFingerprint);
            ExactSymbolQuery.text(recipe);
        }
        public static Binding of(DocumentationSource source, EmbeddingFingerprint embedding) {
            return new Binding(source.binding(), source.runtimeFingerprint(), embedding.digest(), embedding.model().dimension(), RECIPE);
        }
    }

    /** A saved passage with its vector, ready to index. */
    record Entry(EmbeddingPassage passage, float[] vector) { }

    /** {@code filters} use {@link LexicalIndex#FILTER_FIELDS} and apply inside the search. */
    record Query(float[] vector, int limit, Map<String, String> filters) {
        public Query {
            Objects.requireNonNull(vector); filters = Map.copyOf(filters);
            if (limit < 1 || limit > 1000) throw new IllegalArgumentException("INVALID_REQUEST: vector limit");
            if (!LexicalIndex.FILTER_FIELDS.containsAll(filters.keySet())) throw new IllegalArgumentException("INVALID_REQUEST: unsupported filter");
            filters.values().forEach(ExactSymbolQuery::text);
        }
    }

    record Hit(String recordId, float score, String sectionId, String label, String excerpt) { }

    /** {@code exhausted} is true when fewer than the requested number of records exist. */
    record Page(Binding binding, List<Hit> hits, boolean exhausted) {
        public Page { hits = List.copyOf(hits); }
    }

    Binding binding();
    Page search(Query query);
    @Override void close();
}
