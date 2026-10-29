package com.luciadmcp.knowledge.retrieval;

import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.catalog.sqlite.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.luciadmcp.knowledge.domain.ExactSymbolResult.Proof.*;

class ExactSymbolResolverTest {
    @TempDir Path temp;
    private static final String SDK="2023.5", BUILD="b-"+"1".repeat(64);
    private Path catalog() {
        Path path=temp.resolve("source.sqlite");
        try(var store=new SqliteCatalogStore(path);var edges=new SqliteRelationshipStore(path)) {
            store.bindManifest(new IndexManifest(BUILD,SDK,"synthetic"));
            for(String owner:List.of("alpha.Widget","beta.Widget")) {
                put(store,owner,"TYPE",owner,"Widget","");
                for(String param:List.of("int","java.lang.String")) {
                    put(store,owner+"#Widget("+param+")","CONSTRUCTOR",owner,"Widget","ctor-"+param);
                    put(store,owner+"#map("+param+")","METHOD",owner,"map","map-"+param);
                }
            }
            put(store,"alpha.Widget#accept(java.util.List)","METHOD","alpha.Widget","accept","");
            put(store,"alpha.Widget#only(int)","METHOD","alpha.Widget","only","only-int");
        }
        return path;
    }
    private static void put(CatalogStore store,String key,String kind,String owner,String simple,String anchor) {
        store.put(new CatalogRecord(SDK,key,kind,owner,simple,owner.replace('.','/')+".html",anchor));
    }
    private static ExactSymbolQuery query(String text,boolean aliases,int page,int candidates,int work,Optional<String> source,Optional<String> build,Optional<String> target) {
        return new ExactSymbolQuery(text,aliases,page,candidates,work,source,build,target);
    }
    private static ExactSymbolQuery page(String text,int size) {
        return query(text,true,size,1000,5000,Optional.empty(),Optional.empty(),Optional.empty());
    }
    @Test void canonicalIdentityProvenanceAndReopenNeverMutateCatalog() throws Exception {
        Path path=catalog();
        Map<String,String> ids=new TreeMap<>(); List<String> keys;
        try(var store=new SqliteCatalogStore(path)) { for(var r:store.allRecords())ids.put(r.record().canonicalKey(),r.recordId()); keys=List.copyOf(ids.keySet()); }
        byte[] before=Files.readAllBytes(path);
        for(int reopen=0;reopen<2;reopen++)try(var source=new SqliteSymbolSource(path)) {
            var resolver=new ExactSymbolResolver(source);
            for(String key:keys) {
                var result=resolver.resolve(new ExactSymbolQuery(key));
                assertEquals(EXACT,result.proof(),key);assertEquals(1,result.matches().size());
                var actual=result.matches().getFirst();
                assertEquals(SDK,actual.source().sdkVersion());assertEquals(BUILD,actual.source().buildId());
                assertEquals(SDK,actual.symbol().sdkVersion());assertEquals("canonical",actual.matchedBy());
                assertEquals(ids.get(key),actual.recordId());
                assertTrue(actual.locator().relativePath().endsWith("Widget.html"));
                if(key.endsWith("#accept(java.util.List)"))assertTrue(actual.locator().anchor().isEmpty());
            }
        }
        assertArrayEquals(before,Files.readAllBytes(path));
    }
    @Test void aliasesOverloadsAndLimitOnePreserveAllAmbiguity() {
        try(var source=new SqliteSymbolSource(catalog())) {
            var resolver=new ExactSymbolResolver(source);
            for(String q:List.of("Widget","Widget.map","alpha.Widget#map","alpha.Widget.Widget")) {
                var all=resolver.resolve(page(q,50));var limited=resolver.resolve(page(q,1));
                assertEquals(AMBIGUOUS,all.proof(),q);assertEquals(AMBIGUOUS,limited.proof(),q);
                assertEquals(all.candidatesMatched(),limited.candidatesMatched());assertEquals(1,limited.matches().size());
                assertTrue(limited.truncated());assertTrue(limited.complete());
                assertEquals(all.matches().stream().map(ExactSymbolResult.Match::recordId).sorted().toList(),all.matches().stream().map(ExactSymbolResult.Match::recordId).toList());
            }
            assertEquals(EXACT,resolver.resolve(page("alpha.Widget.map(String)",10)).proof());
            assertEquals(EXACT,resolver.resolve(page("alpha.Widget#accept(java.util.List<java.lang.String>)",10)).proof());
            assertEquals(INCOMPLETE_EVIDENCE,resolver.resolve(page("alpha.Widget.only",10)).proof());
            assertEquals(UNKNOWN_IN_SCOPE,resolver.resolve(query("Widget",false,10,1000,5000,Optional.empty(),Optional.empty(),Optional.empty())).proof());
            for(String absent:List.of("ALPHA.Widget","gamma.Widget#map(int)","map(int)","alpha.Missing"))assertEquals(UNKNOWN_IN_SCOPE,resolver.resolve(page(absent,10)).proof(),absent);
        }
    }
    @Test void sameNameMethodAndConstructorSharePublicAliasButKeepCanonicalIdentity() {
        Path path=catalog();
        String constructor="alpha.Collision#Collision(int)",method="alpha.Collision#method:Collision(int)";
        Map<String,String> ids=new HashMap<>();
        try(var catalog=new SqliteCatalogStore(path)) {
            put(catalog,constructor,"CONSTRUCTOR","alpha.Collision","Collision","constructor-int");
            put(catalog,method,"METHOD","alpha.Collision","Collision","method-int");
            put(catalog,"alpha.Collision#method:Collision(java.lang.String)","METHOD","alpha.Collision","Collision","method-string");
            for(String key:List.of(constructor,method))ids.put(key,catalog.findByKey(SDK,key).orElseThrow().recordId());
        }
        assertNotEquals(ids.get(constructor),ids.get(method));
        try(var source=new SqliteSymbolSource(path)) {
            var resolver=new ExactSymbolResolver(source);
            for(String key:List.of(constructor,method)) {
                var result=resolver.resolve(new ExactSymbolQuery(key));
                assertEquals(EXACT,result.proof());assertEquals(ids.get(key),result.matches().getFirst().recordId());
            }
            for(String alias:List.of("Collision.Collision(int)","alpha.Collision.Collision(int)","Collision#Collision(int)")) {
                var all=resolver.resolve(page(alias,50));var limited=resolver.resolve(page(alias,1));
                assertEquals(AMBIGUOUS,all.proof(),alias);assertEquals(2,all.candidatesMatched());
                assertEquals(Set.copyOf(ids.values()),new HashSet<>(all.matches().stream().map(ExactSymbolResult.Match::recordId).toList()));
                assertEquals(AMBIGUOUS,limited.proof(),alias);assertEquals(2,limited.candidatesMatched());
                assertEquals(1,limited.matches().size());assertTrue(limited.truncated());
            }
            // Parameter slicing must use the member name, not the offset of the prefixed key ("method:").
            var string=resolver.resolve(page("Collision.Collision(String)",10));
            assertEquals(EXACT,string.proof());assertEquals("method-string",string.matches().getFirst().locator().anchor().orElseThrow());
            assertEquals(UNKNOWN_IN_SCOPE,resolver.resolve(page("Collision.Collision(long)",10)).proof());
        }
    }
    @Test void nestedTypesAndQualifiedParametersResolveAsJavaSourceWritesThem() {
        Path path=catalog();
        // Shapes taken from real Javadoc keys: nested owners, pages named Outer.Inner.html, short stored parameter types.
        try(var store=new SqliteCatalogStore(path)) {
            for(var r:List.of(
                    new String[]{"p.Outer","TYPE","p.Outer","Outer","p/Outer.html"},
                    new String[]{"p.Outer.Builder","TYPE","p.Outer.Builder","Builder","p/Outer.Builder.html"},
                    new String[]{"p.Outer.Builder#size(double)","METHOD","p.Outer.Builder","size","p/Outer.Builder.html"},
                    new String[]{"p.Outer.Builder#icon(Icon)","METHOD","p.Outer.Builder","icon","p/Outer.Builder.html"},
                    new String[]{"p.Outer.Builder#mode(Outer.Mode)","METHOD","p.Outer.Builder","mode","p/Outer.Builder.html"},
                    new String[]{"p.Outer.Builder#build()","METHOD","p.Outer.Builder","build","p/Outer.Builder.html"},
                    new String[]{"p.Outer.Builder#sizes(double[])","METHOD","p.Outer.Builder","sizes","p/Outer.Builder.html"},
                    new String[]{"p.Outer.Builder#icons(Icon[])","METHOD","p.Outer.Builder","icons","p/Outer.Builder.html"},
                    new String[]{"p.Outer.Mode","TYPE","p.Outer.Mode","Mode","p/Outer.Mode.html"},
                    new String[]{"p.Outer.Mode#WORLD","ENUM_CONSTANT","p.Outer.Mode","WORLD","p/Outer.Mode.html"},
                    new String[]{"p.Other.Builder","TYPE","p.Other.Builder","Builder","p/Other.Builder.html"},
                    new String[]{"p.Other.Builder#size(double)","METHOD","p.Other.Builder","size","p/Other.Builder.html"},
                    new String[]{"q.Gadget#take(a.X)","METHOD","q.Gadget","take","q/Gadget.html"},
                    new String[]{"q.Gadget#take(b.X)","METHOD","q.Gadget","take","q/Gadget.html"}))
                store.put(new CatalogRecord(SDK,r[0],r[1],r[2],r[3],r[4],""));
        }
        Map<String,String> ids=new HashMap<>();
        try(var store=new SqliteCatalogStore(path)) { for(var r:store.allRecords())ids.put(r.record().canonicalKey(),r.recordId()); }
        try(var source=new SqliteSymbolSource(path)) {
            var resolver=new ExactSymbolResolver(source);
            Map<String,String> expected=new LinkedHashMap<>();
            for(String q:List.of("Outer.Builder","Outer$Builder","p.Outer$Builder"))expected.put(q,"p.Outer.Builder");
            expected.put("Outer.Mode","p.Outer.Mode");
            for(String q:List.of("Outer.Builder#size(double)","Outer.Builder.size(double)","Outer$Builder#size(double)","p.Outer$Builder#size(double)"))expected.put(q,"p.Outer.Builder#size(double)");
            for(String q:List.of("Outer.Builder#icon(Icon)","p.Outer.Builder#icon(q.Icon)","Outer.Builder#icon(com.example.Icon)"))expected.put(q,"p.Outer.Builder#icon(Icon)");
            for(String q:List.of("Outer.Builder#mode(Mode)","Outer.Builder#mode(Outer.Mode)","p.Outer.Builder#mode(p.Outer.Mode)","Outer.Builder#mode(p.Outer$Mode)"))expected.put(q,"p.Outer.Builder#mode(Outer.Mode)");
            for(String q:List.of("Outer.Mode#WORLD","Outer.Mode.WORLD","Outer$Mode#WORLD"))expected.put(q,"p.Outer.Mode#WORLD");
            expected.put("Outer.Builder#build()","p.Outer.Builder#build()");
            for(String q:List.of("Outer.Builder#sizes(double...)","Outer.Builder#sizes(double[])"))expected.put(q,"p.Outer.Builder#sizes(double[])");
            for(String q:List.of("Outer.Builder#icons(Icon...)","Outer.Builder#icons(com.example.Icon[])"))expected.put(q,"p.Outer.Builder#icons(Icon[])");
            expected.put("Gadget#take(a.X)","q.Gadget#take(a.X)");
            expected.put("q.Gadget#take(b.X)","q.Gadget#take(b.X)");
            for(var e:expected.entrySet()) {
                var result=resolver.resolve(page(e.getKey(),10));
                assertEquals(EXACT,result.proof(),e.getKey());
                assertEquals(ids.get(e.getValue()),result.matches().getFirst().recordId(),e.getKey());
            }
            var nested=resolver.resolve(page("Outer$Builder#size(double)",10)).matches().getFirst();
            assertEquals("alias",nested.matchedBy());assertEquals("p/Outer.Builder.html",nested.locator().relativePath());
            assertEquals(UNKNOWN_IN_SCOPE,resolver.resolve(query("Outer$Builder",false,10,1000,5000,Optional.empty(),Optional.empty(),Optional.empty())).proof());
            for(String q:List.of("Builder","Builder#size(double)","Builder.size","Gadget#take(X)","Gadget#take"))
                assertEquals(AMBIGUOUS,resolver.resolve(page(q,10)).proof(),q);
            for(String q:List.of("outer.Builder","uter.Builder","Inner.Builder","p.Builder","p.Builder#size(double)",
                    "Outer.Builder#build(x.)","Outer.Builder#build(.)","Outer.Builder#size(.double)","Outer.Builder#size(x..double)","Outer.Builder#size(1x.double)","Outer.Builder#size(int)","Outer.Builder#size(double,double)","Gadget#take(c.X)","Gadget#take(ab.X)"))
                assertEquals(UNKNOWN_IN_SCOPE,resolver.resolve(page(q,10)).proof(),q);
        }
    }
    @Test void targetContextAndExplicitSourceFiltersAreIndependent() {
        try(var source=new SqliteSymbolSource(catalog())) {
            var resolver=new ExactSymbolResolver(source);var ordinary=resolver.resolve(new ExactSymbolQuery("alpha.Widget"));
            var target=resolver.resolve(query("alpha.Widget",true,10,1000,5000,Optional.of(SDK),Optional.of(BUILD),Optional.of("2023.1")));
            assertEquals(ordinary.matches(),target.matches());assertEquals(ordinary.proof(),target.proof());assertEquals(Optional.of("2023.1"),target.targetSdkVersion());
            assertEquals(SymbolSourceException.Code.UNKNOWN_SDK,assertThrows(SymbolSourceException.class,()->resolver.resolve(query("alpha.Widget",true,10,1000,5000,Optional.of("2023.1"),Optional.empty(),Optional.empty()))).code());
            assertEquals(SymbolSourceException.Code.BUILD_UNAVAILABLE,assertThrows(SymbolSourceException.class,()->resolver.resolve(query("alpha.Widget",true,10,1000,5000,Optional.empty(),Optional.of("other"),Optional.empty()))).code());
        }
    }
    @Test void candidateAndWorkExhaustionCannotProveUniqueOrAbsence() {
        try(var source=new SqliteSymbolSource(catalog())) {
            var resolver=new ExactSymbolResolver(source);
            var limited=resolver.resolve(query("Widget",true,1,1,5000,Optional.empty(),Optional.empty(),Optional.empty()));
            assertEquals(INCOMPLETE_EVIDENCE,limited.proof());assertFalse(limited.complete());
            var noWork=resolver.resolve(query("missing",true,1,1000,1,Optional.empty(),Optional.empty(),Optional.empty()));
            assertEquals(INCOMPLETE_EVIDENCE,noWork.proof());assertEquals(1,noWork.workCharged());
            assertEquals(EXACT,resolver.resolve(query("alpha.Widget",true,1,1,1,Optional.empty(),Optional.empty(),Optional.empty())).proof());
        }
    }
    @Test void oversizedCitationDoesNotProduceUnboundedResultOrFalseExact() {
        Path path=catalog();
        try(var catalog=new SqliteCatalogStore(path)) {
            catalog.put(new CatalogRecord(SDK,"large.Widget","TYPE","large.Widget","Widget","x".repeat(200000)+".html",""));
        }
        try(var source=new SqliteSymbolSource(path)) {
            var result=new ExactSymbolResolver(source).resolve(new ExactSymbolQuery("large.Widget"));
            assertEquals(INCOMPLETE_EVIDENCE,result.proof());assertTrue(result.matches().isEmpty());
            assertTrue(result.truncated());assertEquals(1,result.candidatesMatched());
        }
    }
    @Test void invalidQueriesAndUtf8BytesRejectedBeforeReading() {
        for(String text:List.of(""," ","a\n","x".repeat(2049),"é".repeat(1025),"\uD800"))assertThrows(IllegalArgumentException.class,()->new ExactSymbolQuery(text));
        assertDoesNotThrow(()->new ExactSymbolQuery("é".repeat(1024)));
        assertDoesNotThrow(()->new ExactSymbolQuery("😀".repeat(512)));
        assertThrows(IllegalArgumentException.class,()->page("Widget",51));
    }
}




