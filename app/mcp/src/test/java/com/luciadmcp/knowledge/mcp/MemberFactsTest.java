package com.luciadmcp.knowledge.mcp;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class MemberFactsTest {
    static StoredCatalogRecord record(String key, String kind) {
        String type = key.contains("#") ? key.substring(0, key.indexOf('#')) : key;
        return new StoredCatalogRecord("id-" + key, new CatalogRecord("1", key, kind, type, MemberFacts.name(MemberFacts.memberPart(key)), "p/T.html", ""));
    }

    static DocumentationPayload.Block block(DocumentationPayload.BlockKind kind, String label, String text) {
        return new DocumentationPayload.Block(kind, label, text, List.of());
    }

    @Test void membersAreGroupedByKindThenAlphabetical() {
        var members = MemberFacts.declared(List.of(record("p.T#run()", "METHOD"), record("p.T#T(int)", "CONSTRUCTOR"),
                record("p.T#ZETA", "FIELD"), record("p.T#alpha", "ENUM_CONSTANT"), record("p.T#Beta()", "METHOD"), record("p.T.Inner", "TYPE")));
        assertEquals(List.of("alpha", "ZETA", "T(int)", "Beta()", "run()"), members.stream().map(MemberFacts.Member::signature).toList());
        assertEquals("ENUM_CONSTANT", members.getFirst().kind());
        assertEquals("id-p.T#alpha", members.getFirst().recordId());
    }

    @Test void namePartsSplitAtUnderscoresAndCamelCase() {
        assertEquals(List.of("above", "ground", "level"), MemberFacts.nameParts("ABOVE_GROUND_LEVEL"));
        assertEquals(List.of("is", "event", "dispatch", "thread"), MemberFacts.nameParts("isEventDispatchThread"));
        assertEquals(List.of("get", "xml", "value"), MemberFacts.nameParts("getXMLValue"));
        assertEquals(2, MemberFacts.distance("abovegroundlevel", "above_ground_level"));
    }

    @Test void nearNamesRankSharedPartsThenEditDistance() {
        var names = List.of("ABOVE_ELLIPSOID", "ABOVE_GROUND_LEVEL", "ABOVE_OBJECT", "BELOW", "getName()", "ABOVE_GROUND_LEVEL");
        assertEquals(List.of("ABOVE_GROUND_LEVEL", "ABOVE_OBJECT", "ABOVE_ELLIPSOID"), MemberFacts.nearest("ABOVE_GROUND", names, n -> n, 3));
        assertEquals("ABOVE_GROUND_LEVEL", MemberFacts.nearest("abovegroundlevel", names, n -> n, 1).getFirst(), "case-insensitive edit distance");
        assertEquals(List.of("isDispatchThread()", "dispatchEvent()"),
                MemberFacts.nearest("isEventDispatchThread()", List.of("dispatchEvent()", "invokeLater(Runnable)", "isDispatchThread()"), n -> n, 5));
        assertEquals(5, MemberFacts.nearest("ABOVE", List.of("ABOVE_A", "ABOVE_B", "ABOVE_C", "ABOVE_D", "ABOVE_E", "ABOVE_F"), n -> n, 5).size());
    }

    @Test void nearNamesNeedASharedPartOrASmallEditDistance() {
        assertTrue(MemberFacts.nearest("X", List.of("a", "b", "toString()"), n -> n, 5).isEmpty(), "nothing related: no suggestions");
        assertTrue(MemberFacts.nearest("Builder", List.of("ABOVE_GROUND_LEVEL", "isAbove()"), n -> n, 5).isEmpty());
        // Shares no part, distance 2 of 18: kept. Shares no part, distance over a third: dropped.
        assertEquals(List.of("ABOVE_GROUND_LEVEL"), MemberFacts.nearest("abovegroundlevel", List.of("ABOVE_GROUND_LEVEL", "toString()"), n -> n, 5));
        assertEquals(List.of("colour"), MemberFacts.nearest("color", List.of("colour", "sizes"), n -> n, 5), "1 of 6 is within a third; 5 of 5 is not");
        assertEquals(List.of("isAbove()"), MemberFacts.nearest("isBelow()", List.of("isAbove()", "toString()"), n -> n, 5), "a shared part is enough");
        assertTrue(MemberFacts.nearest("run", List.of("run()"), n -> n, 5).isEmpty(), "never the query name itself");
    }

    @Test void ruleSentencesKeepModalWordingAndDropParameterValueNotes() {
        var blocks = List.of(
                block(DocumentationPayload.BlockKind.CODE, "signature", "void addElement(Object aElement, int aEventMode)"),
                block(DocumentationPayload.BlockKind.PARAGRAPH, "description", "Adds an element. When you change the model, you must take a write lock. aElement must not be null."),
                block(DocumentationPayload.BlockKind.PARAGRAPH, "description", "aEventMode must be between 0 and 2. Call this only from the event dispatch thread, e.g. from a listener. Calls must be paired."),
                block(DocumentationPayload.BlockKind.PARAGRAPH, "description", "Implementations must fire an event."),
                block(DocumentationPayload.BlockKind.NOTE, "Implementation Requirements", "The default never caches."),
                block(DocumentationPayload.BlockKind.PARAGRAPH, "parameter aElement", "the element; it must be bounded."),
                block(DocumentationPayload.BlockKind.PARAGRAPH, "returns", "a value that must be closed."));
        var rules = MemberFacts.rules(blocks);
        assertEquals(List.of(
                new MemberFacts.Rule("When you change the model, you must take a write lock.", false),
                new MemberFacts.Rule("Call this only from the event dispatch thread, e.g. from a listener.", false),
                new MemberFacts.Rule("Calls must be paired.", false),
                new MemberFacts.Rule("Implementations must fire an event.", true),
                new MemberFacts.Rule("The default never caches.", true)), rules);
    }

    @Test void ruleSentencesIncludeDoNotAndLockMethodNamesAndKeepNullRulesWithoutAParameter() {
        var blocks = List.of(
                block(DocumentationPayload.BlockKind.CODE, "signature", "void setModel(ILcdModel aModel)"),
                block(DocumentationPayload.BlockKind.PARAGRAPH, "description",
                        "Don't use this event mode always use FIRE_LATER. Do not call this twice. "
                        + "Otherwise take a TLcdLockUtil.writeLock(Object) first. Implementations must never return null. "
                        + "aModel must not be null. The given model must not be null. Returns the model. The elements do not implement ILcdBounded."));
        assertEquals(List.of(
                new MemberFacts.Rule("Don't use this event mode always use FIRE_LATER.", false),
                new MemberFacts.Rule("Do not call this twice.", false),
                new MemberFacts.Rule("Otherwise take a TLcdLockUtil.writeLock(Object) first.", false),
                new MemberFacts.Rule("Implementations must never return null.", true)), MemberFacts.rules(blocks));
        assertTrue(MemberFacts.parameterValue("The value must not be null.", List.of()));
        assertFalse(MemberFacts.parameterValue("Listeners must never receive null.", List.of()));
    }

    @Test void needToBeAloneIsNotARule() {
        var blocks = List.of(block(DocumentationPayload.BlockKind.PARAGRAPH, "description",
                "The file lists which addons need to be loaded. A cell needs to be populated. The addon must be loaded first."));
        assertEquals(List.of(new MemberFacts.Rule("The addon must be loaded first.", false)), MemberFacts.rules(blocks));
    }

    @Test void aMemberIsNamedByItsWholeNameOnly() {
        assertTrue(MemberFacts.names("The paint method must not block.", "paint"));
        assertTrue(MemberFacts.names("Call ILcdGXYPainter#paint(Graphics) first.", "paint"));
        assertFalse(MemberFacts.names("The painted area must be cleared.", "paint"));
        assertFalse(MemberFacts.names("A repaint must follow.", "paint"));
        assertFalse(MemberFacts.names("Paint must be set.", "paint"), "case-sensitive");
        assertFalse(MemberFacts.names("The paint_mode value must be set.", "paint"));
    }

    @Test void parameterNamesComeFromTheSignature() {
        assertEquals(List.of("aElement", "aEventMode"), MemberFacts.parameterNames("void addElement(Object aElement, int aEventMode)"));
        assertEquals(List.of("aMap"), MemberFacts.parameterNames("<T> void put(Map<String, T> aMap)"));
        assertEquals(List.of(), MemberFacts.parameterNames("public static final int SIZE"));
        assertEquals(List.of(), MemberFacts.parameterNames(null));
    }
}
