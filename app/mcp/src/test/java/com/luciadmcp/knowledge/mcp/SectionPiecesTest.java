package com.luciadmcp.knowledge.mcp;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.SourceLocator;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SectionPiecesTest {
    private static DocumentationPayload.Section section(SourceLocator locator, DocumentationPayload.Block... blocks) {
        return new DocumentationPayload.Section("s", "S", locator, List.of(blocks));
    }

    private static DocumentationPayload.Block code(String text) { return new DocumentationPayload.Block(DocumentationPayload.BlockKind.CODE, "source", text, List.of()); }

    private static DocumentationPayload.Block para(String text) { return new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, "summary", text, List.of()); }

    @Test void piecesJoinedWithLineBreaksHoldTheWholeText() {
        String text = "a\nb\n\nc\n";
        var loc = new SourceLocator(SourceLocator.Kind.SOURCE, "A.java", Optional.empty(), "", Optional.of(new SourceLocator.LineRange(10, 13)), Optional.empty());
        var pieces = new SectionPieces(section(loc, para("Summary."), code(text)));
        assertEquals(1 + 5, pieces.size());
        var first = pieces.piece(0, 3);
        assertEquals(List.of("Summary.", "a\nb"), first.blocks().stream().map(DocumentationPayload.Block::text).toList());
        var rest = pieces.from(3);
        assertEquals(List.of("\nc\n"), rest.blocks().stream().map(DocumentationPayload.Block::text).toList());
        assertEquals("a\nb" + "\n" + "\nc\n", first.blocks().get(1).text() + "\n" + rest.blocks().getFirst().text());
        assertEquals(new SourceLocator.LineRange(10, 11), first.locator().lines().orElseThrow(), "locator lines narrowed to the piece");
        assertEquals(new SourceLocator.LineRange(12, 13), rest.locator().lines().orElseThrow());
        assertSame(pieces.piece(0, pieces.size()).id(), pieces.piece(0, pieces.size()).id());
    }

    @Test void wholeSectionIsReturnedUnchangedAndALinkWithoutItsLabelGoesWithTheFirstPiece() {
        var loc = new SourceLocator(SourceLocator.Kind.SOURCE, "A.java", Optional.empty(), "");
        var linked = new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, "text", "x\ny", List.of(
                new DocumentationPayload.Link("l", "t", "1", loc)));
        var s = section(loc, linked);
        var pieces = new SectionPieces(s);
        assertEquals(2, pieces.size());
        assertSame(s, pieces.piece(0, 2));
        assertEquals(1, pieces.piece(0, 1).blocks().getFirst().links().size());
        assertEquals(0, pieces.piece(1, 2).blocks().getFirst().links().size());
    }

    @Test void aLongLineIsCutAfterCommasAndEachLinkGoesWithItsLabel() {
        var loc = new SourceLocator(SourceLocator.Kind.SOURCE, "A.html", Optional.empty(), "");
        var text = new StringBuilder();
        var links = new java.util.ArrayList<DocumentationPayload.Link>();
        for (int i = 0; i < 3000; i++) {
            text.append(i == 0 ? "" : ", ").append("Type").append(i);
            if (i % 100 == 0) links.add(new DocumentationPayload.Link("Type" + i, "t" + i, "1", loc));
        }
        var s = section(loc, new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, "implementing", text.toString(), links));
        var pieces = new SectionPieces(s);
        assertTrue(pieces.size() > 10);
        var joined = new StringBuilder();
        var seen = new java.util.ArrayList<DocumentationPayload.Link>();
        for (int i = 0; i < pieces.size(); i++) {
            var block = pieces.piece(i, i + 1).blocks().getFirst();
            assertTrue(block.text().length() <= SectionPieces.FRAGMENT);
            joined.append(block.text());
            for (var link : block.links()) assertTrue(block.text().contains(link.label()), "link with its label");
            seen.addAll(block.links());
        }
        assertEquals(text.toString(), joined.toString());
        assertEquals(links, seen);
        assertEquals(text.toString(), pieces.from(0).blocks().getFirst().text());
    }
}
