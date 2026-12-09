package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.ingest.guides.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class GuideContextPreparationTest {
    @TempDir Path temp;

    /** A guide over the read limit is listed as an issue and left out; the other guides are kept. */
    @Test void oversizedGuideIsListedAndLeftOut() throws Exception {
        Path input = Files.createDirectory(temp.resolve("input"));
        Files.writeString(input.resolve(GuideAllowlist.FILE), "*.html\n");
        Files.writeString(input.resolve("small.html"), "<html><body><h1>Small</h1><p>Kept.</p></body></html>");
        Files.writeString(input.resolve("big.html"), "<html><body><h1>Big</h1><p>" + "x".repeat(PreparationContext.MAX_READ_BYTES) + "</p></body></html>");
        var store = new GuideContextPreparationService().prepare(input, "1", temp.resolve("contexts"));
        assertEquals(List.of("small.html"), store.context().units().stream().map(PreparationContext.Unit::path).toList());
        assertTrue(store.context().issues().stream().anyMatch(i -> i.startsWith("GUIDE_SOURCE_LIMIT: big.html")));
    }

    @Test void sampleCitationsUseTheMatchedCardRangeWithoutAnAnchor() throws Exception {
        Path input = Files.createDirectory(temp.resolve("input"));
        Files.createDirectory(input.resolve("docs"));
        Files.writeString(input.resolve(GuideAllowlist.FILE), GuideExtractor.SAMPLE_PAGE_PATH + "\n");
        Files.writeString(input.resolve(GuideExtractor.SAMPLE_PAGE_PATH), """
                <div class="media"><div class="media-body">
                <h4 class="media-heading">GeoJSON <small>samples.geojson.Main</small></h4>
                <p>Write GeoJSON.</p>
                </div></div>
                <div class="media"><div class="media-body">
                <h4 class="media-heading">Thematic mapping <small>samples.thematic.Main</small></h4>
                <p>Apply population colors.</p>
                </div></div>
                """);
        var store = new GuideContextPreparationService().prepare(input, "1", temp.resolve("contexts"));
        var unit = store.context().units().getFirst();
        var first = new PreparationContext.Evidence(unit.id(), unit.sourceHash(), 2, 4, unit.descriptor());
        var second = new PreparationContext.Evidence(unit.id(), unit.sourceHash(), 6, 8, unit.descriptor());
        var acrossCards = new PreparationContext.Evidence(unit.id(), unit.sourceHash(), 4, 6, unit.descriptor());
        var guides = new GroundingCheckService.GuideIndex(store);
        assertEquals("GeoJSON", GroundingCheckService.describe(unit, first, true, guides).section());
        assertEquals("Thematic mapping", GroundingCheckService.describe(unit, second, true, guides).section());
        assertNull(GroundingCheckService.describe(unit, acrossCards, true, guides).section());
        assertEquals("GeoJSON", GroundingCheckService.describe(unit, second, true,
                new GroundingCheckService.GuideIndex(store, true)).section());
    }

    @Test void retainedMarkdownReopensWithoutOriginalsAndRejectsMissingOrAlteredEvidence() throws Exception {
        Path input=Files.createDirectory(temp.resolve("input"));
        Files.writeString(input.resolve(GuideAllowlist.FILE),"*.md\n");
        String markdown="---\nsource: \"slides.pptx\"\nsourceKind: \"slide-deck\"\nsourceSha256: \""+"a".repeat(64)+"\"\nconverter: \"docling 2\"\nworker: \"worker/1\"\nmodels:\n  - \"heron\"\n---\n<!-- slide: 2 -->\n## Layers\nSlide guidance.\n<!-- notes -->\nInformal insight.\n<!-- /notes -->\n";
        // Frozen CRLF artifacts must retain their original source hash after context selection.
        byte[] bytes=markdown.replace("\n","\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(input.resolve("slides.md"),bytes);
        var service=new GuideContextPreparationService();
        var first=service.prepare(input,"1",temp.resolve("contexts"));
        var second=service.prepare(input,"1",temp.resolve("contexts"));
        assertEquals(first.context(),second.context());assertEquals("context/1",first.context().version());
        var unit=first.context().units().getFirst();assertEquals(PreparationContext.Kind.GUIDE,unit.kind());
        Files.delete(input.resolve("slides.md"));Files.delete(input.resolve(GuideAllowlist.FILE));Files.delete(input);
        var reopened=ContextSnapshotStore.open(first.directory());
        var sections=new GuideContextExtractor().sections(reopened,unit.id(),PreparationContext.MAX_READ_BYTES);
        assertTrue(sections.failures().isEmpty());var section=sections.sections().getFirst();
        assertEquals(ContentHashes.sourceHash(bytes),section.payload().sourceHash());
        assertEquals("slides.pptx",section.record().locator().original().orElseThrow().relativePath());
        assertEquals(new SourceLocator.LineRange(2,2),section.record().locator().original().orElseThrow().range());
        assertTrue(section.payload().sections().getFirst().blocks().stream().anyMatch(b->b.kind()==DocumentationPayload.BlockKind.NOTE && b.text().equals("Informal insight.")));
        assertThrows(IllegalArgumentException.class,()->new GuideContextExtractor().sections(reopened,unit.id(),8));
        Path blob=first.directory().resolve("sources").resolve(unit.sourceHash());Files.writeString(blob,"altered");
        assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.open(first.directory()));
        Files.delete(blob);assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.open(first.directory()));
    }
}
