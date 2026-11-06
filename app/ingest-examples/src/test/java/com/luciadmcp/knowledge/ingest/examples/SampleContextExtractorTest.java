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
        sources.put("src/samples/alpha/Main.java",b("package samples.alpha; import samples.common.Helper; import samples.alpha.nested.Detail; public class Main {}"));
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
    private static PreparationContext.Unit unit(PreparationContext c,String suffix) {
        return c.units().stream().filter(u->u.path().equals("src/"+suffix)||u.path().equals(suffix)).findFirst().orElseThrow();
    }
    @Test void transitiveReachabilityClassifiesSharedAndSingleUseHelpersWithoutFolderRules() {
        var sources=new TreeMap<String,byte[]>();
        sources.put("index.xml",b("<index><sample main=\"samples.alpha.Main\"/><sample main=\"samples.beta.Main\"/></index>"));
        sources.put("src/samples/alpha/Main.java",b("package samples.alpha; import samples.common.Single; import samples.platform.Root; class Main {}"));
        sources.put("src/samples/beta/Main.java",b("package samples.beta; import samples.platform.Root; class Main {}"));
        sources.put("src/samples/common/Single.java",b("package samples.common; class Single {}"));
        sources.put("src/samples/common/Peer.java",b("package samples.common; class Peer {}"));
        sources.put("src/samples/platform/Root.java",b("package samples.platform; import samples.platform.deep.*; class Root {}"));
        sources.put("src/samples/platform/deep/Cycle.java",b("package samples.platform.deep; import samples.platform.Root; class Cycle {}"));
        sources.put("src/samples/platform/deep/Peer.java",b("package samples.platform.deep; class Peer {}"));
        sources.put("src/samples/platform/deeper/Orphan.java",b("package samples.platform.deeper; class Orphan {}"));
        sources.put("src/samples/alpha/nested/Unused.java",b("package samples.alpha.nested; class Unused {}"));
        var c=new SampleContextExtractor().extract("v1",sources,null).context();
        for(String path:List.of("samples/platform/Root.java","samples/platform/deep/Cycle.java","samples/platform/deep/Peer.java"))
            assertEquals(PreparationContext.Membership.SHARED,unit(c,path).membership(),path);
        String alpha=unit(c,"samples/alpha/Main.java").application();assertFalse(alpha.isEmpty());
        for(String path:List.of("samples/common/Single.java","samples/common/Peer.java")) {
            assertEquals(PreparationContext.Membership.APPLICATION,unit(c,path).membership());assertEquals(alpha,unit(c,path).application());
        }
        for(String path:List.of("samples/platform/deeper/Orphan.java","samples/alpha/nested/Unused.java"))
            assertEquals(PreparationContext.Membership.UNASSIGNED,unit(c,path).membership(),path);
        assertTrue(unit(c,"samples/alpha/Main.java").sharedSourceIds().contains(unit(c,"samples/platform/Root.java").id()));
        assertTrue(unit(c,"samples/platform/deep/Cycle.java").sharedSourceIds().contains(unit(c,"samples/platform/deep/Peer.java").id()));
        var reversed=new LinkedHashMap<String,byte[]>();sources.descendingMap().forEach(reversed::put);
        assertEquals(c,new SampleContextExtractor().extract("v1",reversed,null).context());
    }
    @Test void nestedTypeImportsAndMultipleEntriesInOneRootPreserveApplicationIdentity() {
        var sources=Map.of(
            "index.xml",b("<index><sample main=\"samples.alpha.Main\"/><sample main=\"samples.alpha.Other\"/><sample main=\"samples.beta.Main\"/></index>"),
            "src/samples/alpha/Main.java",b("package samples.alpha; import samples.utility.Outer.Inner; class Main {}"),
            "src/samples/alpha/Other.java",b("package samples.alpha; class Other {}"),
            "src/samples/beta/Main.java",b("package samples.beta; import samples.utility.Outer.*; class Main {}"),
            "src/samples/utility/Outer.java",b("package samples.utility; class Outer { static class Inner {} }"));
        var c=new SampleContextExtractor().extract("v1",sources,null).context();
        assertEquals(PreparationContext.Membership.SHARED,unit(c,"samples/utility/Outer.java").membership());
        assertEquals(PreparationContext.Membership.APPLICATION,unit(c,"samples/alpha/Main.java").membership());
        assertEquals(unit(c,"samples/alpha/Main.java").application(),unit(c,"samples/alpha/Other.java").application());
        assertEquals(PreparationContext.applicationId("v1","src/samples/alpha"),unit(c,"samples/alpha/Main.java").application());
        assertTrue(c.issues().isEmpty(),c.issues().toString());
    }
    @Test void invalidMissingAmbiguousAndUnresolvedSourcesStayExplicit() {
        var sources=new TreeMap<String,byte[]>();
        sources.put("index.xml",b("<index><sample main=\"samples.alpha.Main\"/><sample main=\"samples.broken.Main\"/><sample main=\"samples.missing.Main\"/></index>"));
        sources.put("src/samples/alpha/Main.java",b("package samples.alpha; import samples.wrong.Helper; import samples.absent.Missing; class Main {}"));
        sources.put("src/samples/wrong/Helper.java",b("package samples.other; class Helper {}"));
        sources.put("src/samples/broken/Main.java",b("package samples.broken; class Main {"));
        sources.put("src/samples/duplicate/Helper.java",b("package samples.duplicate; class Helper {}"));
        sources.put("copy/samples/duplicate/Helper.java",b("package samples.duplicate; class Helper {}"));
        var c=new SampleContextExtractor().extract("v1",sources,null).context();
        assertEquals(1,c.units().stream().filter(u->u.membership()==PreparationContext.Membership.APPLICATION).count());
        for(String prefix:List.of("MISSING_ENTRY_SOURCE:","UNUSABLE_ENTRY_SOURCE:","PACKAGE_PATH_MISMATCH:","PARTIAL_JAVA:","UNRESOLVED_SAMPLE_IMPORT:","AMBIGUOUS_SAMPLE_TYPE:"))
            assertTrue(c.issues().stream().anyMatch(s->s.startsWith(prefix)),prefix);
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(c,"samples/wrong/Helper.java").membership());
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(c,"samples/broken/Main.java").membership());
    }
    @Test void explicitOverridesStillAssignUnimportedNestedFilesAndDeclaredSharedRoots() {
        var sources=Map.of(
            "index.xml",b("<index><sample main=\"samples.alpha.Main\"/></index>"),
            "src/samples/alpha/Main.java",b("package samples.alpha; class Main {}"),
            "src/samples/alpha/nested/Unused.java",b("package samples.alpha.nested; class Unused {}"),
            "src/samples/common/Unused.java",b("package samples.common; class Unused {}"));
        var layout=new SampleContextExtractor.Layout("sample-layout/1",List.of("src/samples/alpha"),List.of("src/samples/common"));
        var c=new SampleContextExtractor().extract("v1",sources,layout).context();
        assertEquals(SampleContextExtractor.OVERRIDE_PROFILE,c.profile());
        assertEquals(PreparationContext.Membership.APPLICATION,unit(c,"samples/alpha/nested/Unused.java").membership());
        assertEquals(PreparationContext.Membership.SHARED,unit(c,"samples/common/Unused.java").membership());
    }
    @Test void broadImportGraphsRejectAtFiniteEdgeBudget() {
        var sources=new TreeMap<String,byte[]>();
        sources.put("index.xml",b("<index><sample main=\"samples.large.A0\"/></index>"));
        for(int i=0;i<320;i++) {
            sources.put("src/samples/large/A"+i+".java",b("package samples.large; import samples.helpers.*; class A"+i+" {}"));
            sources.put("src/samples/helpers/H"+i+".java",b("package samples.helpers; class H"+i+" {}"));
        }
        assertEquals("GROUPING_EDGE_LIMIT",assertThrows(IllegalArgumentException.class,()->new SampleContextExtractor().extract("v1",sources,null)).getMessage());
    }
    @Test void seedAndNestedImportsMustNameDeclaredTypes() {
        var sources=Map.of(
            "index.xml",b("<index><sample main=\"samples.alpha.Main\"/><sample main=\"samples.beta.Main\"/></index>"),
            "src/samples/alpha/Main.java",b("package samples.alpha; class Other {}"),
            "src/samples/beta/Main.java",b("package samples.beta; import samples.utility.Helper.Ghost; class Main {}"),
            "src/samples/utility/Helper.java",b("package samples.utility; class Helper {}"));
        var c=new SampleContextExtractor().extract("v1",sources,null).context();
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(c,"samples/alpha/Main.java").membership());
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(c,"samples/utility/Helper.java").membership());
        assertTrue(c.issues().contains("UNUSABLE_ENTRY_SOURCE: samples.alpha.Main"));
        assertTrue(c.issues().stream().anyMatch(s->s.startsWith("UNRESOLVED_SAMPLE_IMPORT:") && s.endsWith("Helper.Ghost")));
    }
    @Test void sharedOnlyRootsRetainLaunchEvidenceWithoutUniqueMembership() {
        var sources=Map.of(
            "index.xml",b("<index><sample main=\"samples.alpha.Main\"/><sample main=\"samples.beta.Main\"/></index>"),
            "src/samples/alpha/Main.java",b("package samples.alpha; import samples.beta.Main; class Alpha {} class Main {}"),
            "src/samples/beta/Main.java",b("package samples.beta; class Main {}"));
        var c=new SampleContextExtractor().extract("v1",sources,null).context();
        var beta=unit(c,"samples/beta/Main.java");
        assertEquals(PreparationContext.Membership.SHARED,beta.membership());assertEquals("",beta.application());
        assertEquals(List.of("samples.beta.Main"),beta.entryHints());
        assertFalse(c.units().stream().anyMatch(u->u.application().equals(PreparationContext.applicationId("v1","src/samples/beta"))));
        assertTrue(c.units().stream().anyMatch(u->u.path().equals("index.xml") && u.sourceHash().equals(ContentHashes.sourceHash(sources.get("index.xml")))));
    }
    @Test void explicitOverridesPreserveTheirExistingSharedReferenceAdmission() {
        var sources=new TreeMap<String,byte[]>();
        for(int i=0;i<320;i++) {
            sources.put("src/samples/large/A"+i+".java",b("package samples.large; import samples.helpers.*; class A"+i+" {}"));
            sources.put("src/samples/helpers/H"+i+".java",b("package samples.helpers; class H"+i+" {}"));
        }
        var layout=new SampleContextExtractor.Layout("sample-layout/1",List.of("src/samples/large"),List.of("src/samples/helpers"));
        var c=new SampleContextExtractor().extract("v1",sources,layout).context();
        assertEquals(102_400,c.units().stream().mapToInt(u->u.sharedSourceIds().size()).sum());
        assertEquals(ContentHashes.digest("context-recipe/1",List.of("java-parser/21","launch-index/1","no-exact-proof")),c.recipeDigest());
    }
    @Test void traversalAndRetainedSharedHintsHaveIndependentBudgets() {
        var hints=new TreeMap<String,byte[]>();
        hints.put("index.xml",b("<index><sample main=\"samples.alpha.Main\"/><sample main=\"samples.beta.Main\"/></index>"));
        for(String name:List.of("alpha","beta"))hints.put("src/samples/"+name+"/Main.java",b("package samples."+name+"; import samples.helpers.H0; class Main {}"));
        for(int i=0;i<320;i++)hints.put("src/samples/helpers/H"+i+".java",b("package samples.helpers; class H"+i+" {}"));
        assertEquals("GROUPING_EDGE_LIMIT",assertThrows(IllegalArgumentException.class,()->new SampleContextExtractor().extract("v1",hints,null)).getMessage());
        var traversal=new TreeMap<String,byte[]>();var index=new StringBuilder("<index>");
        for(int i=0;i<720;i++) {
            index.append("<sample main=\"samples.a").append(i).append(".Main\"/>");
            traversal.put("src/samples/a"+i+"/Main.java",b("package samples.a"+i+"; import samples.bridge.Root; class Main {}"));
            traversal.put("src/samples/helpers/H"+i+".java",b("package samples.helpers; class H"+i+" {}"));
        }
        traversal.put("index.xml",b(index.append("</index>").toString()));
        traversal.put("src/samples/bridge/Root.java",b("package samples.bridge; import samples.helpers.*; class Root {}"));
        assertEquals("GROUPING_WORK_LIMIT",assertThrows(IllegalArgumentException.class,()->new SampleContextExtractor().extract("v1",traversal,null)).getMessage());
    }
    @Test void literalReflectionReachesNestedSharedTargetsAndTheirImportedHelpers() {
        var sources=new TreeMap<String,byte[]>();
        sources.put("index.xml",b("<index><sample main=\"samples.alpha.Main\"/><sample main=\"samples.beta.Main\"/></index>"));
        sources.put("src/samples/alpha/Main.java",b("package samples.alpha; class Main {void x() throws Exception {Class.forName(\"samples.hidden.Target\");}}"));
        sources.put("src/samples/beta/Main.java",b("package samples.beta; class Main {void x() throws Exception {java.lang.Class.forName(\"samples.hidden.Target$Inner\",false,null);}}"));
        sources.put("src/samples/hidden/Target.java",b("package samples.hidden; import samples.helpers.Helper; class Target {static class Inner {}}"));
        sources.put("src/samples/helpers/Helper.java",b("package samples.helpers; class Helper {}"));
        var c=new SampleContextExtractor().extract("v1",sources,null).context();
        assertEquals(SampleContextExtractor.INDEX_PROFILE,c.profile());
        for(String path:List.of("samples/hidden/Target.java","samples/helpers/Helper.java"))assertEquals(PreparationContext.Membership.SHARED,unit(c,path).membership());
        assertTrue(unit(c,"samples/alpha/Main.java").imports().isEmpty());
        assertTrue(unit(c,"samples/alpha/Main.java").sharedSourceIds().contains(unit(c,"samples/hidden/Target.java").id()));
        assertTrue(c.issues().isEmpty(),c.issues().toString());
        var reverse=new LinkedHashMap<String,byte[]>();sources.descendingMap().forEach(reverse::put);
        assertEquals(c,new SampleContextExtractor().extract("v1",reverse,null).context());
        var expected=new JavaExampleExtractor().extract("v1","samples/alpha/Main.java",sources.get("src/samples/alpha/Main.java"));
        assertEquals(expected.examples().stream().map(e->e.record().id()).toList(),unit(c,"samples/alpha/Main.java").recordIds());
    }
    @Test void reflectionArrayTargetsResolveButMissingNestedOrComputedTargetsDoNot() {
        var sources=Map.of(
            "index.xml",b("<index><sample main=\"samples.alpha.Main\"/></index>"),
            "src/samples/alpha/Main.java",b("""
                package samples.alpha;
                class Main {void x(String name) throws Exception {
                    Class.forName("[Lsamples.arrays.Element;");
                    Class.forName("samples.absent.Missing");
                    Class.forName("samples.hidden.Target$Ghost");
                    Class.forName(name);
                }}
                """),
            "src/samples/arrays/Element.java",b("package samples.arrays; class Element {}"),
            "src/samples/hidden/Target.java",b("package samples.hidden; class Target {}"));
        var c=new SampleContextExtractor().extract("v1",sources,null).context();
        assertEquals(PreparationContext.Membership.APPLICATION,unit(c,"samples/arrays/Element.java").membership());
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(c,"samples/hidden/Target.java").membership());
        assertEquals(3,c.issues().stream().filter(i->i.startsWith("UNRESOLVED_SAMPLE_REFLECTION:")).count());
        var override=new SampleContextExtractor.Layout("sample-layout/1",List.of("src/samples/alpha"),List.of());
        var manual=new SampleContextExtractor().extract("v1",sources,override).context();
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(manual,"samples/arrays/Element.java").membership());
        assertTrue(manual.issues().stream().noneMatch(i->i.startsWith("UNRESOLVED_SAMPLE_REFLECTION:")));
    }
    @Test void samePackageCustomClassReceiverDoesNotLinkReflectionTargets() {
        var sources=Map.of(
            "index.xml",b("<index><sample main=\"samples.alpha.Main\"/></index>"),
            "src/samples/alpha/Main.java",b("package samples.alpha; class Main {void x(){Class.forName(\"samples.hidden.Target\");}}"),
            "src/samples/alpha/Class.java",b("package samples.alpha; class Class {static Object forName(String s){return null;}}"),
            "src/samples/hidden/Target.java",b("package samples.hidden; class Target {}"));
        var c=new SampleContextExtractor().extract("v1",sources,null).context();
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(c,"samples/hidden/Target.java").membership());
    }
    @Test void reflectionUsesBinaryNamesAndEveryDeclaredTopLevelTypeRatherThanFileStems() {
        var sources=Map.of(
            "index.xml",b("<index><sample main=\"samples.alpha.Main\"/></index>"),
            "src/samples/alpha/Main.java",b("""
                package samples.alpha;
                class Main {void x() throws Exception {
                    Class.forName("samples.hidden.Target.Inner");
                    Class.forName("samples.extra.Helper");
                    Class.forName("samples.money.Cash$Value");
                    Class.forName("samples.extra.Primary$1Local");
                }}
                """),
            "src/samples/hidden/Target.java",b("package samples.hidden; class Target {static class Inner {}}"),
            "src/samples/extra/Primary.java",b("package samples.extra; class Primary {void x(){class Local{}}} class Helper {}"),
            "src/samples/money/Cash$Value.java",b("package samples.money; class Cash$Value {}"));
        var c=new SampleContextExtractor().extract("v1",sources,null).context();
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(c,"samples/hidden/Target.java").membership());
        assertEquals(PreparationContext.Membership.APPLICATION,unit(c,"samples/extra/Primary.java").membership());
        assertEquals(PreparationContext.Membership.APPLICATION,unit(c,"samples/money/Cash$Value.java").membership());
        assertEquals(2,c.issues().stream().filter(i->i.startsWith("UNRESOLVED_SAMPLE_REFLECTION:")).count());
    }
    @Test void collidingBinaryNamesRemainAmbiguousRatherThanSelectingASource() {
        var sources=Map.of(
            "index.xml",b("<index><sample main=\"samples.alpha.Main\"/></index>"),
            "src/samples/alpha/Main.java",b("package samples.alpha; class Main {void x() throws Exception {Class.forName(\"samples.collision.Outer$Inner\");}}"),
            "src/samples/collision/Outer.java",b("package samples.collision; class Outer {static class Inner {}}"),
            "src/samples/collision/Outer$Inner.java",b("package samples.collision; class Outer$Inner {}"));
        var c=new SampleContextExtractor().extract("v1",sources,null).context();
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(c,"samples/collision/Outer.java").membership());
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(c,"samples/collision/Outer$Inner.java").membership());
        assertTrue(c.issues().stream().anyMatch(i->i.contains("AMBIGUOUS_BINARY_NAME")));
    }

    @Test void configurationMembershipIsPerApplicationAndFrontendDefaultsDoNotUndoExclusions() {
        var files=new TreeMap<String,byte[]>();
        files.put("index.xml",b("<index><sample main=\"samples.cop.Main\"/><sample main=\"samples.show.Main\"/></index>"));
        files.put("src/samples/cop/Main.java",b("package samples.cop; class Main extends com.luciad.lucy.TLcyMain {static final String DEFAULT_ADD_ONS_FILE=\"samples/cop.xml\"; void x(){samples.front.Main.main();}}"));
        files.put("src/samples/show/Main.java",b("package samples.show; class Main extends com.luciad.lucy.TLcyMain {static final String DEFAULT_ADD_ONS_FILE=\"samples/show.xml\"; void x(){samples.front.Main.main();}}"));
        files.put("src/samples/front/Main.java",b("package samples.front; class Main extends com.luciad.lucy.TLcyMain {static final String DEFAULT_ADD_ONS_FILE=\"samples/base.xml\"; static void main(){}}"));
        files.put("src/samples/only/Excluded.java",b("package samples.only; class Excluded {}"));
        files.put("src/samples/shared/Used.java",b("package samples.shared; class Used {}"));
        files.put("resources/samples/base.xml",b("<addonConfiguration><addons><addon><class>samples.only.Excluded</class></addon><addon><class>samples.shared.Used</class></addon></addons></addonConfiguration>"));
        files.put("resources/samples/cop.xml",b("<addonConfiguration><addons><include>samples/base.xml</include><addon><class>samples.only.Excluded</class><exclude/></addon></addons></addonConfiguration>"));
        files.put("resources/samples/show.xml",b("<addonConfiguration><addons><include>samples/base.xml</include></addons></addonConfiguration>"));
        var context=new SampleContextExtractor().extract("v1",files,null).context();
        assertEquals(PreparationContext.applicationId("v1","src/samples/show"),unit(context,"samples/only/Excluded.java").application());
        assertEquals(PreparationContext.Membership.SHARED,unit(context,"samples/shared/Used.java").membership());
        assertEquals(PreparationContext.Membership.SHARED,unit(context,"resources/samples/base.xml").membership());
        assertEquals(PreparationContext.Kind.METADATA,unit(context,"resources/samples/cop.xml").kind());
        assertTrue(context.issues().stream().noneMatch(i->i.startsWith("CONFIGURATION_SOURCE")&&i.contains(PreparationContext.applicationId("v1","src/samples/cop"))&&i.endsWith("only/Excluded.java")));
        var reverse=new LinkedHashMap<String,byte[]>();files.descendingMap().forEach(reverse::put);
        assertEquals(context,new SampleContextExtractor().extract("v1",reverse,null).context());
    }
    @Test void commentsStringsAndShadowedQualifiedReceiversDoNotCreateTypeEdges() {
        var files=Map.of("index.xml",b("<index><sample main=\"samples.app.Main\"/></index>"),
                "src/samples/app/Main.java",b("package samples.app; class Main {String s=\"samples.target.Hidden\"; void x(Object samples){samples.target.Hidden.run();} /* samples.target.Hidden */}"),
                "src/samples/target/Hidden.java",b("package samples.target; class Hidden {}"));
        var context=new SampleContextExtractor().extract("v1",files,null).context();
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(context,"samples/target/Hidden.java").membership());
    }

    @Test void knownLucyLauncherLiteralOptionsConnectButShadowedAndUnrelatedCallsDoNot() {
        var files=new TreeMap<String,byte[]>();
        files.put("index.xml",b("<index><sample main=\"samples.app.Main\"/></index>"));
        files.put("src/samples/app/Main.java",b("package samples.app; import com.luciad.lucy.TLcyMain; class Main {void x(String[] args){TLcyMain.main(args,\"-addons\",\"samples/root.xml\");} void unrelated(Object other){other.main(\"-addons\",\"samples/no.xml\");} void shadow(Object TLcyMain){TLcyMain.main(\"-addons\",\"samples/no.xml\");}}"));
        files.put("src/samples/component/Addon.java",b("package samples.component; class Addon {}"));
        files.put("resources/samples/root.xml",b("<addonConfiguration><addons><addon><class>samples.component.Addon</class></addon></addons></addonConfiguration>"));
        // Whole-unit known receiver shadowing is conservative: no guessed API binding.
        var shadowed=new SampleContextExtractor().extract("v1",files,null).context();
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(shadowed,"samples/component/Addon.java").membership());
        files.put("src/samples/app/Main.java",b("package samples.app; import com.luciad.lucy.TLcyMain; class Main {void x(String[] args){TLcyMain.main(args,\"-addons\",\"samples/root.xml\");} void unrelated(Object other){other.main(\"-addons\",\"samples/no.xml\");}}"));
        var configured=new SampleContextExtractor().extract("v1",files,null).context();
        assertEquals(PreparationContext.Membership.APPLICATION,unit(configured,"samples/component/Addon.java").membership());
        assertTrue(configured.issues().stream().noneMatch(i->i.contains("samples/no.xml")));
    }

    @Test void constructorMessagesAndUnrelatedDefaultFieldsNeverActivateResources() {
        var files=Map.of("index.xml",b("<index><sample main=\"samples.app.Main\"/></index>"),
                "src/samples/app/Main.java",b("package samples.app; class Main extends Exception {static final String DEFAULT_ADD_ONS_FILE=\"samples/root.xml\"; Main(){super(\"samples/root.xml\");}}"),
                "src/samples/component/Addon.java",b("package samples.component; class Addon {}"),
                "resources/samples/root.xml",b("<addonConfiguration><addons><addon><class>samples.component.Addon</class></addon></addons></addonConfiguration>"));
        var context=new SampleContextExtractor().extract("v1",files,null).context();
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(context,"samples/component/Addon.java").membership());
        assertEquals(PreparationContext.Membership.UNASSIGNED,unit(context,"resources/samples/root.xml").membership());
    }
    @Test void computedFrontendDefaultsRemainPartialAndCanonicalLocalTypesResolve() {
        var files=Map.of("index.xml",b("<index><sample main=\"samples.app.Main\"/></index>"),
                "src/samples/app/Main.java",b("package samples.app; class Main extends com.luciad.lucy.TLcyMain {static final String DEFAULT_ADD_ONS_FILE=System.getProperty(\"addons\"); samples.target.Extra value;}"),
                "src/samples/target/Holder.java",b("package samples.target; class Holder {} class Extra {}"));
        var context=new SampleContextExtractor().extract("v1",files,null).context();
        assertEquals(PreparationContext.Membership.APPLICATION,unit(context,"samples/target/Holder.java").membership());
        assertTrue(context.issues().stream().anyMatch(i->i.startsWith("UNRESOLVED_CONFIGURATION_REFERENCE")&&i.contains("NON_LITERAL_CONFIGURATION_DEFAULT")));
    }
}
