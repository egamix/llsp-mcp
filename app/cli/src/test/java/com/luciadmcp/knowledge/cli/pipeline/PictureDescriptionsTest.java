package com.luciadmcp.knowledge.cli.pipeline;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Written picture descriptions are read by file hash and become the text added to picture blocks. */
class PictureDescriptionsTest {
    private static final String A = "a".repeat(64), B = "b".repeat(64);

    @Test void readsEveryBatchFileByHash(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("batch-01.jsonl"), """
                {"sha256": "%s", "kind": "UML class diagram", "summary": "Selection types.", "description": "Boxes for ILcdSelection.", "names": ["ILcdSelection"], "searchTerms": ["selection", "listener"], "unreadable": false}

                """.formatted(A));
        Files.writeString(dir.resolve("batch-02.jsonl"), """
                {"sha256": "%s", "summary": "A map.", "description": ""}
                {"sha256": "%s", "kind": "UML class diagram", "summary": "Selection types.", "description": "Boxes for ILcdSelection.", "searchTerms": ["selection", "listener"]}
                """.formatted(B, A));
        Files.writeString(dir.resolve("notes.txt"), "not read");
        assertEquals(Map.of(
                A, "Picture (UML class diagram): Selection types. Boxes for ILcdSelection. Search terms: selection, listener.",
                B, "Picture: A map."), PictureDescriptions.load(dir));
    }

    @Test void refusesBadHashesEmptyTextAndConflictingDescriptions(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("b.jsonl"), "{\"sha256\": \"ABC\", \"summary\": \"x\"}\n");
        var bad = assertThrows(IllegalArgumentException.class, () -> PictureDescriptions.load(dir));
        assertTrue(bad.getMessage().startsWith("PICTURE_DESCRIPTIONS_INVALID: b.jsonl:1"), bad.getMessage());

        Files.writeString(dir.resolve("b.jsonl"), "{\"sha256\": \"" + A + "\", \"kind\": \"chart\"}\n");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> PictureDescriptions.load(dir)).getMessage().contains("no summary"));

        Files.writeString(dir.resolve("b.jsonl"), "{\"sha256\": \"" + A + "\", \"summary\": \"x\"}\n{\"sha256\": \"" + A + "\", \"summary\": \"y\"}\n");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> PictureDescriptions.load(dir)).getMessage().contains("b.jsonl:2"));
    }
}
