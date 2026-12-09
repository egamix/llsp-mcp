package com.luciadmcp.knowledge.ingest.guides;

import com.luciadmcp.knowledge.domain.PictureFiles;
import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Story 3.13: article pictures and sample thumbnails become picture blocks; logos, icons and missing files are counted. */
class GuidePicturesTest {
    private static final String SDK = "2024.0";
    private static final String HASH = "a".repeat(64), THUMB = "b".repeat(64);
    private static final PictureFiles FILES = path -> Optional.ofNullable(Map.of(
            "articles/x/images/map.png", new PictureFiles.File(HASH, "image/png", 800, 600),
            "articles/x/images/inline.png", new PictureFiles.File(HASH, "image/png", 300, 200),
            "articles/x/images/add.png", new PictureFiles.File(HASH, "image/png", 16, 16),
            "articles/img/logo.png", new PictureFiles.File(HASH, "image/png", 120, 40),
            "docs/img/thumbs/samples.lightspeed.labels.png", new PictureFiles.File(THUMB, "image/png", 330, 200),
            "docs/img/thumbs/samples.gxy.other.png", new PictureFiles.File(THUMB, "image/png", 330, 200)).get(path));

    static final String ARTICLE = """
            <html><body>
            <div class="navbar"><img src="../img/logo.png" alt="Hexagon"></div>
            <div id="content">
              <div class="sect1"><h2 id="_labels">Labels</h2><div class="sectionbody">
                <div class="paragraph"><p>Click <span class="image"><img src="images/add.png" alt="add layer icon"></span> to add a layer.</p></div>
                <div class="imageblock"><div class="content"><img src="images/map.png" alt="map"></div><div class="title">Figure 1. Labels on the map</div></div>
                <div class="paragraph"><p>Inline result <span class="image"><img src="./images/inline.png?v=2" alt="inline result"></span>.</p></div>
                <div class="imageblock"><div class="content"><img src="images/gone.png" alt="gone"></div><div class="title">Figure 2. Missing</div></div>
                <div class="imageblock"><div class="content"><img src="https://example.com/x.png" alt="remote"></div></div>
              </div></div>
            </div></body></html>
            """;

    @Test void articlePicturesAreBlocksWhereTheyAppearAndTheRestIsCounted() {
        var result = new GuideExtractor().extract(SDK, "articles/x/labels.html", ARTICLE.getBytes(StandardCharsets.UTF_8), FILES);
        assertEquals(List.of(), result.failures());
        var blocks = result.sections().getFirst().payload().sections().getFirst().blocks();
        var kinds = blocks.stream().map(b -> b.kind() + ":" + b.text()).toList();
        assertEquals(List.of("PARAGRAPH:Click to add a layer.", "PICTURE:Figure 1. Labels on the map", "PARAGRAPH:Inline result .",
                "PICTURE:inline result", "PARAGRAPH:Figure 2. Missing"), kinds);
        var map = blocks.get(1).picture().orElseThrow();
        assertEquals(new DocumentationPayload.Picture("articles/x/images/map.png", HASH, "image/png", 800, 600, "map"), map);
        assertEquals("articles/x/images/inline.png", blocks.get(3).picture().orElseThrow().relativePath());
        assertEquals(new GuideSection.PictureCounts(6, 1, 1, 2), result.pictures());
        assertEquals(2, result.picturesStored());
        assertTrue(result.warnings().contains("articles/x/labels.html: picture not found: images/gone.png"), result.warnings().toString());
    }

    @Test void withoutPictureFilesTheArticleIsExtractedAsBefore() {
        var result = new GuideExtractor().extract(SDK, "articles/x/labels.html", ARTICLE.getBytes(StandardCharsets.UTF_8));
        var blocks = result.sections().getFirst().payload().sections().getFirst().blocks();
        assertTrue(blocks.stream().noneMatch(b -> b.kind() == DocumentationPayload.BlockKind.PICTURE));
        assertTrue(blocks.stream().anyMatch(b -> b.label().equals("caption") && b.text().equals("Figure 1. Labels on the map")));
        assertEquals(GuideSection.PictureCounts.NONE, result.pictures());
        assertTrue(result.warnings().isEmpty());
    }

