package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.cli.CliMain;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AnalysisStatusCommandTest {
    private static final String RECIPE="status recipe\n";
    @TempDir Path temp;
    private Path recipe;

    @BeforeEach void recipe() throws IOException { recipe=Files.writeString(temp.resolve("recipe.txt"),RECIPE); }

    private AnalysisLedger.Ledger status(ContextSnapshotStore store,Path candidates,String model) {
        return new AnalysisLedger().status(store.directory(),candidates,recipe,"rubric",model);
    }
    private static Map<String,String> statuses(AnalysisLedger.Ledger ledger) {
        return ledger.units().stream().collect(Collectors.toMap(AnalysisLedger.Entry::label,AnalysisLedger.Entry::status,(a,b)->a,TreeMap::new));
    }
    private static Path check(ContextSnapshotStore store,Path candidate) throws IOException {
        try(var catalog=RubricSupport.catalog()) { RubricSupport.check(store,candidate,catalog); }return candidate;
    }

    @Test void coveredMissingAndStaleCountsAreTruthfulAndReanalysisIsScopedToTheChangedUnit() throws Exception {
        var store=RubricSupport.prepare(temp.resolve("contexts"));
        Path candidates=temp.resolve("work/candidates");
        assertEquals(Map.of("COVERED",0,"STALE",0,"MISSING",4),status(store,candidates,"unknown").counts(),"no candidates yet: everything is missing");

        // Analyze only the route application; an unchecked candidate covers nothing until it is graded.
        Path routes=RubricSupport.accept(store,c->c.get("id").asText().startsWith("routes-"),temp.resolve("work"),"unknown",RECIPE);
        var unchecked=status(store,candidates,"unknown");
        assertEquals(1,unchecked.unchecked());assertEquals(4,unchecked.counts().get("MISSING"));
        check(store,routes);
        var first=status(store,candidates,"unknown");
        assertEquals(Map.of("apps/routes","COVERED","apps/tracks","MISSING","layers-deck.md","MISSING","styling-article.html","MISSING"),statuses(first));
        assertEquals(Map.of("COVERED",1,"STALE",0,"MISSING",3),first.counts());assertEquals(0,first.unchecked());
        // Rerunning is a pure read: identical ledger, no files written.
        Set<Path> before;try(var files=Files.list(candidates)) { before=files.collect(Collectors.toSet()); }
        assertEquals(first,status(store,candidates,"unknown"));
        try(var files=Files.list(candidates)) { assertEquals(before,files.collect(Collectors.toSet())); }

        // A package whose only claims are withheld or incomplete covers nothing.
        Path weak=RubricSupport.accept(store,c->Set.of("foreign-mention","usage-without-mention").contains(c.get("id").asText()),temp.resolve("work"),"unknown",RECIPE);
        check(store,weak);
        assertEquals("MISSING",statuses(status(store,candidates,"unknown")).get("apps/tracks"));

        // Model or recipe changes make covered units stale, with the reason named.
        var model=status(store,candidates,"other-model");
        var routeEntry=model.units().stream().filter(e->e.label().equals("apps/routes")).findFirst().orElseThrow();
        assertEquals("STALE",routeEntry.status());assertEquals(List.of("MODEL_CHANGED"),routeEntry.reasons());
        Files.writeString(recipe,"changed recipe\n");
        assertEquals(List.of("RECIPE_CHANGED"),status(store,candidates,"unknown").units().stream().filter(e->e.status().equals("STALE")).findFirst().orElseThrow().reasons());
        Files.writeString(recipe,RECIPE);

        // Changing one route source: only that application becomes stale against the reprepared bundle.
        Path changed=Files.createDirectories(temp.resolve("changed"));
        CheckAnalysisCommandTest.copyTree(RubricSupport.rubric().resolve("samples"),changed);
        Path factory=changed.resolve("apps/routes/RouteLayerFactory.java");Files.writeString(factory,Files.readString(factory)+"// revised\n");
        var newer=RubricSupport.prepare(changed,RubricSupport.rubric().resolve("guides"),temp.resolve("contexts"),RubricSupport.SDK);
        assertNotEquals(store.context().digest(),newer.context().digest());
        var stale=status(newer,candidates,"unknown");
        var entry=stale.units().stream().filter(e->e.label().equals("apps/routes")).findFirst().orElseThrow();
        assertEquals("STALE",entry.status());assertEquals(List.of("SOURCES_CHANGED"),entry.reasons());
        assertEquals(Map.of("COVERED",0,"STALE",1,"MISSING",3),stale.counts());
        // The stale entry lists exactly the unit's sources for a scoped reanalysis.
        assertEquals(2,entry.sourceIds().size());

        Path again=RubricSupport.accept(newer,c->c.get("id").asText().startsWith("routes-"),temp.resolve("work"),"unknown",RECIPE);
        check(newer,again);
        assertEquals(Map.of("COVERED",1,"STALE",0,"MISSING",3),status(newer,candidates,"unknown").counts());
    }

    @Test void cliPrintsUnitsAndCountsOrJsonAndRejectsBadOptions() throws Exception {
        var store=RubricSupport.prepare(temp.resolve("contexts"));
        check(store,RubricSupport.accept(store,c->!c.get("forged").asBoolean(),temp.resolve("work"),"unknown",RECIPE));
        String[] base={"analysis-status","--context",store.directory().toString(),"--candidates",temp.resolve("work/candidates").toString(),
                "--recipe",recipe.toString(),"--provider","rubric","--model","unknown"};
        var out=new ByteArrayOutputStream();var err=new ByteArrayOutputStream();
        assertEquals(0,CliMain.run(base,new PrintStream(out),new PrintStream(err)),err.toString());
        var lines=out.toString(StandardCharsets.UTF_8).lines().toList();
        assertEquals("covered=4 stale=0 missing=0 unchecked=0",lines.getLast());
        assertEquals(4,lines.stream().filter(l->l.startsWith("COVERED ")).count());
        var json=new ByteArrayOutputStream();var withFormat=Arrays.copyOf(base,base.length+2);withFormat[base.length]="--format";withFormat[base.length+1]="json";
        assertEquals(0,CliMain.run(withFormat,new PrintStream(json),System.err));
        var node=RubricSupport.JSON.readTree(json.toByteArray());
        assertEquals("analysis-status/1",node.get("version").asText());assertEquals(4,node.get("counts").get("COVERED").asInt());
        for(String[] bad:List.of(new String[]{"analysis-status"},Arrays.copyOf(base,base.length-2),
                new String[]{"analysis-status","--context","x","--candidates","y","--recipe","z","--provider","p","--model","m","--format","xml"},
                new String[]{"analysis-status","--context",store.directory().toString(),"--candidates","y","--recipe",temp.resolve("absent").toString(),"--provider","p","--model","m"})) {
            var e=new ByteArrayOutputStream();
            assertEquals(2,CliMain.run(bad,new PrintStream(new ByteArrayOutputStream()),new PrintStream(e)));
            assertFalse(e.toString().contains(temp.toString()),e.toString());
        }
    }
}
