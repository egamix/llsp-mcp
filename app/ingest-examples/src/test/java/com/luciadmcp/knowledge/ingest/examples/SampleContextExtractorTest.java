package com.luciadmcp.knowledge.ingest.examples;

import com.luciadmcp.knowledge.domain.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SampleContextExtractorTest {
    private static byte[] b(String text) { return text.getBytes(StandardCharsets.UTF_8); }
    @Test void launchProfileRetainsTwoRootsNestedPackagesAndSharedHelpers() {
        var sources=new TreeMap<String,byte[]>();
        sources.put("index.xml",b("<index><sample main=\"samples.alpha.Main\"/><sample main=\"samples.beta.Main\"/></index>"));
        sources.put("src/samples/alpha/Main.java",b("package samples.alpha; import samples.common.Helper; public class Main {}"));
        sources.put("src/samples/alpha/nested/Detail.java",b("package samples.alpha.nested; public class Detail {}"));
        sources.put("src/samples/beta/Main.java",b("package samples.beta; import samples.common.*; public class Main {}"));
        sources.put("src/samples/common/Helper.java",b("package samples.common; public class Helper {}"));
        var c=new SampleContextExtractor().extract("2024.1",sources,null).context();
        assertEquals(SampleContextExtractor.INDEX_PROFILE,c.profile());
        var java=c.units().stream().filter(u->u.kind()==PreparationContext.Kind.JAVA).toList();
        assertEquals(2,java.stream().map(PreparationContext.Unit::application).filter(s->!s.isEmpty()).distinct().count());
        assertEquals(2,java.stream().filter(u->!u.sharedSourceIds().isEmpty()).count());
        assertEquals(java.stream().filter(u->u.path().endsWith("alpha/Main.java")).findFirst().orElseThrow().application(),
                java.stream().filter(u->u.path().endsWith("nested/Detail.java")).findFirst().orElseThrow().application());
        assertTrue(java.stream().allMatch(u->!u.recordIds().isEmpty()));
        var canonical=new JavaExampleExtractor().extract("2024.1","samples/alpha/Main.java",sources.get("src/samples/alpha/Main.java"));
        assertEquals(canonical.examples().stream().map(e->e.record().id()).toList(),java.stream().filter(u->u.path().equals("src/samples/alpha/Main.java")).findFirst().orElseThrow().recordIds());
    }
    @Test void unknownLayoutAndPackageMismatchAreExplicitAndOverridesDoNotMerge() {
        var sources=Map.of("one/Main.java",b("package wrong; public class Main {}"),"two/Other.java",b("public class Other {}"));
        var unknown=new SampleContextExtractor().extract("v1",sources,null).context();
        assertTrue(unknown.units().stream().allMatch(u->u.membership()==PreparationContext.Membership.UNASSIGNED));
        var layout=new SampleContextExtractor.Layout("sample-layout/1",List.of("one","two"),List.of());
        var c=new SampleContextExtractor().extract("v1",sources,layout).context();
        assertTrue(c.issues().stream().anyMatch(s->s.startsWith("PACKAGE_PATH_MISMATCH")));
        assertEquals(1,c.units().stream().filter(u->u.membership()==PreparationContext.Membership.APPLICATION).count());
        assertThrows(IllegalArgumentException.class,()->new SampleContextExtractor.Layout("sample-layout/1",List.of("one"),List.of("one/common")));
    }
    @Test void packagePathSuffixMustStartAtDirectoryBoundary() {
        byte[] source=b("package samples.alpha; public class Main {}");
        var sources=Map.of("notsamples/alpha/Main.java",source,"samples/alpha/Main.java",source,"src/samples/alpha/Main.java",source);
        var layout=new SampleContextExtractor.Layout("sample-layout/1",List.of("notsamples","samples","src"),List.of());
        var context=new SampleContextExtractor().extract("v1",sources,layout).context();
        var collision=context.units().stream().filter(u->u.path().equals("notsamples/alpha/Main.java")).findFirst().orElseThrow();
        assertEquals(PreparationContext.Membership.UNASSIGNED,collision.membership());assertEquals("",collision.application());
        assertTrue(context.issues().contains("PACKAGE_PATH_MISMATCH: notsamples/alpha/Main.java"));
        assertTrue(context.units().stream().filter(u->!u.path().equals(collision.path())).allMatch(u->u.membership()==PreparationContext.Membership.APPLICATION));
    }
}
