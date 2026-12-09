package com.luciadmcp.knowledge.ingest.javadoc;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.PictureFiles;
import com.luciadmcp.knowledge.domain.PictureTally;
import java.util.*;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JavadocPicturesTest {
    private static final String PAGE = "com/luciad/view/Layer.html";
    private static final String HTML = "<div class=\"block\"><p>Before <img src=\"doc-files/layers.png\" alt=\" Layer stack \"> after.</p>"
            + "<p><img src=\"doc-files/bullet.gif\" alt=\"\"></p>"
            + "<p><img src=\"doc-files/missing.png\" alt=\"gone\"></p>"
            + "<button class=\"copy snippet-copy\"><img src=\"../../../copy.svg\" alt=\"Copy\"></button></div>";
    private static final PictureFiles FILES = path -> switch (path) {
        case "com/luciad/view/doc-files/layers.png" -> Optional.of(new PictureFiles.File("a".repeat(64), "image/png", 640, 480));
        case "com/luciad/view/doc-files/bullet.gif" -> Optional.of(new PictureFiles.File("b".repeat(64), "image/gif", 16, 16));
        case "copy.svg" -> Optional.of(new PictureFiles.File("c".repeat(64), "image/svg+xml", 0, 0));
        default -> Optional.empty();
    };

    @Test void describedPictureCarriesItsDescriptionAfterTheAltText() {
        var owner = Jsoup.parse(HTML).selectFirst("div.block");
        var described = FILES.describedBy(Map.of("a".repeat(64), "Picture (architecture diagram): Layers stacked in a view."));
        var blocks = OwnedDocumentationExtractor.narrative(owner, PAGE, new ArrayList<>(), described, new PictureTally());
        var picture = blocks.stream().filter(b -> b.kind() == DocumentationPayload.BlockKind.PICTURE).findFirst().orElseThrow();
        assertEquals("Layer stack\nPicture (architecture diagram): Layers stacked in a view.", picture.text());
        assertEquals("Layer stack", picture.picture().orElseThrow().alt());
    }

    @Test void keptPictureIsABlockIconIsDroppedMissingFileIsAnIssue() {
        var owner = Jsoup.parse(HTML).selectFirst("div.block");
        var issues = new ArrayList<String>();
        var tally = new PictureTally();
        tally.found(owner.select("img").size());
        var blocks = OwnedDocumentationExtractor.narrative(owner, PAGE, issues, FILES, tally);

        var pictures = blocks.stream().filter(b -> b.kind() == DocumentationPayload.BlockKind.PICTURE).toList();
        assertEquals(1, pictures.size());
        var p = pictures.get(0).picture().orElseThrow();
        assertEquals("com/luciad/view/doc-files/layers.png", p.relativePath());
        assertEquals("Layer stack", p.alt());
        assertEquals("Layer stack", pictures.get(0).text());
        assertEquals(640, p.width());
        // Text around the picture stays, in source order.
        int at = blocks.indexOf(pictures.get(0));
        assertTrue(blocks.get(at - 1).text().contains("Before"));
        assertTrue(blocks.get(at + 1).text().contains("after."));
        // The copy button is still an unsupported rich element; its picture is outside the content.
        // A missing file keeps its HTML as evidence and marks the page partial.
        assertEquals(List.of(PAGE + ": PARTIAL_UNSUPPORTED: picture not found doc-files/missing.png at img"),
                issues.stream().filter(i -> i.contains("picture")).toList());
        assertTrue(blocks.stream().anyMatch(b -> b.label().equals("unsupported HTML") && b.text().contains("missing.png")));
        assertEquals(new PictureTally.Counts(4, 1, 1, 1, 1), tally.counts());
    }

    @Test void picturesInATableFollowItsEvidenceWithTheRowAsText() {
        var owner = Jsoup.parse("<div class=\"block\"><table><tr><th>Handle</th><th>Picture</th></tr>"
                + "<tr><td>Moves the point</td><td><img src=\"doc-files/layers.png\" alt=\"\"></td></tr>"
                + "<tr><td>Icon</td><td><img src=\"doc-files/bullet.gif\" alt=\"\"></td></tr></table></div>").selectFirst("div.block");
        var tally = new PictureTally();
        tally.found(owner.select("img").size());
        var blocks = OwnedDocumentationExtractor.narrative(owner, PAGE, new ArrayList<>(), FILES, tally);
        assertEquals(List.of("unsupported HTML", "picture"), blocks.stream().map(DocumentationPayload.Block::label).toList());
        assertEquals("Moves the point", blocks.get(1).text());
        assertEquals(new PictureTally.Counts(2, 1, 0, 1, 0), tally.counts());
    }

    @Test void withoutPictureFilesAPictureStaysAnUnsupportedElement() {
        var owner = Jsoup.parse(HTML).selectFirst("div.block");
        var issues = new ArrayList<String>();
        var blocks = OwnedDocumentationExtractor.narrative(owner, PAGE, issues);
        assertTrue(blocks.stream().noneMatch(b -> b.kind() == DocumentationPayload.BlockKind.PICTURE));
        assertTrue(issues.stream().anyMatch(i -> i.contains("rich element img")), issues.toString());
    }
}
