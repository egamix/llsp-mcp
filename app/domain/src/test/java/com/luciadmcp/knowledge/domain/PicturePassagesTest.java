package com.luciadmcp.knowledge.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Picture passages cite text that is in the picture block, so the search citation check accepts them. */
class PicturePassagesTest {
    private static final SourceLocator PAGE = new SourceLocator(SourceLocator.Kind.SOURCE, "articles/a.html", Optional.empty(), "");
    private static final KnowledgeRecord GUIDE = new KnowledgeRecord("g", "2024.0", KnowledgeRecord.RecordType.GUIDE,
            KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT, Optional.empty(), PAGE,
            new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED, "owner", "provenance", "evidence"),
            new KnowledgeRecord.Applicability("LuciadLightspeed", List.of("2024.0"), List.of()));

    private static DocumentationPayload.Block picture(String text, char hash) {
        return DocumentationPayload.Block.picture(PictureRule.LABEL, text,
                new DocumentationPayload.Picture("articles/img/" + hash + ".png", String.valueOf(hash).repeat(64), "image/png", 400, 300, ""));
    }

    @Test void longTextIsCutVerbatimAndEmptyBlocksGetNoPassage() {
        String long_ = "Figure 1. Map\nPicture (rendered map or 3D view): " + "roads and labels ".repeat(60);
        var blocks = List.of(picture(long_, 'a'), picture("", 'b'), picture("  Short caption ", 'c'));
        var passages = PicturePassages.of(GUIDE, List.of(new DocumentationPayload.Section("s", "S", PAGE, blocks)));

        assertEquals(List.of("a".repeat(64), "c".repeat(64)), passages.stream().map(p -> p.picture().sha256()).toList());
        var first = passages.get(0).passage().excerpt();
        assertEquals(512, first.length());
        assertTrue(DocumentationText.block(blocks.get(0)).contains(first), "the excerpt is text of the block");
        assertEquals("Short caption", passages.get(1).passage().excerpt());
    }

    @Test void cutNeverSplitsASurrogatePair() {
        String text = "x".repeat(511) + "🗺" + "y";
        assertEquals("x".repeat(511), PicturePassages.excerpt(text));
    }
}
