package com.luciadmcp.knowledge.domain;

import java.util.List;
import java.util.Optional;

/** Read-only documentation view sharing the validated symbol source's pinned snapshot. */
public interface DocumentationSource extends AutoCloseable {
    SymbolSourceBinding binding();
    String runtimeFingerprint();
    List<String> documentationIdsAfter(String afterId, int limit);
    Optional<KnowledgeRecord> knowledgeRecord(String recordId);
    List<DocumentationPayload.Section> sections(String recordId, int offset, int limit);
    /** Bounded hash-preserving read from the same pinned snapshot. */
    default Optional<DocumentationStore.SectionPage> sectionPage(String recordId, int offset, int limit) {
        throw new UnsupportedOperationException("bounded page port unavailable");
    }
    /** Visits every record in ID order with all its sections, in bounded reads. */
    default void forEachRecord(java.util.function.BiConsumer<KnowledgeRecord, List<DocumentationPayload.Section>> visitor) {
        String cursor = "";
        while (true) {
            var ids = documentationIdsAfter(cursor, 128);
            for (String id : ids) {
                if (id.compareTo(cursor) <= 0) throw new IllegalStateException("SOURCE_CURSOR_ORDER");
                visit(id, visitor);
                cursor = id;
            }
            if (ids.size() < 128) return;
        }
    }
    /** Every documented record ID, in order. */
    default List<String> documentationIds() {
        var all = new java.util.ArrayList<String>();
        String cursor = "";
        while (true) {
            var ids = documentationIdsAfter(cursor, 128);
            for (String id : ids) {
                if (id.compareTo(cursor) <= 0) throw new IllegalStateException("SOURCE_CURSOR_ORDER");
                all.add(id);
                cursor = id;
            }
            if (ids.size() < 128) return all;
        }
    }
    /** As {@link #forEachRecord(java.util.function.BiConsumer)}, for the given IDs, which must be in order. */
    default void forEachRecord(List<String> ids, java.util.function.BiConsumer<KnowledgeRecord, List<DocumentationPayload.Section>> visitor) {
        String cursor = "";
        for (String id : ids) {
            if (id.compareTo(cursor) <= 0) throw new IllegalStateException("SOURCE_CURSOR_ORDER");
            visit(id, visitor);
            cursor = id;
        }
    }
    private void visit(String id, java.util.function.BiConsumer<KnowledgeRecord, List<DocumentationPayload.Section>> visitor) {
        var record = knowledgeRecord(id).orElseThrow(() -> new IllegalStateException("MISSING_METADATA"));
        if (!record.id().equals(id) || !record.sdkVersion().equals(binding().sdkVersion()))
            throw new IllegalStateException("FOREIGN_SOURCE_RECORD");
        var all = new java.util.ArrayList<DocumentationPayload.Section>();
        while (true) {
            var batch = sections(id, all.size(), 16);
            all.addAll(batch);
            if (all.size() > DocumentationPayload.MAX_SECTIONS) throw new IllegalStateException("SOURCE_SECTION_LIMIT");
            if (batch.size() < 16) break;
        }
        if (all.isEmpty()) throw new IllegalStateException("MISSING_CONTENT");
        visitor.accept(record, List.copyOf(all));
    }
    /**
     * Example records from the sample source file at {@code relativePath} (such as
     * {@code samples/x/Foo.java}), or from every sample file named {@code Foo.java} when {@code relativePath} has no
     * folder; ordered by path, then first line. Empty when the source cannot look this up.
     */
    default List<String> exampleRecordsInFile(String relativePath, int limit) { return List.of(); }
    /**
     * Records the type record {@code recordId} extends or implements directly ({@code EXTENDS_CLASS},
     * {@code EXTENDS_INTERFACE}, {@code IMPLEMENTS} edges), in edge order. Empty when the source holds no edges.
     */
    default List<String> directSupertypeIds(String recordId) { return List.of(); }
    @Override void close();
}
