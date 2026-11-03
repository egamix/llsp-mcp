package com.luciadmcp.knowledge.ingest.guides;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.SourceLocator;
import com.luciadmcp.knowledge.domain.KnowledgeRecord;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GuideExtractorTest {
    private static final String SDK = "2024.0";
    private final GuideExtractor extractor = new GuideExtractor();

    static final String ARTICLE = """
            <!DOCTYPE html><html><head><title>Page title</title><script>var nav = 'TLcdScriptOnly';</script></head><body>
            <nav id="navbar"><a href="../../index.html">Getting Started TLcdNavOnly</a></nav>
            <div class="asciidoc container"><div id="header">
              <div class="alert alert-warning hidden" role="alert">This article uses functionality TLcdHiddenOnly</div>
              <h1>Add vector data</h1>
              <div id="toc" class="toc"><ul><li><a href="#_goal">Goal</a></li></ul></div>
            </div></div>
            <div class="container"><div class="asciidoc" role="main"><div id="content">
              <div id="preamble"><div class="sectionbody">
                <div class="paragraph"><p>This tutorial adds a <a href="../../../reference/LuciadLightspeed/com/luciad/model/ILcdModel.html"><code>ILcdModel</code></a> to the map.</p></div>
              </div></div>
              <div class="sect1"><h2 id="_goal"><a class="anchor" href="#_goal"></a>Goal</h2><div class="sectionbody">
                <div class="paragraph"><p>Use TLspShapeLayerBuilder and com.luciad.model.TLcdModelList here.</p></div>
                <div class="ulist"><ul><li><p>first item</p><div class="ulist"><ul><li><p>nested item</p></li></ul></div></li><li><p>second item</p></li></ul></div>
                <div class="admonitionblock tip"><table><tr><td class="icon"><i class="fa icon-tip" title="Tip"></i></td><td class="content">Use a TOC file.</td></tr></table></div>
              </div></div>
              <div class="sect1"><h2 id="_code">Code</h2><div class="sectionbody">
                <div class="listingblock"><div class="title">Program: create the decoder</div></div>
                <div data-lang="java"><div class="listingblock"><div class="content"><pre class="highlightjs highlight"><code class="language-java hljs" data-lang="java">ILcdModelDecoder decoder =
                new TLcdCompositeModelDecoder();</code></pre></div></div></div>
                <div class="sect2"><h3 id="_details">Details</h3><div class="paragraph"><p>Detail text with UnknownLcdThing and TLcdNoSuchType.</p></div></div>
              </div></div>
              <div class="sect1"><h2 id="_table">Table</h2><div class="sectionbody">
                <table class="tableblock frame-all grid-all stretch"><caption class="title">Table 1. Versions</caption>
                  <thead><tr><th class="tableblock">Version</th><th class="tableblock">Notes</th></tr></thead>
                  <tbody><tr><td class="tableblock">2.3</td><td class="tableblock">ok</td></tr><tr><td colspan="2">spans</td></tr></tbody></table>
              </div></div>
            </div></div></div>
            <footer class="footer"><p>LuciadLightspeed 2024.0.07 TLcdFooterOnly</p></footer>
            </body></html>
            """;

    @Test void htmlArticleIsOneRecordPerSectionWithPreambleTitledByH1() {
        var result = extractor.extract(SDK, "articles/tutorial/x.html", ARTICLE.getBytes(StandardCharsets.UTF_8));
        assertEquals(List.of(), result.failures());
        var sections = result.sections();
        assertEquals(4, sections.size());
        var preamble = sections.get(0);
        assertEquals(KnowledgeRecord.RecordType.GUIDE, preamble.record().recordType());
        assertEquals("Add vector data", preamble.payload().sections().getFirst().title());
        assertEquals(Optional.empty(), preamble.record().locator().anchor());
        assertEquals(Optional.of("Add vector data"), preamble.record().locator().section());
        assertEquals(KnowledgeRecord.guideId(SDK, "articles/tutorial/x.html", ""), preamble.record().id());
        assertEquals(List.of(Optional.of("_goal"), Optional.of("_code"), Optional.of("_table")),
                sections.subList(1, 4).stream().map(s -> s.record().locator().anchor()).toList());
        assertEquals("Add vector data > Goal", sections.get(1).payload().sections().getFirst().title());
        assertEquals(Optional.of("Goal"), sections.get(1).record().locator().section());
        for (var s : sections) {
            assertEquals("articles/tutorial/x.html", s.record().locator().relativePath());
            assertEquals(1, s.payload().sections().size());
            assertEquals(s.record().locator(), s.payload().sections().getFirst().locator());
            assertEquals(Optional.empty(), s.record().locator().lines());
            String all = s.payload().searchableText();
            for (String dropped : List.of("TLcdScriptOnly", "TLcdNavOnly", "TLcdHiddenOnly", "TLcdFooterOnly", "Getting Started"))
                assertFalse(all.contains(dropped), dropped + " in " + all);
            assertTrue(s.mentions().stream().noneMatch(m -> m.token().endsWith("Only")));
        }
    }

    @Test void htmlBlocksKeepProseListsAdmonitionsCodeAndTables() {
        var sections = extractor.extract(SDK, "a.html", ARTICLE.getBytes(StandardCharsets.UTF_8)).sections();
        var goal = sections.get(1).payload().sections().getFirst().blocks();
        assertEquals(DocumentationPayload.BlockKind.PARAGRAPH, goal.get(0).kind());
        assertEquals("text", goal.get(0).label());
        var list = goal.get(1);
        assertEquals(DocumentationPayload.BlockKind.LIST, list.kind());
        assertEquals("first item", list.items().get(0).text());
        assertEquals("nested item", list.items().get(0).children().get(0).text());
        assertEquals(DocumentationPayload.BlockKind.NOTE, goal.get(2).kind());
        assertEquals("tip", goal.get(2).label());
        assertEquals("Use a TOC file.", goal.get(2).text());

        var code = sections.get(2).payload().sections().getFirst().blocks();
        assertEquals("caption", code.get(0).label());
        assertEquals("Program: create the decoder", code.get(0).text());
        assertEquals(DocumentationPayload.BlockKind.CODE, code.get(1).kind());
        assertEquals("code java", code.get(1).label());
        assertTrue(code.get(1).text().contains("decoder =\n"), code.get(1).text());
        assertEquals("heading", code.get(2).label());
        assertEquals("Details", code.get(2).text());

        var table = sections.get(3).payload().sections().getFirst().blocks();
        assertEquals("Table 1. Versions", table.get(0).text());
        var t = table.get(1).table().orElseThrow();
        assertEquals(List.of("Version", "Notes"), t.headers());
        assertEquals(List.of(List.of("2.3", "ok"), List.of("spans", "")), t.rows());
    }

    private List<DocumentationPayload.Block> blocksOf(String body) {
        String html = "<html><body><div id=\"content\"><div id=\"preamble\"><div class=\"sectionbody\">" + body
                + "</div></div></div></body></html>";
        var result = extractor.extract(SDK, "a.html", html.getBytes(StandardCharsets.UTF_8));
        assertEquals(List.of(), result.failures());
        return result.sections().getFirst().payload().sections().getFirst().blocks();
    }

    @Test void numberedStepWithCodeKeepsTheCodeBlockInSourceOrder() {
        var blocks = blocksOf("""
                <div class="olist arabic"><ol class="arabic">
                  <li><p>Create the decoder:</p>
                    <div class="listingblock"><div class="title">Program: decoder</div><div class="content"><pre class="highlightjs"><code data-lang="java">ILcdModelDecoder d =
                    new TLcdCompositeModelDecoder();</code></pre></div></div></li>
                  <li><p>Add it to the view.</p>
                    <div class="admonitionblock note"><table><tr><td class="content">Remember
                      <div class="listingblock"><div class="content"><pre>view.addLayer(layer);</pre></div></div></td></tr></table></div></li>
                  <li><p>Done.</p></li>
                </ol></div>
                <div class="dlist"><dl><dt>decoder</dt><dd><p>Decodes data:</p><div class="listingblock"><div class="content"><pre>decode(source)</pre></div></div></dd>
                  <dt>view</dt><dd><p>Shows it.</p></dd></dl></div>
                """);
        var shape = blocks.stream().map(b -> b.kind() + ":" + b.label()).toList();
        assertEquals(List.of("LIST:list", "PARAGRAPH:caption", "CODE:code java", "LIST:list", "NOTE:note", "CODE:code", "LIST:list",
                "LIST:list", "CODE:code", "LIST:list"), shape);
        assertEquals(List.of("Create the decoder:"), blocks.get(0).items().stream().map(DocumentationPayload.ListItem::text).toList());
        assertTrue(blocks.get(0).ordered());
        assertEquals("Program: decoder", blocks.get(1).text());
        assertTrue(blocks.get(2).text().startsWith("ILcdModelDecoder d =\n"), blocks.get(2).text());
        assertEquals(List.of("Add it to the view."), blocks.get(3).items().stream().map(DocumentationPayload.ListItem::text).toList());
        assertEquals("Remember", blocks.get(4).text());
        assertEquals("view.addLayer(layer);", blocks.get(5).text());
        assertEquals(List.of("Done."), blocks.get(6).items().stream().map(DocumentationPayload.ListItem::text).toList());
        assertEquals(List.of("decoder: Decodes data:"), blocks.get(7).items().stream().map(DocumentationPayload.ListItem::text).toList());
        assertEquals("decode(source)", blocks.get(8).text());
        assertEquals(List.of("view: Shows it."), blocks.get(9).items().stream().map(DocumentationPayload.ListItem::text).toList());
    }

    @Test void deeplyNestedListsAreKept() {
        var blocks = blocksOf("""
                <div class="ulist"><ul>
                  <li><p>top</p>
                    <div class="ulist"><ul><li><p>child</p>
                      <div class="ulist"><ul><li><p>grandchild</p></li></ul></div></li></ul></div></li>
                  <li><p>wrapped</p>
                    <div class="openblock"><div class="content"><div class="ulist"><ul><li><p>deep item</p></li></ul></div></div></div></li>
                </ul></div>
                """);
        assertEquals(List.of(DocumentationPayload.BlockKind.LIST, DocumentationPayload.BlockKind.LIST),
                blocks.stream().map(DocumentationPayload.Block::kind).toList());
        var top = blocks.get(0).items();
        assertEquals("top", top.get(0).text());
        assertEquals("child", top.get(0).children().get(0).text());
        assertEquals("grandchild", top.get(0).children().get(0).children().get(0).text());
        assertEquals("wrapped", top.get(1).text());
        assertEquals("deep item", blocks.get(1).items().get(0).text());
    }

    @Test void htmlMentionsSeparateJavadocLinksFromNames() {
        var sections = extractor.extract(SDK, "a.html", ARTICLE.getBytes(StandardCharsets.UTF_8)).sections();
        var link = sections.get(0).mentions();
        assertEquals(1, link.size(), link.toString());
        assertEquals(NameMention.Kind.JAVADOC_LINK, link.get(0).kind());
        assertEquals("ILcdModel", link.get(0).token());
        assertEquals("com/luciad/model/ILcdModel.html", link.get(0).javadocPath());
        var names = sections.get(1).mentions().stream().map(m -> m.kind() + ":" + m.token()).toList();
        assertEquals(List.of("QUALIFIED_NAME:com.luciad.model.TLcdModelList", "SIMPLE_NAME:TLspShapeLayerBuilder"), names);
        var code = sections.get(2).mentions().stream().map(NameMention::token).toList();
        assertTrue(code.containsAll(List.of("ILcdModelDecoder", "TLcdCompositeModelDecoder", "TLcdNoSuchType")), code.toString());
        assertFalse(code.contains("UnknownLcdThing"));
    }

    @Test void oversizedSect1IsSplitAtSect2AndAStillTooLargePartFailsAlone() {
        var html = new StringBuilder("<html><body><div id=\"header\"><h1>Lucy guide</h1></div><div id=\"content\">");
        html.append("<div class=\"sect1\"><h2 id=\"_small\">Small</h2><div class=\"sectionbody\"><div class=\"paragraph\"><p>small</p></div></div></div>");
        html.append("<div class=\"sect1\"><h2 id=\"_big\">Big</h2><div class=\"sectionbody\"><div class=\"paragraph\"><p>intro</p></div>");
        for (String part : List.of("a", "b")) {
            html.append("<div class=\"sect2\"><h3 id=\"_").append(part).append("\">Part ").append(part).append("</h3>");
            for (int i = 0; i < 2500; i++) html.append("<div class=\"paragraph\"><p>p").append(i).append("</p></div>");
            html.append("</div>");
        }
        html.append("<div class=\"sect2\"><h3 id=\"_huge\">Huge</h3>");
        for (int i = 0; i < 4200; i++) html.append("<div class=\"paragraph\"><p>h").append(i).append("</p></div>");
        html.append("</div></div></div></div></body></html>");
        var result = extractor.extract(SDK, "userguide/lucy.html", html.toString().getBytes(StandardCharsets.UTF_8));
        var anchors = result.sections().stream().map(s -> s.record().locator().anchor().orElse("")).toList();
        assertEquals(List.of("_small", "_big", "_a", "_b"), anchors);
        assertEquals("Lucy guide > Big > Part a", result.sections().get(2).payload().sections().getFirst().title());
        assertEquals(Optional.of("Part a"), result.sections().get(2).record().locator().section());
        assertEquals(1, result.failures().size(), result.failures().toString());
        assertTrue(result.failures().getFirst().contains("Huge") && result.failures().getFirst().contains("PAYLOAD_TOO_LARGE"));
    }

    static final String DECK = """
            ---
            source: "Training/Lightspeed (with notes).pdf"
            sourceSha256: "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
            sourceKind: "pdf"
            converter: "docling 2.145.0"
            worker: "docling-convert/1"
            models:
              - "docling-layout-heron"
            ---

            <!-- page: 1 -->

            # Lightspeed training

            Welcome to TLspFusion training.

            <!-- page: 2 -->

            <!-- page: 3 -->

            ## Model decoders

            Use ILcdModelDecoder to decode.

            - first point
            - second point

            <!-- notes -->

            Say that TLcdSHPModelDecoder is common.

            <!-- /notes -->

            <!-- page: 4 -->

            ```
            ILcdModel model =
                decoder.decode(source);
            ```

            | Format | Decoder |
            |---|---|
            | SHP | TLcdSHPModelDecoder |

            <!-- page: 5 -->

            ## Layers

            Layers show models.

            <!-- notes -->

            Unclosed note about TLspLayerNote.

            <!-- page: 6 -->

            ## Model decoders

            Second section with the same heading.
            """;

    @Test void convertedDeckIsOneRecordPerSectionWithPagesAndNotes() {
        var result = extractor.extract(SDK, "decks/Lightspeed (with notes).md", DECK.getBytes(StandardCharsets.UTF_8));
        assertEquals(List.of(), result.failures());
        var sections = result.sections();
        assertEquals(4, sections.size());
        var preamble = sections.get(0).payload().sections().getFirst();
        assertEquals("Lightspeed training", preamble.title());
        assertEquals("1", preamble.blocks().get(0).text());
        assertEquals("pages", preamble.blocks().get(0).label());
        for (var s : sections) {
            String all = s.payload().searchableText();
            for (String header : List.of("sourceSha256", "docling", "abc", "sourceKind")) assertFalse(all.contains(header), all);
            assertEquals(Optional.empty(), s.record().locator().anchor());
        }
        var decoders = sections.get(1);
        assertEquals("Lightspeed training > Model decoders", decoders.payload().sections().getFirst().title());
        assertEquals(Optional.of("Model decoders"), decoders.record().locator().section());
        assertEquals(KnowledgeRecord.guideId(SDK, "decks/Lightspeed (with notes).md", "Model decoders"), decoders.record().id());
        var blocks = decoders.payload().sections().getFirst().blocks();
        assertEquals("pages", blocks.get(0).label());
        assertEquals("3-4", blocks.get(0).text());
        assertEquals(DocumentationPayload.BlockKind.LIST, blocks.get(2).kind());
        assertEquals(List.of("first point", "second point"), blocks.get(2).items().stream().map(DocumentationPayload.ListItem::text).toList());
        assertEquals(DocumentationPayload.BlockKind.NOTE, blocks.get(3).kind());
        assertEquals("notes", blocks.get(3).label());
        assertEquals("Say that TLcdSHPModelDecoder is common.", blocks.get(3).text());
        assertEquals(DocumentationPayload.BlockKind.CODE, blocks.get(4).kind());
        assertEquals("ILcdModel model =\n    decoder.decode(source);", blocks.get(4).text());
        assertEquals(List.of("Format", "Decoder"), blocks.get(5).table().orElseThrow().headers());
        var lines = decoders.record().locator().lines().orElseThrow();
        String[] all = DECK.split("\n");
        assertEquals("## Model decoders", all[lines.first() - 1]);
        assertEquals("| SHP | TLcdSHPModelDecoder |", all[lines.last() - 1]);
        assertTrue(decoders.mentions().stream().map(NameMention::token).toList()
                .containsAll(List.of("ILcdModelDecoder", "TLcdSHPModelDecoder", "ILcdModel")));

        var layers = sections.get(2).payload().sections().getFirst().blocks();
        assertEquals("5", layers.get(0).text());
        assertEquals(DocumentationPayload.BlockKind.NOTE, layers.get(2).kind());
        assertEquals("Unclosed note about TLspLayerNote.", layers.get(2).text());
        assertEquals(1, result.warnings().size(), result.warnings().toString());
        assertTrue(result.warnings().getFirst().contains("unclosed notes"));
        assertEquals(KnowledgeRecord.guideId(SDK, "decks/Lightspeed (with notes).md", "Model decoders#2"), sections.get(3).record().id());
    }

    @Test void markerOnlyPagesProduceNothingAndHeaderOnlyFilesAreEmpty() {
        var md = "---\nsource: \"x.pdf\"\n---\n\n<!-- page: 1 -->\n\n<!-- page: 2 -->\n";
        var result = extractor.extract(SDK, "x.md", md.getBytes(StandardCharsets.UTF_8));
        assertEquals(List.of(), result.sections());
        assertEquals(List.of(), result.failures());
    }

    @Test void malformedFilesFailWithoutSections() {
        var bad = extractor.extract(SDK, "bad.html", new byte[] {'<', 'p', '>', (byte) 0xC3, (byte) 0x28});
        assertEquals(List.of(), bad.sections());
        assertTrue(bad.failures().getFirst().contains("not valid UTF-8"));
        var header = extractor.extract(SDK, "bad.md", "---\nsource: \"x\"\n\n## A\n\ntext\n".getBytes(StandardCharsets.UTF_8));
        assertEquals(List.of(), header.sections());
        assertTrue(header.failures().getFirst().contains("malformed markdown header"));
    }

    @Test void sameInputGivesSameIdsAndHashes() {
        for (var input : List.of(new String[] {"a/x.html", ARTICLE}, new String[] {"d/x.md", DECK})) {
            var first = extractor.extract(SDK, input[0], input[1].getBytes(StandardCharsets.UTF_8));
            var second = new GuideExtractor().extract(SDK, input[0], input[1].getBytes(StandardCharsets.UTF_8));
            assertEquals(first.sections().stream().map(s -> s.record().id()).toList(), second.sections().stream().map(s -> s.record().id()).toList());
            assertEquals(first.sections().stream().map(s -> s.payload().contentHash()).toList(),
                    second.sections().stream().map(s -> s.payload().contentHash()).toList());
            assertEquals(first.sections(), second.sections());
            assertEquals(first.sections().size(), first.sections().stream().map(s -> s.record().id()).distinct().count());
        }
    }
    @Test void convertedProvenanceAndRangesAreValidatedWithoutReadingOriginals() {
        var valid=extractor.extract(SDK,"deck.md",DECK.getBytes(StandardCharsets.UTF_8));
        assertTrue(valid.failures().isEmpty());
        var cited=valid.sections().get(1).record();
        assertEquals(Optional.of("pdf"),cited.sourceKind());
        var original=cited.locator().original().orElseThrow();
        assertEquals("Training/Lightspeed (with notes).pdf",original.relativePath());
        assertEquals(new SourceLocator.LineRange(3,4),original.range());
        assertEquals(List.of("docling-layout-heron"),original.models());
        assertTrue(cited.locator().lines().isPresent());assertTrue(cited.locator().anchor().isEmpty());
        for(String bad:List.of(DECK.replace("a".repeat(64),"bad"),DECK.replace("sourceKind: \"pdf\"","sourceKind: \"invalid\""),
                DECK.replace("<!-- page: 3 -->","<!-- slide: 3 -->"),DECK.replace("<!-- page: 3 -->","<!-- page: 0 -->"),
                DECK.replace("<!-- page: 3 -->","<!-- page: 1 -->"),DECK.replace("<!-- page: 3 -->","<!-- page: damaged -->"),DECK.replace("<!-- page: 3 -->","<!--  page: damaged -->"),
                DECK.replace("<!-- page: 3 -->","<!--\tpage \t: damaged -->"),
                DECK.replace("Training/Lightspeed (with notes).pdf","../escape.pdf"),DECK.replace("sourceKind: \"pdf\"\n",""))) {
            var result=extractor.extract(SDK,"deck.md",bad.getBytes(StandardCharsets.UTF_8));
            assertTrue(result.sections().isEmpty());assertFalse(result.failures().isEmpty());
        }
        var ppt=DECK.replace("sourceKind: \"pdf\"","sourceKind: \"slide-deck\"").replace(".pdf\"",".pptx\"").replace("<!-- page:","<!-- slide:");
        assertEquals(Optional.of("slide-deck"),extractor.extract(SDK,"slides.md",ppt.getBytes(StandardCharsets.UTF_8)).sections().getFirst().record().sourceKind());
        var plain=extractor.extract(SDK,"plain.md","## Plain\nWritten text.".getBytes(StandardCharsets.UTF_8));
        assertEquals(Optional.of("guide"),plain.sections().getFirst().record().sourceKind());
        assertTrue(plain.sections().getFirst().record().locator().original().isEmpty());
    }

}
