package com.luciadmcp.knowledge.embeddings.onnx;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.domain.DocumentationPayload.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EmbeddingTextTest {
    private final EmbeddingText text = new EmbeddingText();
    private final SourceLocator source = new SourceLocator(SourceLocator.Kind.SOURCE, "com/example/Widget.html", Optional.empty(), "");

    private KnowledgeRecord record(KnowledgeRecord.RecordType type, SymbolCoordinate symbol) {
        return new KnowledgeRecord("r", "1", type, KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT, Optional.ofNullable(symbol), source,
                new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED, "o", "p", "e"),
                new KnowledgeRecord.Applicability("LuciadLightspeed", List.of("1"), List.of()));
    }
    private KnowledgeRecord method() {
        return record(KnowledgeRecord.RecordType.API, new SymbolCoordinate("LuciadLightspeed", "1", "java", "com.example",
                "com.example.Widget", "draw", List.of("java.lang.String", "int"), "METHOD"));
    }
    private Section section(String title, Block... blocks) { return new Section("documentation", title, source, List.of(blocks)); }
    private static Block block(BlockKind kind, String label, String text) { return new Block(kind, label, text, List.of()); }

    @Test void apiTitleComesFromTheSymbolAndMeaningfulLabelsAreKept() {
        var prepared = text.prepare(method(), List.of(section("API documentation",
                block(BlockKind.CODE, "signature", "void draw(String aName, int aSize)"),
                block(BlockKind.PARAGRAPH, "description", "Draws a widget."),
                block(BlockKind.PARAGRAPH, "parameter aName", "the name"),
                block(BlockKind.LIST, "see also", "Other#draw"))));
        var passage = prepared.passages().getFirst();
        assertEquals(1, prepared.passages().size());
        assertEquals("title: Widget.draw(String, int) | text: void draw(String aName, int aSize)\nDraws a widget.\nparameter aName: the name", passage.input());
        assertEquals("description", passage.label());
        assertEquals("Draws a widget.", passage.excerpt());
    }

    @Test void recordsWithNothingToEmbedAreSkippedWithTheirReason() {
        var signature = block(BlockKind.CODE, "signature", "void draw()");
        assertEquals(EmbeddingPassage.Skip.SIGNATURE_ONLY, text.prepare(method(), List.of(section("t", signature, block(BlockKind.LIST, "overrides", "x")))).skipped());
        assertEquals(EmbeddingPassage.Skip.NAVIGATION, text.prepare(method(), List.of(section("t", block(BlockKind.LIST, "all known implementing classes", "x")))).skipped());
        assertEquals(EmbeddingPassage.Skip.EMPTY, text.prepare(method(), List.of(section("t", block(BlockKind.PARAGRAPH, "description", " ")))).skipped());
    }

    @Test void longTextIsSplitWithoutLosingAnyOfIt() {
        var body = new StringBuilder();
        for (int i = 0; i < 400; i++) body.append("Sentence number ").append(i).append(" explains labels. ").append(i % 9 == 0 ? "\n\n" : "");
        var prepared = text.prepare(record(KnowledgeRecord.RecordType.GUIDE, null), List.of(section("Labeling > Basics", block(BlockKind.PARAGRAPH, "text", body.toString()))));
        assertTrue(prepared.passages().size() > 5);
        var joined = new StringBuilder();
        for (var passage : prepared.passages()) {
            assertTrue(passage.input().startsWith("title: Labeling > Basics | text: "));
            String part = passage.input().substring("title: Labeling > Basics | text: ".length());
            assertTrue(part.length() <= EmbeddingText.PASSAGE_CHARS);
            assertTrue(body.indexOf(passage.excerpt()) >= 0 && passage.excerpt().length() <= 512);
            joined.append(part);
        }
        assertEquals(body.toString().stripTrailing(), joined.toString().stripTrailing());
    }

    @Test void neverSplitsACharacterInHalf() {
        String emoji = "\uD83D\uDE00".repeat(3001);
        var prepared = text.prepare(record(KnowledgeRecord.RecordType.GUIDE, null), List.of(section("t", block(BlockKind.CODE, "code java", "x" + emoji))));
        for (var passage : prepared.passages()) for (String value : List.of(passage.input(), passage.excerpt()))
            assertEquals(value, new String(value.getBytes(java.nio.charset.StandardCharsets.UTF_8), java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test void explanationCitationSectionsAreNotEmbedded() {
        var prepared = text.prepare(record(KnowledgeRecord.RecordType.EXPLANATION, null), List.of(
                new Section("explanation", "Topic", source, List.of(block(BlockKind.PARAGRAPH, "explanation", "Why."))),
                new Section("citation-1", "source excerpt", source, List.of(block(BlockKind.PARAGRAPH, "text", "Raw source.")))));
        assertEquals(List.of("title: Topic | text: Why."), prepared.passages().stream().map(EmbeddingPassage::input).toList());
    }

    private KnowledgeRecord type() {
        return record(KnowledgeRecord.RecordType.API, new SymbolCoordinate("LuciadLightspeed", "1", "java", "com.example",
                "com.example.Widget", "", List.of(), "TYPE"));
    }

    @Test void parentTextIsAppendedToTheDescriptionPassageAndChangesItsHash() {
        var sections = List.of(section("API documentation", block(BlockKind.CODE, "signature", "public class Widget"),
                block(BlockKind.PARAGRAPH, "description", "Extension of Base which has a layer.")));
        var plain = text.prepare(type(), sections).passages().getFirst();
        var withParent = new EmbeddingText(r -> List.of(new ParentText.Parent("Base", Optional.of("Controls how objects are created."))))
                .prepare(type(), sections).passages().getFirst();
        assertEquals(plain.input() + "\nControls how objects are created.", withParent.input());
        assertEquals(plain.excerpt(), withParent.excerpt(), "the excerpt stays the type's own text");
        assertEquals(plain.label(), withParent.label());
        assertNotEquals(plain.input(), withParent.input());
        // A type that does not name its parent, a member, and a type without description passage are unchanged.
        var other = List.of(section("API documentation", block(BlockKind.PARAGRAPH, "description", "Draws a widget.")));
        assertEquals(text.prepare(type(), other), new EmbeddingText(r -> List.of(new ParentText.Parent("Base", Optional.of("X.")))).prepare(type(), other));
        var signatureOnly = List.of(section("t", block(BlockKind.CODE, "signature", "public class Widget extends Base")));
        assertEquals(EmbeddingPassage.Skip.SIGNATURE_ONLY, new EmbeddingText(r -> List.of(new ParentText.Parent("Base", Optional.of("X.")))).prepare(type(), signatureOnly).skipped());
        assertEquals(text.prepare(method(), sections), new EmbeddingText(r -> List.of(new ParentText.Parent("Base", Optional.of("X.")))).prepare(method(), sections));
    }
}
