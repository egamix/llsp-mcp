package com.luciadmcp.knowledge.retrieval;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ConstructorFormTest {
    @Test void constructorFormsBecomeTheStoredForm() {
        assertEquals("a.B#B(int)", ConstructorForm.of("a.B#<init>(int)"));
        assertEquals("B#B()", ConstructorForm.of("B.<init>()"));
        assertEquals("B#B(int,String)", ConstructorForm.of(" new B(int,String) "));
        assertEquals("a.Outer.Inner#Inner()", ConstructorForm.of("a.Outer.Inner#<init>()"));
        assertEquals("a.Outer$Inner#Inner()", ConstructorForm.of("a.Outer$Inner#<init>()"));
        assertEquals("a.List#List(int)", ConstructorForm.of("a.List<String>#<init>(int)"));
    }

    @Test void otherNamesAreUnchanged() {
        assertEquals("a.B#run()", ConstructorForm.of("a.B#run()"));
        assertEquals("a.B", ConstructorForm.of("a.B"));
        assertEquals("a.B#B(int)", ConstructorForm.of("a.B#B(int)"));
        assertEquals("#<init>()", ConstructorForm.of("#<init>()"));
    }
}
