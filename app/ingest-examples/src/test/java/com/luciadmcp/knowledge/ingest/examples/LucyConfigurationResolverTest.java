package com.luciadmcp.knowledge.ingest.examples;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LucyConfigurationResolverTest {
    private static byte[] b(String value) {return value.getBytes(StandardCharsets.UTF_8);}
    private static String xml(String body) {return "<addonConfiguration><addons>"+body+"</addons></addonConfiguration>";}
    private static String addon(String type,String body) {return "<addon><class>"+type+"</class>"+body+"</addon>";}
    private static LucyConfigurationResolver.Result resolve(Map<String,byte[]> files) {
        return new LucyConfigurationResolver(files,Map.of()).resolve(List.of(new SampleJavaConfigurationReferences.Resource("samples/root.xml","addons",1)));
    }
    @Test void localOverridesIncludesAndExclusionsWithholdConfigurationEdges() {
        var files=Map.of("resources/samples/root.xml",b(xml("<include>samples/base.xml</include>"+addon("samples.a.A","<configFile>samples/local.cfg</configFile>")+addon("samples.b.B","<exclude/>"))),
                "resources/samples/base.xml",b(xml(addon("samples.a.A","<configFile>samples/old.cfg</configFile>")+addon("samples.b.B","<configFile>samples/excluded.cfg</configFile>"))),
                "resources/samples/local.cfg",b("includeConfig=samples/base.cfg\nGUIFactory.default=samples.local.Factory"),
                "resources/samples/base.cfg",b("GUIFactory.default=samples.old.Factory\nordinaryText=samples.unrelated.Text"));
        var r=resolve(files);
        assertEquals(Set.of("samples.a.A","samples.local.Factory"),r.classes().stream().map(LucyConfigurationResolver.Reference::name).collect(java.util.stream.Collectors.toSet()));
        assertFalse(r.resources().contains("resources/samples/old.cfg"));assertFalse(r.resources().contains("resources/samples/excluded.cfg"));
        assertTrue(r.classes().stream().allMatch(c->c.line()>0));
    }
    @Test void duplicateAndSiblingConflictBranchesStayPartial() {
        var files=Map.of("resources/samples/root.xml",b(xml("<include>samples/a.xml</include><include>samples/b.xml</include>"+addon("samples.dup.D","")+addon("samples.dup.D",""))),
                "resources/samples/a.xml",b(xml(addon("samples.conflict.C",""))),"resources/samples/b.xml",b(xml(addon("samples.conflict.C",""))));
        var r=resolve(files);assertTrue(r.classes().isEmpty());assertTrue(r.issues().stream().anyMatch(i->i.startsWith("CONFLICTING_XML_INCLUDE")));assertTrue(r.issues().stream().anyMatch(i->i.startsWith("DUPLICATE_ADDON")));
    }
    @Test void sourceProvenSubclassReplacesBaseAndCyclesAndMissingRemainPartial() {
        var files=Map.of("resources/samples/root.xml",b(xml(addon("samples.base.Base","<configFile>samples/base.cfg</configFile>")+addon("samples.local.Sub","<configFile>samples/sub.cfg</configFile>"))),
                "resources/samples/sub.cfg",b("includeConfig=samples/sub.cfg, lucy/missing.cfg\nFactory=samples.local.Factory"));
        var r=new LucyConfigurationResolver(files,Map.of("samples.local.Sub",Set.of("samples.base.Base"))).resolve(List.of(new SampleJavaConfigurationReferences.Resource("samples/root.xml","addons",1)));
        assertFalse(r.classes().stream().anyMatch(c->c.name().equals("samples.base.Base")));assertFalse(r.resources().contains("resources/samples/base.cfg"));
        assertTrue(r.issues().stream().anyMatch(i->i.startsWith("CONFIGURATION_CYCLE")));assertTrue(r.issues().stream().anyMatch(i->i.contains("resources/lucy/missing.cfg")));
    }
    @Test void hostileXmlNamespacesAndEscapingResourcesReject() {
        for(String text:List.of("<!DOCTYPE x SYSTEM 'file:///secret'><x/>","<!DOCTYPE x [<!ENTITY e SYSTEM 'https://example.com'>]><x/>","<addonConfiguration xmlns='evil'/>"))
            assertThrows(IllegalArgumentException.class,()->LucyConfigurationResolver.validate(Map.of("resources/samples/unused.xml",b(text))));
        assertThrows(IllegalArgumentException.class,()->LucyConfigurationResolver.validate(Map.of("resources/samples/unused.xml",("<!DOCTYPE x SYSTEM 'file:///secret'><x/>").getBytes(StandardCharsets.UTF_16))));
        assertThrows(IllegalArgumentException.class,()->LucyConfigurationResolver.validate(Map.of("resources/samples/unused.xml",("<?xml version=\"1.0\" encoding=\"UTF-16LE\"?><!DOCTYPE x SYSTEM 'file:///secret'><x/>").getBytes(StandardCharsets.UTF_16LE))));
        LucyConfigurationResolver.validate(Map.of("resources/samples/comment.xml",b("<x><!-- <!DOCTYPE harmless> --></x>")));
        for(String name:List.of("../escape.xml","/escape.xml","C:/escape.xml"))
            assertThrows(IllegalArgumentException.class,()->resolve(Map.of("resources/samples/root.xml",b(xml("<include>"+name+"</include>")))));
    }
    @Test void depthAndExpansionLimitsRejectAndMalformedBranchesRemainPartial() {
        var files=new TreeMap<String,byte[]>();for(int i=0;i<66;i++)files.put("resources/samples/"+(i==0?"root":i)+".xml",b(xml("<include>samples/"+(i+1)+".xml</include>")));
        assertThrows(IllegalArgumentException.class,()->resolve(files));
        assertTrue(resolve(Map.of("resources/samples/root.xml",b("<addonConfiguration>"))).issues().stream().anyMatch(i->i.startsWith("MALFORMED_CONFIGURATION_XML")));
    }

    @Test void conflictingSourceProvenSiblingReplacementsWithholdBothBranches() {
        var files=Map.of("resources/samples/root.xml",b(xml(addon("samples.a.A","")+addon("samples.b.B","")+addon("samples.base.Base",""))));
        var result=new LucyConfigurationResolver(files,Map.of("samples.a.A",Set.of("samples.base.Base"),"samples.b.B",Set.of("samples.base.Base")))
                .resolve(List.of(new SampleJavaConfigurationReferences.Resource("samples/root.xml","addons",1)));
        assertTrue(result.classes().isEmpty());assertTrue(result.issues().stream().anyMatch(i->i.startsWith("CONFLICTING_SUBCLASS")));
    }

    @Test void longSourceInheritanceRejectsAtFiniteDepthBeforeStackExhaustion() {
        var parents=new TreeMap<String,Set<String>>();for(int i=0;i<1000;i++)parents.put("samples.type.T"+i,Set.of("samples.type.T"+(i+1)));
        var files=Map.of("resources/samples/root.xml",b(xml(addon("samples.type.T0","")+addon("samples.type.Unrelated",""))));
        assertThrows(IllegalArgumentException.class,()->new LucyConfigurationResolver(files,parents).resolve(List.of(new SampleJavaConfigurationReferences.Resource("samples/root.xml","addons",1))));
    }

    @Test void unrelatedAddonsMayShareAnUnconfiguredAbstractSuperclass() {
        var files=Map.of("resources/samples/root.xml",b(xml(addon("samples.a.A","")+addon("samples.b.B",""))));
        var result=new LucyConfigurationResolver(files,Map.of("samples.a.A",Set.of("sdk.AbstractAddOn"),"samples.b.B",Set.of("sdk.AbstractAddOn")))
                .resolve(List.of(new SampleJavaConfigurationReferences.Resource("samples/root.xml","addons",1)));
        assertEquals(2,result.classes().size());assertTrue(result.issues().stream().noneMatch(i->i.startsWith("CONFLICTING_SUBCLASS")));
    }

    @Test void indirectSiblingReplacementsWithholdBothClassesAndTheirConfigurationBranches() {
        var files=Map.of("resources/samples/root.xml",b(xml(addon("samples.a.A","<configFile>samples/a.cfg</configFile>")
                +addon("samples.b.B","<configFile>samples/b.cfg</configFile>")+addon("samples.base.Base","<configFile>samples/base.cfg</configFile>"))),
                "resources/samples/a.cfg",b("Factory=samples.a.Factory"),"resources/samples/b.cfg",b("Factory=samples.b.Factory"),"resources/samples/base.cfg",b("Factory=samples.base.Factory"));
        var parents=Map.of("samples.a.A",Set.of("samples.x.X"),"samples.x.X",Set.of("samples.base.Base"),
                "samples.b.B",Set.of("samples.y.Y"),"samples.y.Y",Set.of("samples.base.Base"));
        var result=new LucyConfigurationResolver(files,parents).resolve(List.of(new SampleJavaConfigurationReferences.Resource("samples/root.xml","addons",1)));
        assertTrue(result.classes().isEmpty());assertEquals(Set.of("resources/samples/root.xml"),result.resources());
        assertTrue(result.issues().stream().anyMatch(i->i.startsWith("CONFLICTING_SUBCLASS")));
    }
}
