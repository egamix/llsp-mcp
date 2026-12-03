package com.luciadmcp.knowledge.domain;

import java.util.List;

/**
 * One piece of a record prepared for embedding (AD-21). {@code input} is the exact model input;
 * {@code excerpt} is a verbatim substring of the block named by {@code label}, so a hit can be cited.
 */
public record EmbeddingPassage(String sectionId, String label, String excerpt, String input) {
    public EmbeddingPassage {
        if (sectionId == null || sectionId.isBlank() || label == null || excerpt == null || excerpt.isBlank()
                || excerpt.length() > 512 || input == null || input.isBlank())
            throw new IllegalArgumentException("invalid embedding passage");
    }

    /** Why a record has no passages. */
    public enum Skip { SIGNATURE_ONLY, NAVIGATION, EMPTY }

    /** A record's passages, or the reason it has none. */
    public record Prepared(List<EmbeddingPassage> passages, Skip skipped) {
        public Prepared {
            passages = List.copyOf(passages);
            if (passages.isEmpty() == (skipped == null)) throw new IllegalArgumentException("passages or a skip reason");
        }
    }

    /** The single text preparation shared by every embedding runtime and by the query side. */
    public interface Preparation {
        Prepared prepare(KnowledgeRecord record, List<DocumentationPayload.Section> sections);
    }
}
