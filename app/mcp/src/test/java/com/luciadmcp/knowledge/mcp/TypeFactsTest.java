package com.luciadmcp.knowledge.mcp;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class TypeFactsTest {
    @Test void modifiersComeFromTheSignatureAndWhatInterfacesImply() {
        assertEquals(List.of("public", "abstract"), TypeFacts.modifiers("@Deprecated public abstract Object create(ILspView aView)"));
        assertEquals(List.of("public", "abstract"), TypeFacts.memberModifiers("void spin()", "METHOD", true));
        assertEquals(List.of("public", "default"), TypeFacts.memberModifiers("default void stop()", "METHOD", true));
        assertEquals(List.of("public", "static"), TypeFacts.memberModifiers("static Face of()", "METHOD", true));
        assertEquals(List.of("public", "static", "final"), TypeFacts.memberModifiers("int SIZE", "FIELD", true));
        assertEquals(List.of(), TypeFacts.memberModifiers("void run()", "METHOD", false));
        assertTrue(TypeFacts.isAbstractType("public interface ILspView extends ILcdView"));
        assertTrue(TypeFacts.isAbstractType("public abstract class ALspController extends Object implements ILspController"));
        assertFalse(TypeFacts.isAbstractType("public class TLspLayer extends Object implements ILspInteractivePaintableLayer"));
        assertFalse(TypeFacts.isAbstractType("public @interface LcdService"), "nobody implements annotation elements");
    }

    @Test void jdkLinksNameTheirClass() {
        assertEquals("javax.swing.AbstractAction", TypeFacts.jdkName("java.desktop/javax/swing/AbstractAction"));
        assertEquals("java.util.Map.Entry", TypeFacts.jdkName("java.base/java/util/Map.Entry"));
        assertEquals("java.util.Map.Entry", TypeFacts.load("java.util.Map.Entry").getCanonicalName());
        assertNull(TypeFacts.load("com.luciad.Anything"), "only JDK classes are loaded");
    }

    @Test void jdkMembersAreFoundNearestFirst() {
        var keys = TypeFacts.jdkMembers(List.of("javax.swing.AbstractAction", "java.lang.Object"), "addPropertyChangeListener(java.beans.PropertyChangeListener)");
        assertEquals(List.of("javax.swing.AbstractAction#addPropertyChangeListener(PropertyChangeListener)"), keys.stream().map(TypeFacts.JdkMember::key).toList());
        assertEquals(List.of("public", "final"), TypeFacts.jdkMembers(List.of("java.lang.Enum"), "name()").getFirst().modifiers());
        assertTrue(TypeFacts.jdkMembers(List.of("java.lang.Object"), "clone()").getFirst().modifiers().contains("protected"));
        assertTrue(TypeFacts.jdkMembers(List.of("java.lang.Object"), "missing()").isEmpty());
        assertEquals(3, TypeFacts.jdkMembers(List.of("java.lang.Object"), "wait").size(), "every overload without a parameter list");
        assertTrue(TypeFacts.jdkMembers(List.of("java.lang.Object"), "wait(String)").isEmpty());
    }

    @Test void genericMethodsAreImplementedOnlyByANearerSubtype() {
        var concrete = new HashMap<String, Integer>(Map.of("accept(Level)", 0, "computeDistance(ILcdGraph,ILcdRoute,ILcdRoute,Direction)", 1));
        assertTrue(TypeFacts.implemented("accept(T)", 2, concrete));
        assertFalse(TypeFacts.implemented("accept(T)", 0, concrete), "same type: an overload, not an implementation");
        assertFalse(TypeFacts.implemented("computeDistance(ILcdGraph,N,N,Direction)", 1, concrete));
        assertFalse(TypeFacts.implemented("accept(String)", 2, concrete), "only type variables match other types");
        assertTrue(TypeFacts.implemented("accept(Level)", 5, concrete));
    }
}
