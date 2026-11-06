package com.luciadmcp.knowledge.ingest.examples;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReflectiveSampleReferencesTest {
    private static List<ReflectiveSampleReferences.Reference> find(String body,Set<String> shadowPackages) {
        return new ReflectiveSampleReferences().find(body.getBytes(StandardCharsets.UTF_8),shadowPackages);
    }
    @Test void literalCallsQualifiedReceiversBinaryNestedAndArrayNamesAreSyntaxEvidence() {
        var refs=find("""
            package samples.alpha;
            class Main { void example() throws Exception {
                Class.forName("samples.hidden.Target");
                java.lang.Class.forName("samples.hidden.Target$Inner", false, null);
                Class.forName("[[Lsamples.arrays.Element;");
                Class.forName("[I");
                Class.forName("java.lang.String");
            }}
            """,Set.of());
        assertEquals(List.of("samples.hidden.Target","samples.hidden.Target$Inner","samples.arrays.Element"),refs.stream().map(ReflectiveSampleReferences.Reference::target).toList());
        assertTrue(refs.stream().allMatch(r->r.problem().isEmpty()));assertEquals(3,refs.getFirst().line());
    }
    @Test void commentsStringsOtherReceiversAndKnownShadowingDoNotCreateReferences() {
        assertTrue(find("""
            package samples.alpha;
            class Main { void example() {
                // Class.forName("samples.hidden.Comment");
                String text = "Class.forName(\\\"samples.hidden.String\\\")";
                loader.forName("samples.hidden.Loader");
            }}
            """,Set.of()).isEmpty());
        for(String source:List.of(
                "package samples.alpha; import other.Class; class Main {void x(){ Class.forName(\"samples.hidden.Target\"); }}",
                "package samples.alpha; class Class {} class Main {void x(){ Class.forName(\"samples.hidden.Target\"); }}",
                "package samples.alpha; class Main {Object Class; void x(){ Class.forName(\"samples.hidden.Target\"); }}",
                "package samples.alpha; class Main {void x(Object Class){ Class.forName(\"samples.hidden.Target\"); }}",
                "package samples.alpha; class Main<Class> {void x(){ Class.forName(\"samples.hidden.Target\"); }}"))
            assertTrue(find(source,Set.of()).isEmpty(),source);
        assertTrue(find("package samples.alpha; class Main {void x(){Class.forName(\"samples.hidden.Target\");}}",Set.of("samples.alpha")).isEmpty());
        assertTrue(find("package samples.alpha; import samples.shadow.*; class Main {void x(){Class.forName(\"samples.hidden.Target\");}}",Set.of("samples.shadow")).isEmpty());
    }
    @Test void explicitJavaBindingWinsOverPackageOrWildcardNames() {
        String source="package samples.alpha; import java.lang.Class; import samples.shadow.*; class Main {void x(){Class.forName(\"samples.hidden.Target\");}}";
        assertEquals(1,find(source,Set.of("samples.alpha","samples.shadow")).size());
        assertEquals(1,find("package samples.alpha; class Class {} class Main {void x(){java.lang.Class.forName(\"samples.hidden.Target\");}}",Set.of("samples.alpha")).size());
    }
    @Test void computedNamesAndUnsupportedShapesAreExplicitRatherThanEvaluated() {
        var refs=find("""
            package samples.alpha;
            class Main {void x(String name, Object module) {
                Class.forName(name);
                Class.forName("samples." + name);
                Class.forName(module, "samples.hidden.Target");
                Class.forName("samples..Invalid");
            }}
            """,Set.of());
        assertEquals(List.of("NON_LITERAL_CLASS_NAME","NON_LITERAL_CLASS_NAME","UNSUPPORTED_OVERLOAD","INVALID_CLASS_NAME"),refs.stream().map(ReflectiveSampleReferences.Reference::problem).toList());
        assertTrue(refs.stream().allMatch(r->r.target().isEmpty()));
    }
    @Test void referenceAndLiteralBoundsRejectOrReportBeforeCreatingDependencies() {
        String tooMany="class Main {void x(){"+"Class.forName(\"samples.hidden.Target\");".repeat(10_001)+"}}";
        assertEquals("REFLECTION_REFERENCE_LIMIT",assertThrows(IllegalArgumentException.class,()->find(tooMany,Set.of())).getMessage());
        var refs=find("class Main {void x(){Class.forName(\"samples."+"A".repeat(4097)+"\");}}",Set.of());
        assertEquals("INVALID_CLASS_NAME",refs.getFirst().problem());
    }
    @Test void unrelatedBindingsAndLaterDeclarationsDoNotShadowOtherCalls() {
        var refs=find("""
            package samples.alpha;
            class Peer { Object Class; Object java; class Class {} }
            class Main {
                void unrelated(Object Class) {}
                void before() { Class.forName("samples.hidden.Before"); Object Class = null; }
                void after() { Object Class = null; Class.forName("samples.hidden.Shadowed"); }
                void ordinary() { Class.forName("samples.hidden.Ordinary"); }
                void qualified() { java.lang.Class.forName("samples.hidden.Qualified"); }
            }
            """,Set.of());
        assertEquals(List.of("samples.hidden.Before","samples.hidden.Ordinary","samples.hidden.Qualified"),refs.stream().map(ReflectiveSampleReferences.Reference::target).toList());
    }
    @Test void java21PatternBindingsFollowBranchesGuardsAndSwitchEntries() {
        var refs=find("""
            package samples.alpha;
            class Custom { static Object forName(String s) { return null; } }
            class Main {
                void branch(Object value) throws Exception {
                    if (value instanceof Custom Class) { Class.forName("samples.hidden.Pattern"); }
                    if (value instanceof Custom Class) {} else { Class.forName("samples.hidden.Else"); }
                    Class.forName("samples.hidden.After");
                    if (!(value instanceof Custom Class)) { Class.forName("samples.hidden.NegThen"); }
                    else { Class.forName("samples.hidden.NegElse"); }
                }
                void guard(Object value) {
                    if (!(value instanceof Custom Class)) return;
                    Class.forName("samples.hidden.Guard");
                }
                void condition(Object value) {
                    if (value instanceof Custom Class && Class.forName("samples.hidden.And") != null) {}
                    if (!(value instanceof Custom Class) || Class.forName("samples.hidden.Or") != null) {}
                }
                void cases(Object value) throws Exception {
                    switch (value) {
                        case Custom Class -> Class.forName("samples.hidden.Switch");
                        default -> Class.forName("samples.hidden.Default");
                    }
                }
            }
            """,Set.of());
        assertEquals(List.of("samples.hidden.Else","samples.hidden.After","samples.hidden.NegThen","samples.hidden.Default"),refs.stream().map(ReflectiveSampleReferences.Reference::target).toList());
    }
    @Test void malformedSampleDescriptorsRemainExplicitWhilePrimitiveArraysAreIgnored() {
        var refs=find("""
            class Main {void x() {
                Class.forName("[Lsamples.hidden.Target");
                Class.forName("[[samples.hidden.Target;");
                Class.forName("[I");
                Class.forName("[[Z");
            }}
            """,Set.of());
        assertEquals(2,refs.size());assertTrue(refs.stream().allMatch(r->r.problem().equals("INVALID_ARRAY_DESCRIPTOR")));
    }
    @Test void resourceBindingsApplyToLaterResourcesAndBodyButNotCatchFinallyOrAfter() {
        var refs=find("""
            package samples.alpha;
            class Custom implements AutoCloseable {
                public void close() {} static Custom forName(String s) { return null; }
            }
            class Main {void x() throws Exception {
                try (Custom Class = new Custom(); Custom next = Class.forName("samples.hidden.Resource")) {
                    Class.forName("samples.hidden.Body");
                } catch (Exception e) { Class.forName("samples.hidden.Catch"); }
                finally { Class.forName("samples.hidden.Finally"); }
                Class.forName("samples.hidden.After");
            }}
            """,Set.of());
        assertEquals(List.of("samples.hidden.Catch","samples.hidden.Finally","samples.hidden.After"),refs.stream().map(ReflectiveSampleReferences.Reference::target).toList());
    }
    @Test void anonymousEnumAndRecordFieldsShadowOnlyTheirApplicableBodies() {
        var refs=find("""
            package samples.alpha;
            class Custom { static Object forName(String s) { return null; } }
            class Base { Base(Object value) {} }
            record Holder(Custom Class) {void x() { Class.forName("samples.hidden.Record"); }}
            enum Choice { ITEM {Custom Class; void x() { Class.forName("samples.hidden.Enum"); }}; }
            class Main {void x() throws Exception {
                Class.forName("samples.hidden.Before");
                Base value = new Base(Class.forName("samples.hidden.Argument")) {
                    Custom Class;
                    void x() { Class.forName("samples.hidden.Anonymous"); }
                };
                Class.forName("samples.hidden.After");
            }}
            """,Set.of());
        assertEquals(List.of("samples.hidden.Before","samples.hidden.Argument","samples.hidden.After"),refs.stream().map(ReflectiveSampleReferences.Reference::target).toList());
    }
}
