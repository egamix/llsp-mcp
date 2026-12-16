package com.luciadmcp.knowledge.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** One sentence per record from its first section (Work Item 5.9, part A). */
class RecordSummaryTest {
    private static final KnowledgeRecord.Governance GOV = new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED, "o", "p", "e");
    private static final KnowledgeRecord.Applicability APP = new KnowledgeRecord.Applicability("LuciadLightspeed", List.of("2024.0"), List.of());

    private static KnowledgeRecord record(KnowledgeRecord.RecordType type, String path) {
        return new KnowledgeRecord("r", "2024.0", type, KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT, Optional.empty(),
                new SourceLocator(SourceLocator.Kind.SOURCE, path, Optional.empty(), ""), GOV, APP);
    }

    private static DocumentationPayload.Block para(String label, String text) {
        return new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, label, text, List.of());
    }

    private static DocumentationPayload.Block code(String label, String text) {
        return new DocumentationPayload.Block(DocumentationPayload.BlockKind.CODE, label, text, List.of());
    }

    private static DocumentationPayload.Section section(DocumentationPayload.Block... blocks) {
        return new DocumentationPayload.Section("s", "S", new SourceLocator(SourceLocator.Kind.SOURCE, "p", Optional.empty(), ""), List.of(blocks));
    }

    private static Optional<String> of(KnowledgeRecord.RecordType type, String path, DocumentationPayload.Block... blocks) {
        return RecordSummary.of(record(type, path), section(blocks));
    }

    @Test void apiTakesTheFirstSentenceOfTheDescription() {
        assertEquals(Optional.of("This class provides the basic support facilities for adding Lightspeed visualization for some data format to Lucy."),
                of(KnowledgeRecord.RecordType.API, "api/ALcyLspFormat.html", code("signature", "public abstract class ALcyLspFormat"),
                        para("description", "This class provides the basic support facilities for adding Lightspeed visualization for some data format to Lucy. Second sentence.")));
    }

    /** Javadoc's "Description copied from interface: X" note: its only link goes to the same member on another page. */
    @Test void apiSkipsTheCopiedFromNote() {
        String anchor = "addLayeredListener(com.luciad.view.ILcdLayeredListener)";
        var member = new KnowledgeRecord("r", "2024.0", KnowledgeRecord.RecordType.API, KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT, Optional.empty(),
                new SourceLocator(SourceLocator.Kind.SOURCE, "com/luciad/view/lightspeed/layer/TLspLayerTreeNode.html", Optional.of(anchor), ""), GOV, APP);
        var parent = new DocumentationPayload.Link("ILcdLayerTreeNode", "../../ILcdLayerTreeNode.html#" + anchor, "2024.0",
                new SourceLocator(SourceLocator.Kind.SOURCE, "com/luciad/view/ILcdLayerTreeNode.html", Optional.of(anchor), ""));
        var note = new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, "description", "Description copied from interface: ILcdLayerTreeNode", List.of(parent));
        var text = para("description", "Registers the given ILcdLayeredListener to be notified when layers are added, removed or moved.");
        assertEquals(Optional.of("Registers the given ILcdLayeredListener to be notified when layers are added, removed or moved."),
                RecordSummary.of(member, section(code("signature", "public void addLayeredListener(ILcdLayeredListener aListener)"), note, text)));
        // A JDK parent: the link is external, the anchor is read from the target.
        String url = "https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/Object.html#" + anchor;
        var jdk = new DocumentationPayload.Link("Object", url, "2024.0", new SourceLocator(SourceLocator.Kind.EXTERNAL, url, Optional.empty(), "external href; not fetched"));
        var jdkNote = new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, "description", "Description copied from class: Object", List.of(jdk));
        assertEquals(Optional.of("Registers the given ILcdLayeredListener to be notified when layers are added, removed or moved."), RecordSummary.of(member, section(jdkNote, text)));
        // A description whose one link goes to another member, or to this member on this page, is kept.
        var other = new DocumentationPayload.Link("x", "../../ILcdLayerTreeNode.html#removeLayeredListener(com.luciad.view.ILcdLayeredListener)", "2024.0",
                new SourceLocator(SourceLocator.Kind.SOURCE, "com/luciad/view/ILcdLayerTreeNode.html", Optional.of("removeLayeredListener(com.luciad.view.ILcdLayeredListener)"), ""));
        var self = new DocumentationPayload.Link("y", "#" + anchor, "2024.0",
                new SourceLocator(SourceLocator.Kind.SOURCE, "com/luciad/view/lightspeed/layer/TLspLayerTreeNode.html", Optional.of(anchor), ""));
        for (var link : List.of(other, self))
            assertEquals(Optional.of("Adds the listener."), RecordSummary.of(member, section(
                    new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, "description", "Adds the listener.", List.of(link)), text)));
    }

    @Test void apiWithoutDescriptionTakesTheSignature() {
        assertEquals(Optional.of("public void foo(int a)"), of(KnowledgeRecord.RecordType.API, "api/A.html", code("signature", "public void foo(int a)")));
    }

    @Test void guideTakesTheFirstTextParagraphOrListItem() {
        assertEquals(Optional.of("Layers show data."), of(KnowledgeRecord.RecordType.GUIDE, "g.html", para("heading", "Layers"), para("text", "Layers show data. More.")));
        var list = new DocumentationPayload.Block(DocumentationPayload.BlockKind.LIST, "list", "", List.of(), Optional.empty(),
                List.of(new DocumentationPayload.ListItem("First point. Rest.", List.of())), false);
        assertEquals(Optional.of("First point."), of(KnowledgeRecord.RecordType.GUIDE, "g.html", list, para("text", "Later.")));
    }

    @Test void sampleTakesItsJavadocWithoutMarkupOrTheFirstCodeLine() {
        assertEquals(Optional.of("Creates the layer actions for a view."),
                of(KnowledgeRecord.RecordType.EXAMPLE, "samples/A.java", para("summary", "<p>Creates the layer actions\n * for a view. Used by the add-on."), code("source", "class A {}")));
        assertEquals(Optional.of("public class A {"),
                of(KnowledgeRecord.RecordType.EXAMPLE, "samples/A.java", code("source", "\n// header\n/* block\n more */\npublic class A {\n}")));
    }

    @Test void configFileTakesItsLeadingCommentOrTheSummaryLine() {
        assertEquals(Optional.of("Layer control add-on settings."),
                of(KnowledgeRecord.RecordType.EXAMPLE, "config/a.cfg", para("summary", "Config file a: config/a.cfg"), code("source", "# Layer control add-on settings.\n# More\nx=1")));
        assertEquals(Optional.of("Config file a: config/a.cfg"),
                of(KnowledgeRecord.RecordType.EXAMPLE, "config/a.cfg", para("summary", "Config file a: config/a.cfg"), code("source", "<xml/>")));
    }

    @Test void licenseCommentIsNotASummary() {
        assertEquals(Optional.of("Config file a: config/a.cfg"),
                of(KnowledgeRecord.RecordType.EXAMPLE, "config/a.cfg", para("summary", "Config file a: config/a.cfg"),
                        code("source", "# Copyright (C) 2024 Example. All rights reserved.\nx=1")));
    }

    @Test void explanationAndNarrativeTakeTheirFirstSentence() {
        assertEquals(Optional.of("A view shows layers."), of(KnowledgeRecord.RecordType.EXPLANATION, "e", para("explanation", "A view shows layers. It also.")));
        var narrative = new KnowledgeRecord("n", "2024.0", KnowledgeRecord.RecordType.NARRATIVE, KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT, Optional.empty(),
                new SourceLocator(SourceLocator.Kind.SOURCE, "n.html", Optional.empty(), ""), GOV, APP, Optional.of(KnowledgeRecord.NarrativeKind.PACKAGE));
        assertEquals(Optional.of("This package holds views."), RecordSummary.of(narrative, section(para("text", "This package holds views. More."))));
    }

    @Test void noDescriptionAndNoUsableTextLeaveItEmpty() {
        assertEquals(Optional.empty(), of(KnowledgeRecord.RecordType.API, "api/A.html"));
        assertEquals(Optional.empty(), of(KnowledgeRecord.RecordType.GUIDE, "g.html", para("text", "   ")));
        assertEquals(Optional.empty(), of(KnowledgeRecord.RecordType.EXPLANATION, "e", para("explanation", "12 -- 34")));
        assertEquals(Optional.empty(), of(KnowledgeRecord.RecordType.EXAMPLE, "config/a.cfg", para("summary", "config/a.cfg")));
    }

    @Test void abbreviationsDoNotEndASentence() {
        assertEquals("Use a factory, e.g. a layer factory, to create layers.", RecordSummary.sentence("Use a factory, e.g. a layer factory, to create layers. Next."));
        assertEquals("Models, i.e. Data sources, hold elements.", RecordSummary.sentence("Models, i.e. Data sources, hold elements. Next."));
    }

    @Test void leadingLinkAndCodeTagsAreReplacedByTheirLabel() {
        assertEquals("ILspView shows the data of a model.", RecordSummary.sentence("{@link ILspView} shows the data of a {@linkplain TLcdModel model}."));
        assertEquals("Call #a(int, int) now.", RecordSummary.sentence("Call {@link #a(int, int)} now."));
        assertEquals("List<String> is a type.", RecordSummary.sentence("<b>{@code List<String>}</b> is a type."));
    }

    @Test void sentenceOver240CharactersIsCutAtAWordAndEndsWithEllipsis() {
        String cut = RecordSummary.sentence("word ".repeat(100) + "end.");
        assertTrue(cut.length() <= 240, "length " + cut.length());
        assertTrue(cut.endsWith("word…"));
        assertTrue(RecordSummary.normalise("word ".repeat(100)).startsWith(cut.substring(0, cut.length() - 1)));
    }
}