    @Test void picturesInAnOversizedSectionFollowItsSplitParts() {
        String filler = "<div class=\"paragraph\"><p>" + "word ".repeat(120_000) + "</p></div>";
        String html = """
                <html><body><div id="content"><div class="sect1"><h2 id="_big">Big</h2><div class="sectionbody">
                <div class="paragraph"><p>Intro</p></div>
                <div class="sect2"><h3 id="_a">A</h3>%s</div>
                <div class="sect2"><h3 id="_b">B</h3><div class="imageblock"><div class="content"><img src="images/map.png" alt="map"></div></div>%s</div>
                </div></div></div></body></html>
                """.formatted(filler, filler);
        var result = new GuideExtractor().extract(SDK, "articles/x/big.html", html.getBytes(StandardCharsets.UTF_8), FILES);
        assertEquals(List.of(), result.failures());
        assertEquals(1, result.picturesStored());
        var b = result.sections().stream().filter(s -> s.record().locator().anchor().equals(Optional.of("_b"))).findFirst().orElseThrow();
        assertTrue(b.payload().sections().getFirst().blocks().stream().anyMatch(x -> x.picture().isPresent()));
    }

    static final String SAMPLES = """
            <html><body><img src="img/logo.png" alt="Hexagon">
            <div class="panel-body"><p><img class="card-img-top" src="img/thumbs/samples.lightspeed.labels-highlighted.png" alt="Preview"></p></div>
            <div class="media"><div class="media-left"><img src="img/thumbs/samples.lightspeed.labels.png" width="128" height="128" alt="Preview"></div>
              <div class="media-body"><h4 class="media-heading">Labels&nbsp;<small>samples.lightspeed.labels.Main</small></h4><p>Shows labels.</p></div></div>
            <div class="media"><div class="media-left"><img src="img/thumbs/samples.gxy.other.png" alt="Preview"></div>
              <div class="media-body"><h4 class="media-heading">Wrong&nbsp;<small>samples.lightspeed.wrong.Main</small></h4><p>Mismatch.</p></div></div>
            <div class="media"><div class="media-left"><div>(no preview)</div></div>
              <div class="media-body"><h4 class="media-heading">None&nbsp;<small>samples.encoder.none.Main</small></h4><p>No picture.</p></div></div>
            </body></html>
            """;

    @Test void sampleCardsKeepTheirThumbnailAndCheckItsName() {
        var result = new GuideExtractor().extract(SDK, GuideExtractor.SAMPLE_PAGE_PATH, SAMPLES.getBytes(StandardCharsets.UTF_8), FILES);
        assertEquals(List.of(), result.failures());
        assertEquals(3, result.sections().size());
        var labels = result.sections().getFirst().payload().sections().getFirst().blocks();
        var picture = labels.stream().filter(b -> b.picture().isPresent()).findFirst().orElseThrow();
        assertEquals("docs/img/thumbs/samples.lightspeed.labels.png", picture.picture().orElseThrow().relativePath());
        assertEquals("launcher", labels.getLast().label());
        assertEquals(2, result.picturesStored());
        assertEquals(new GuideSection.PictureCounts(4, 2, 0, 0), result.pictures());
        assertEquals(List.of("docs/samples.html: thumbnail img/thumbs/samples.gxy.other.png does not name sample samples.lightspeed.wrong.Main"),
                result.warnings());
    }

    static final String DECK = """
            ---
            source: "Deck (with notes).pdf"
            sourceSha256: "%s"
            sourceKind: "pdf"
            converter: "docling 2"
            worker: "convert.py@sha256:0123456789abcdef"
            models:
              - "m@sha256:0123456789abcdef"
            ---

            <!-- page: 1 -->

            ## Install

            - Run samples

            ![Start \\[page\\]](<Deck (with notes).pictures/page-0001-1.png>)

            Below the screenshot

            <!-- page: 2 -->

            ![](<Deck (with notes).pictures/page-0002-1.png>)

            ![](<Deck (with notes).pictures/page-0002-2.png>)

            ![](<Deck (with notes).pictures/page-0002-3.png>)
            """.formatted("c".repeat(64));

