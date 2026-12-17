package com.luciadmcp.knowledge.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Parent text for subclass docs that only name their parent (Work Item 5.9, part C). */
class ParentTextTest {
    private static final KnowledgeRecord.Governance GOV = new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED, "o", "p", "e");
    private static final KnowledgeRecord.Applicability APP = new KnowledgeRecord.Applicability("LuciadLightspeed", List.of("2024.0"), List.of());

    private static KnowledgeRecord record(String id, String owner, String member, String kind) {
        return new KnowledgeRecord(id, "2024.0", KnowledgeRecord.RecordType.API, KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT,
                Optional.of(new SymbolCoordinate("LuciadLightspeed", "2024.0", "java", "p", owner, member, List.of(), kind)),
                new SourceLocator(SourceLocator.Kind.SOURCE, owner.replace('.', '/') + ".html", Optional.empty(), ""), GOV, APP);
    }
    private static DocumentationPayload.Section described(String text) {
        return new DocumentationPayload.Section("api", "API", new SourceLocator(SourceLocator.Kind.SOURCE, "p", Optional.empty(), ""),
                List.of(new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, "description", text, List.of())));
    }
    private static ParentText.Parent parent(String name, String sentence) { return new ParentText.Parent(name, Optional.ofNullable(sentence)); }
    private static final KnowledgeRecord TYPE = record("t", "p.Sub", "", "TYPE");

    @Test void aNamedSupertypeAddsItsFirstSentence() {
        assertEquals(Optional.of("Controls how objects are created on a map."), ParentText.of(TYPE,
                Optional.of("Extension of CreateModel which has a currentLayer property."), List.of(parent("CreateModel", "Controls how objects are created on a map."))));
    }

    @Test void twoNamedSupertypesAreUsedInEdgeOrder() {
        assertEquals(Optional.of("First parent. Second parent."), ParentText.of(TYPE, Optional.of("Combines B and A."),
                List.of(parent("A", "First parent."), parent("B", "Second parent."))));
    }

    @Test void noNamedSupertypeAddsNothing() {
        assertEquals(Optional.empty(), ParentText.of(TYPE, Optional.of("Draws a thing."), List.of(parent("Base", "Base sentence."))));
    }

    @Test void aNameInsideALongerWordOrWithOtherCaseDoesNotCount() {
        assertEquals(Optional.empty(), ParentText.of(TYPE, Optional.of("Extension of ALspBaseModel and BaseX and base."), List.of(parent("Base", "Base sentence."))));
        assertEquals(Optional.of("Base sentence."), ParentText.of(TYPE, Optional.of("Extension of Base."), List.of(parent("Base", "Base sentence."))));
        assertEquals(Optional.of("Base sentence."), ParentText.of(TYPE, Optional.of("Extension of Outer.Base<T>."), List.of(parent("Base", "Base sentence."))));
    }

    @Test void aSupertypeWithoutASentenceIsSkipped() {
        assertEquals(Optional.of("B."), ParentText.of(TYPE, Optional.of("A and B."), List.of(parent("A", null), parent("B", "B."))));
    }

    @Test void membersAndOtherRecordsGetNothing() {
        assertEquals(Optional.empty(), ParentText.of(record("m", "p.Sub", "draw", "METHOD"), Optional.of("Draws Base."), List.of(parent("Base", "B."))));
        assertEquals(Optional.empty(), ParentText.of(TYPE, Optional.empty(), List.of(parent("Base", "B."))));
    }

    /** A documentation source with fixed supertype edges. */
    private static final class Docs implements DocumentationSource {
        final Map<String, KnowledgeRecord> records = new HashMap<>();
        final Map<String, DocumentationPayload.Section> first = new HashMap<>();
        final Map<String, List<String>> supers = new HashMap<>();
        void add(KnowledgeRecord r, String description) { records.put(r.id(), r); first.put(r.id(), described(description)); }
        public SymbolSourceBinding binding() { throw new UnsupportedOperationException(); }
        public String runtimeFingerprint() { return ""; }
        public List<String> documentationIdsAfter(String afterId, int limit) { return List.of(); }
        public Optional<KnowledgeRecord> knowledgeRecord(String id) { return Optional.ofNullable(records.get(id)); }
        public List<DocumentationPayload.Section> sections(String id, int offset, int limit) { return offset == 0 && first.containsKey(id) ? List.of(first.get(id)) : List.of(); }
        @Override public List<String> directSupertypeIds(String id) { return supers.getOrDefault(id, List.of()); }
        public void close() { }
    }

    @Test void supertypesCoverResolvedSdkTypesOnlyAndOneLevel() {
        var docs = new Docs();
        var sub = record("sub", "p.Sub", "", "TYPE");
        docs.add(sub, "Extension of Base which adds a layer.");
        docs.add(record("base", "p.Base", "", "TYPE"), "Controls how objects are created. Other text.");
        docs.add(record("grand", "p.Grand", "", "TYPE"), "Grandparent text.");
        docs.add(record("jdk", "java.util.EventObject", "", "TYPE"), "An event.");
        docs.add(record("member", "p.Base", "draw", "METHOD"), "Draws.");
        docs.supers.put("sub", List.of("base", "jdk", "missing", "member"));
        docs.supers.put("base", List.of("grand"));
        var source = ParentText.from(docs);
        var parents = source.parents(sub);
        assertEquals(List.of(parent("Base", "Controls how objects are created.")), parents);
        assertEquals(Optional.of("Controls how objects are created."), ParentText.of(sub, docs.first.get("sub"), source));
        // The parent's own parent is not followed: Base's sentence does not name Grand, and Sub's names only Base.
        assertEquals(List.of(parent("Grand", "Grandparent text.")), source.parents(docs.records.get("base")));
        assertEquals(Optional.empty(), ParentText.of(docs.records.get("base"), docs.first.get("base"), source));
        // java.* types are never used, even when the type's sentence names them.
        docs.add(record("sub2", "p.Sub2", "", "TYPE"), "An EventObject that carries Base.");
        docs.supers.put("sub2", List.of("jdk"));
        assertEquals(Optional.empty(), ParentText.of(docs.records.get("sub2"), docs.first.get("sub2"), source));
    }

    @Test void aLongParentSentenceIsCutByThePartARule() {
        var docs = new Docs();
        var sub = record("sub", "p.Sub", "", "TYPE");
        docs.add(sub, "Extension of Base.");
        docs.add(record("base", "p.Base", "", "TYPE"), ("word ".repeat(100)).strip() + ".");
        docs.supers.put("sub", List.of("base"));
        var added = ParentText.of(sub, docs.first.get("sub"), ParentText.from(docs)).orElseThrow();
        assertTrue(added.length() <= RecordSummary.MAX_LENGTH, "" + added.length());
        assertTrue(added.endsWith("…"));
    }
}
