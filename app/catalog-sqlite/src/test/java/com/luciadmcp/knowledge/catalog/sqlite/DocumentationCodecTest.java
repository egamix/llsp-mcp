package com.luciadmcp.knowledge.catalog.sqlite;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.SourceLocator;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DocumentationCodecTest {
    private static final SourceLocator LOCATOR = new SourceLocator(SourceLocator.Kind.SOURCE, "articles/x.html", Optional.of("_a"), "");

    @Test void pictureBlocksRoundTrip() {
        var picture = new DocumentationPayload.Picture("articles/images/map.png", "c".repeat(64), "image/png", 800, 600, "map");
        var section = new DocumentationPayload.Section("guide", "Labels", LOCATOR, List.of(
                new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, "text", "before", List.of()),
                DocumentationPayload.Block.picture("picture", "Figure 1. Map", picture)));
        var decoded = DocumentationCodec.section(DocumentationCodec.section(section));
        assertEquals(section, decoded);
        assertEquals(Optional.of(picture), decoded.blocks().get(1).picture());
    }

    @Test void blocksWithoutPicturesKeepTheirEncoding() {
        var block = new DocumentationPayload.Block(DocumentationPayload.BlockKind.NOTE, "note", "n", List.of());
        var fields = DocumentationPayload.canonicalFields(List.of(new DocumentationPayload.Section("s", "S", LOCATOR, List.of(block))));
        assertTrue(fields.contains("absent"));
        assertFalse(fields.contains("picture"));
    }

    @Test void pictureFieldsAreChecked() {
        assertThrows(IllegalArgumentException.class, () -> new DocumentationPayload.Picture("../x.png", "c".repeat(64), "image/png", 1, 1, ""));
        assertThrows(IllegalArgumentException.class, () -> new DocumentationPayload.Picture("x.png", "nothex", "image/png", 1, 1, ""));
        assertThrows(IllegalArgumentException.class, () -> new DocumentationPayload.Block(DocumentationPayload.BlockKind.PICTURE, "p", "", List.of()));
    }
}