    /** Story 9.4: picture lines of a converted deck become picture blocks in their section, with their page. */
    @Test void convertedDeckPictureLinesArePictureBlocks() {
        PictureFiles files = path -> Optional.ofNullable(Map.of(
                "decks/Deck (with notes).pictures/page-0001-1.png", new PictureFiles.File(HASH, "image/png", 1463, 686),
                "decks/Deck (with notes).pictures/page-0002-1.png", new PictureFiles.File(THUMB, "image/png", 400, 300),
                "decks/Deck (with notes).pictures/page-0002-2.png", new PictureFiles.File(THUMB, "image/png", 40, 30)).get(path));
        var result = new GuideExtractor().extract(SDK, "decks/Deck (with notes).md", DECK.getBytes(StandardCharsets.UTF_8), files);
        assertEquals(List.of(), result.failures());
        var blocks = result.sections().getFirst().payload().sections().getFirst().blocks();
        assertEquals(List.of("PARAGRAPH:1-2", "LIST:", "PICTURE:Start [page]", "PARAGRAPH:Below the screenshot", "PICTURE:"),
                blocks.stream().map(b -> b.kind() + ":" + b.text()).toList());
        assertEquals("decks/Deck (with notes).pictures/page-0001-1.png", blocks.get(2).picture().orElseThrow().relativePath());
        assertEquals(new GuideSection.PictureCounts(4, 0, 1, 1), result.pictures());
        assertEquals(List.of("decks/Deck (with notes).md: picture not found: Deck (with notes).pictures/page-0002-3.png"), result.warnings());

        var plain = new GuideExtractor().extract(SDK, "decks/Deck (with notes).md", DECK.getBytes(StandardCharsets.UTF_8));
        assertEquals(List.of("PARAGRAPH:1", "LIST:", "PARAGRAPH:Below the screenshot"),
                plain.sections().getFirst().payload().sections().getFirst().blocks().stream().map(b -> b.kind() + ":" + b.text()).toList());
    }

    /** A written description follows the caption in the picture block, in articles and converted decks alike. */
    @Test void describedPicturesCarryTheirDescriptionAfterTheCaption() {
        var described = FILES.describedBy(Map.of(HASH, "Picture (map): Labels placed on a map."));
        var article = new GuideExtractor().extract(SDK, "articles/x/labels.html", ARTICLE.getBytes(StandardCharsets.UTF_8), described);
        var texts = article.sections().getFirst().payload().sections().getFirst().blocks().stream()
                .filter(b -> b.picture().isPresent()).map(DocumentationPayload.Block::text).toList();
        assertEquals(List.of("Figure 1. Labels on the map\nPicture (map): Labels placed on a map.",
                "inline result\nPicture (map): Labels placed on a map."), texts);

        PictureFiles deckFiles = path -> Optional.ofNullable(Map.of(
                "decks/Deck (with notes).pictures/page-0001-1.png", new PictureFiles.File(HASH, "image/png", 1463, 686),
                "decks/Deck (with notes).pictures/page-0002-1.png", new PictureFiles.File(THUMB, "image/png", 400, 300)).get(path));
        var deck = new GuideExtractor().extract(SDK, "decks/Deck (with notes).md", DECK.getBytes(StandardCharsets.UTF_8),
                deckFiles.describedBy(Map.of(HASH, "Picture (UI screenshot): The start screen.", THUMB, "Picture: A chart.")));
        assertEquals(List.of("Start [page]\nPicture (UI screenshot): The start screen.", "Picture: A chart."),
                deck.sections().getFirst().payload().sections().getFirst().blocks().stream()
                        .filter(b -> b.picture().isPresent()).map(DocumentationPayload.Block::text).toList());
    }

    @Test void picturePathsStayUnderTheRoot() {
        assertEquals(Optional.of("a/b/c.png"), Pictures.path("a/b", "c.png"));
        assertEquals(Optional.of("a/c.png"), Pictures.path("a/b", "../c.png#frag"));
        assertEquals(Optional.of("a/b/my pic.png"), Pictures.path("a/b", "my%20pic.png"));
        assertEquals(Optional.empty(), Pictures.path("a", "../../c.png"));
        assertEquals(Optional.empty(), Pictures.path("a", "/c.png"));
        assertEquals(Optional.empty(), Pictures.path("a", "//host/c.png"));
        assertEquals(Optional.empty(), Pictures.path("a", "data:image/png;base64,AAAA"));
        assertEquals(Optional.empty(), Pictures.path("a", ""));
    }
}
