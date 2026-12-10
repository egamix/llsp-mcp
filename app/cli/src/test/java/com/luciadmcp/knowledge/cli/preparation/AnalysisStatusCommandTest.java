package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.cli.CliMain;
import com.luciadmcp.knowledge.domain.AnalysisPackage;
import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.domain.PreparationContext;
import com.luciadmcp.knowledge.ingest.examples.ContextPreparationService;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AnalysisStatusCommandTest {
    private static final String RECIPE="status recipe\n";
    private static final String ROUTES="apps/routes",TRACKS="apps/tracks";
    private static final String DECK_TITLE="layers-deck.md :: Demo layers",CREATING=DECK_TITLE+" > Creating a layer",PREREQUISITES=DECK_TITLE+" > Prerequisites";
    private static final String ARTICLE="styling-article.html :: Styling demo layers",ICONS=ARTICLE+" > Icon styles",LINES=ARTICLE+" > Line styles";
    private static final Set<String> ALL=Set.of(ROUTES,TRACKS,DECK_TITLE,CREATING,PREREQUISITES,ARTICLE,ICONS,LINES);
    @TempDir Path temp;
    private Path recipe;
    private int work;

    @BeforeEach void recipe() throws IOException { recipe=Files.writeString(temp.resolve("recipe.txt"),RECIPE); }

    private AnalysisLedger.Ledger status(ContextSnapshotStore store,String model) {
        return new AnalysisLedger().status(store.directory(),temp.resolve("candidates"),recipe,"rubric",model);
    }
    private static Map<String,String> statuses(AnalysisLedger.Ledger ledger) {
        return ledger.units().stream().collect(Collectors.toMap(AnalysisLedger.Entry::label,AnalysisLedger.Entry::status,(a,b)->a,TreeMap::new));
    }
    private static Map<String,String> expect(String status,String... labels) {
        var out=new TreeMap<String,String>();for(String l:ALL)out.put(l,"MISSING");for(String l:labels)out.put(l,status);return out;
    }
    private static AnalysisLedger.Entry entry(AnalysisLedger.Ledger ledger,String label) {
        return ledger.units().stream().filter(e->e.label().equals(label)).findFirst().orElseThrow(()->new AssertionError(label));
    }
    private static Predicate<JsonNode> ids(String... ids) { var set=Set.of(ids);return c->set.contains(c.get("id").asText()); }
    /** Accepts the chosen cases into the shared candidate directory (each draft in its own work folder), unchecked. */
    private Path accept(ContextSnapshotStore store,Predicate<JsonNode> include,String model,List<String> selection) throws IOException {
        Path dir=temp.resolve("work-"+(work++));
        Path candidate=RubricSupport.accept(store,include,dir,model,RECIPE,selection);
        Path target=Files.createDirectories(temp.resolve("candidates")).resolve(candidate.getFileName().toString());
        if(!Files.exists(target))Files.copy(candidate,target);
        return target;
    }
    private static Path check(ContextSnapshotStore store,Path candidate) throws IOException {
        try(var catalog=RubricSupport.catalog()) { RubricSupport.check(store,candidate,catalog); }return candidate;
    }
    private ContextSnapshotStore reprepare(String name,String file,String find,String replace) throws IOException {
        Path samples=Files.createDirectories(temp.resolve(name+"/samples")),guides=Files.createDirectories(temp.resolve(name+"/guides"));
        CheckAnalysisCommandTest.copyTree(RubricSupport.rubric().resolve("samples"),samples);
        CheckAnalysisCommandTest.copyTree(RubricSupport.rubric().resolve("guides"),guides);
        Path target=temp.resolve(name).resolve(file);String text=Files.readString(target);
        assertTrue(text.contains(find),file);Files.writeString(target,text.replace(find,replace));
        return RubricSupport.prepare(samples,guides,temp.resolve("contexts"),RubricSupport.SDK);
    }

    @Test void aChangedSourceMarksTheTopicAboveAndTheRelationsOfItsClaimStale() throws Exception {
        var store=RubricSupport.prepare(temp.resolve("contexts"));
        Path analysis=accept(store,ids("routes-interaction","tracks-application","layer-builder-concept","deck-procedure"),"unknown",null);
        // A topic over two claims, and a relation between them stated by a third (Story 3.14).
        Path groups=Files.write(temp.resolve("idea-groups.json"),ContextSnapshotStore.bytes(new IdeaGroups(IdeaGroups.VERSION,List.of(),
                List.of(new IdeaGroups.Topic("layer-builder-concept",List.of("routes-interaction","tracks-application"))),
                List.of(new IdeaGroups.Relation("deck-procedure","tracks-application","routes-interaction",IdeaGroups.Kind.USED_WITH)))));
        java.util.function.Function<ContextSnapshotStore,Map<String,String>> claims=s->new AnalysisLedger()
                .status(s.directory(),temp.resolve("candidates"),recipe,"rubric","unknown",analysis,groups).claims().stream()
                .collect(Collectors.toMap(AnalysisLedger.ClaimEntry::claim,c->c.kind()+" "+c.status()+" "+c.reasons(),(a,b)->a,TreeMap::new));
        assertEquals(Map.of("layer-builder-concept","TOPIC COVERED []","routes-interaction","IDEA COVERED []",
                "tracks-application","IDEA COVERED []","deck-procedure","RELATION COVERED []"),claims.apply(store));
        // The shared helper only routes-interaction cites changes: its topic and the relation to it follow.
        var helper=reprepare("helper","samples/helpers/ViewSupport.java","0x202020","0x303030");
        assertEquals(Map.of("layer-builder-concept","TOPIC STALE [BELOW_STALE]","routes-interaction","IDEA STALE [SOURCES_CHANGED]",
                "tracks-application","IDEA COVERED []","deck-procedure","RELATION STALE [END_STALE]"),claims.apply(helper));
        // Without the options the ledger is unchanged; one option alone is refused.
        assertTrue(status(helper,"unknown").claims().isEmpty());
        var err=new ByteArrayOutputStream();
        assertNotEquals(0,CliMain.run(new String[]{"analysis-status","--context",helper.directory().toString(),"--candidates",temp.resolve("candidates").toString(),
                "--recipe",recipe.toString(),"--provider","rubric","--model","unknown","--groups",groups.toString()},new PrintStream(new ByteArrayOutputStream()),new PrintStream(err)));
        var out=new ByteArrayOutputStream();
        assertEquals(0,CliMain.run(new String[]{"analysis-status","--context",helper.directory().toString(),"--candidates",temp.resolve("candidates").toString(),
                "--recipe",recipe.toString(),"--provider","rubric","--model","unknown","--analysis",analysis.toString(),"--groups",groups.toString()},
                new PrintStream(out),new PrintStream(err)),err.toString());
        assertTrue(out.toString(StandardCharsets.UTF_8).contains("STALE TOPIC layer-builder-concept BELOW_STALE"),out.toString(StandardCharsets.UTF_8));
    }

    @Test void applicationsNeedAnApplicationClaimAndGuideSectionsAreCoveredOneByOne() throws Exception {
        var store=RubricSupport.prepare(temp.resolve("contexts"));
        var empty=status(store,"unknown");
        assertEquals(expect("COVERED"),statuses(empty),"no candidates yet: every application and guide section is missing");
        assertEquals(Map.of("COVERED",0,"STALE",0,"MISSING",8),empty.counts());
        var creating=entry(empty,CREATING);
        assertEquals("GUIDE_SECTION",creating.kind());assertNotNull(creating.first());assertTrue(creating.first()<=17 && creating.last()>=15,creating.toString());

        // A deck-only package covers only the one section its grounded claim cites; applications stay missing.
        Path deck=accept(store,ids("deck-procedure"),"unknown",null);
        assertEquals(1,status(store,"unknown").unchecked(),"an unchecked candidate covers nothing");
        check(store,deck);
        assertEquals(expect("COVERED",CREATING),statuses(status(store,"unknown")));

        // Concept, component and interaction claims citing an application do not cover it without an application claim.
        check(store,accept(store,ids("layer-builder-concept","routes-components","routes-interaction"),"unknown",null));
        assertEquals(expect("COVERED",CREATING),statuses(status(store,"unknown")));
        // A withheld application claim (misattributed member) covers nothing either.
        check(store,accept(store,ids("misattributed-application","mixed-applications"),"unknown",null));
        assertEquals("MISSING",statuses(status(store,"unknown")).get(ROUTES));

        // The listed sources of a missing application (including its launch-script METADATA member), used as the selection,
        // accept a draft whose application claim cites the script and whose interaction cites the shared helper; once
        // graded, the application is covered.
        assertEquals("METADATA",RubricSupport.unit(store,"apps/routes/run-routes.sh").kind().name());
        var routes=entry(status(store,"unknown"),ROUTES);
        assertEquals(Set.of(RubricSupport.unit(store,"apps/routes/Main.java").id(),RubricSupport.unit(store,"apps/routes/RouteLayerFactory.java").id(),
                RubricSupport.unit(store,"apps/routes/run-routes.sh").id(),RubricSupport.unit(store,"helpers/ViewSupport.java").id()),Set.copyOf(routes.sourceIds()));
        check(store,accept(store,c->c.get("id").asText().startsWith("routes-"),"unknown",routes.sourceIds()));
        var covered=status(store,"unknown");
        assertEquals(expect("COVERED",ROUTES,CREATING),statuses(covered));
        assertEquals(0,covered.unchecked());

        // Rerunning is a pure read: identical ledger, no files written.
        Set<Path> before;try(var files=Files.list(temp.resolve("candidates"))) { before=files.collect(Collectors.toSet()); }
        assertEquals(covered,status(store,"unknown"));
        try(var files=Files.list(temp.resolve("candidates"))) { assertEquals(before,files.collect(Collectors.toSet())); }
    }

    @Test void citedSharedHelperOrGuideChangesMakeTheApplicationStaleAndListedSourcesReanalyze() throws Exception {
        var store=RubricSupport.prepare(temp.resolve("contexts"));
        // The routes explanation, its interaction through the shared helper and a concept linking the deck to its factory.
        check(store,accept(store,ids("routes-application","routes-components","routes-interaction","layer-builder-concept"),"unknown",null));
        assertEquals(expect("COVERED",ROUTES,CREATING),statuses(status(store,"unknown")));

        // Model or recipe changes make covered units stale, with the reason named.
        assertEquals(List.of("MODEL_CHANGED"),entry(status(store,"other-model"),ROUTES).reasons());
        Files.writeString(recipe,"changed recipe\n");
        assertEquals(List.of("RECIPE_CHANGED"),entry(status(store,"unknown"),ROUTES).reasons());
        Files.writeString(recipe,RECIPE);

        // Editing the cited shared helper: the application is stale; the deck section (whose claim does not cite it) is not.
        var helper=reprepare("helper","samples/helpers/ViewSupport.java","0x202020","0x303030");
        assertNotEquals(store.context().digest(),helper.context().digest());
        var afterHelper=status(helper,"unknown");
        assertEquals(Map.of("COVERED",1,"STALE",1,"MISSING",6),afterHelper.counts());
        var routes=entry(afterHelper,ROUTES);
        assertEquals("STALE",routes.status());assertEquals(List.of("SOURCES_CHANGED"),routes.reasons());
        assertEquals("COVERED",entry(afterHelper,CREATING).status());

        // Editing the cited deck: the application and the cited section are stale; uncited sections stay missing.
        var guide=reprepare("guide","guides/layers-deck.md","with addLayer.","with addLayer, then repaint.");
        var afterGuide=status(guide,"unknown");
        assertEquals(Map.of("COVERED",0,"STALE",2,"MISSING",6),afterGuide.counts());
        assertEquals(List.of("SOURCES_CHANGED"),entry(afterGuide,ROUTES).reasons());
        assertEquals(List.of("SOURCES_CHANGED"),entry(afterGuide,CREATING).reasons());
        assertEquals("MISSING",entry(afterGuide,PREREQUISITES).status());

        // Editing the application's launch-script METADATA member makes it stale too.
        var script=reprepare("script","samples/apps/routes/run-routes.sh","apps.routes.Main","apps.routes.Main --demo");
        var afterScript=status(script,"unknown");
        assertEquals(List.of("SOURCES_CHANGED"),entry(afterScript,ROUTES).reasons());
        assertEquals("COVERED",entry(afterScript,CREATING).status());

        // Editing another application leaves routes covered.
        var tracks=reprepare("tracks","samples/apps/tracks/TrackStyler.java","scale(1.5)","scale(2.5)");
        assertEquals(expect("COVERED",ROUTES,CREATING),statuses(status(tracks,"unknown")));

        // The stale unit lists members, shared helper and previously cited sources; that list is a valid selection for
        // reanalysing only this unit, including the interaction through the shared helper and the deck link.
        routes=entry(status(helper,"unknown"),ROUTES);
        var expected=new TreeSet<String>();
        for(String path:List.of("apps/routes/Main.java","apps/routes/RouteLayerFactory.java","apps/routes/run-routes.sh","helpers/ViewSupport.java","layers-deck.md"))
            expected.add(RubricSupport.unit(helper,path).id());
        assertEquals(List.copyOf(expected),routes.sourceIds());
        check(helper,accept(helper,ids("routes-application","routes-components","routes-interaction","layer-builder-concept"),"unknown",routes.sourceIds()));
        assertEquals(expect("COVERED",ROUTES,CREATING),statuses(status(helper,"unknown")));
    }

    @Test void aSharedOnlyLaunchRootCanBeCoveredAndTracksUncitedIndirectDependencies() throws Exception {
        String index="<index><sample main=\"samples.alpha.Main\"/><sample main=\"samples.beta.Main\"/></index>";
        var sources=Map.of(
                "index.xml",index,
                "src/samples/alpha/Main.java","package samples.alpha; import samples.beta.Main; class Main {}",
                "src/samples/beta/Main.java","package samples.beta; import samples.helper.Helper; class Main {}",
                "src/samples/beta/Peer.java","package samples.beta; class Peer {}",
                "src/samples/helper/Helper.java","package samples.helper; import samples.leaf.Leaf; class Helper {}",
                "src/samples/leaf/Leaf.java","package samples.leaf; import samples.helper.Helper; class Leaf {}");
        Path samples=writeSamples(sources);

        var store=prepareIndexed(samples);
        var beta=RubricSupport.unit(store,"src/samples/beta/Main.java");
        var leaf=RubricSupport.unit(store,"src/samples/leaf/Leaf.java");
        assertEquals(PreparationContext.Membership.SHARED,beta.membership());
        var missing=entry(status(store,"unknown"),"samples.beta.Main");
        assertEquals(PreparationContext.applicationId(RubricSupport.SDK,"src/samples/beta"),missing.unit());
        assertEquals("MISSING",missing.status());
        assertTrue(missing.sourceIds().containsAll(List.of(beta.id(),leaf.id())));
        var alpha=RubricSupport.unit(store,"src/samples/alpha/Main.java");
        saveApplicationClaim(store,alpha,beta);
        assertEquals(Map.of("samples.alpha.Main","COVERED","samples.beta.Main","MISSING"),statuses(status(store,"unknown")));
        saveApplicationClaim(store,beta);
        assertEquals("COVERED",entry(status(store,"unknown"),"samples.beta.Main").status());

        Files.writeString(samples.resolve("index.xml"),index.replace("</index>","<sample main=\"samples.beta.Peer\"/></index>"));
        var extraLauncher=entry(status(prepareIndexed(samples),"unknown"),"samples.beta.Main");
        assertEquals(missing.sourceIds(),extraLauncher.sourceIds());
        assertEquals(List.of("SOURCES_CHANGED"),extraLauncher.reasons());

        var helper=RubricSupport.unit(store,"src/samples/helper/Helper.java");
        Files.writeString(samples.resolve("index.xml"),index.replace("</index>","<sample main=\"samples.helper.Helper\"/></index>"));
        var secondRoot=prepareIndexed(samples);
        saveApplicationClaim(secondRoot,beta,helper);
        assertEquals("MISSING",entry(status(secondRoot,"unknown"),"samples.helper.Helper").status());
        Files.writeString(samples.resolve("index.xml"),index);

        var peer=RubricSupport.unit(store,"src/samples/beta/Peer.java");
        var legacyLinks=Map.of(alpha.path(),List.of(beta.id()),beta.path(),List.of(peer.id(),helper.id()));
        var oldStore=prepareLegacy(samples,legacyLinks);
        assertEquals("COVERED",entry(status(oldStore,"unknown"),"samples.beta.Main").status());

        Files.writeString(samples.resolve(leaf.path()),sources.get(leaf.path())+" // edited");
        var stale=entry(status(prepareIndexed(samples),"unknown"),"samples.beta.Main");
        assertEquals("STALE",stale.status());
        assertEquals(List.of("SOURCES_CHANGED"),stale.reasons());
        assertEquals(missing.sourceIds(),stale.sourceIds());
        assertEquals(stale,entry(status(prepareLegacy(samples,legacyLinks),"unknown"),"samples.beta.Main"));
    }

    @Test void configurationOnlySharedChangesStaleOnlyApplicationsThatReachThem() throws Exception {
        String cop="samples.cop.Main",show="samples.show.Main",other="samples.other.Main";
        String base="resources/samples/base.xml",config="resources/samples/only.cfg",java="src/samples/shared/Used.java";
        var sources=Map.ofEntries(
                Map.entry("index.xml","<index><sample main=\""+cop+"\"/><sample main=\""+show+"\"/><sample main=\""+other+"\"/></index>"),
                Map.entry("src/samples/cop/Main.java",launcher("cop","cop")),
                Map.entry("src/samples/show/Main.java",launcher("show","show")),
                Map.entry("src/samples/other/Main.java",launcher("other","show")),
                Map.entry("src/samples/front/Main.java","package samples.front; class Main extends com.luciad.lucy.TLcyMain {"
                        +"static final String DEFAULT_ADD_ONS_FILE=\"samples/show.xml\"; static void main() {} }"),
                Map.entry(java,"package samples.shared; class Used {}"),
                Map.entry(base,"<addonConfiguration><addons><addon><class>samples.shared.Used</class>"
                        +"<configFile>samples/only.cfg</configFile></addon></addons></addonConfiguration>"),
                Map.entry("resources/samples/cop.xml","<addonConfiguration><addons><include>samples/base.xml</include>"
                        +"<addon><class>samples.shared.Used</class><exclude/></addon></addons></addonConfiguration>"),
                Map.entry("resources/samples/show.xml","<addonConfiguration><addons><include>samples/base.xml</include></addons></addonConfiguration>"),
                Map.entry(config,"example=value\n"));
        Path samples=writeSamples(sources);
        var store=prepareIndexed(samples);
        for(String launch:List.of(cop,show,other)) {
            String root="src/"+launch.substring(0,launch.lastIndexOf('.')).replace('.','/');
            String id=PreparationContext.applicationId(RubricSupport.SDK,root);
            saveApplicationClaim(store,store.context().units().stream().filter(u->u.application().equals(id)).toArray(PreparationContext.Unit[]::new));
        }
        var original=status(store,"unknown");
        assertEquals(Map.of(cop,"COVERED",show,"COVERED",other,"COVERED"),statuses(original));
        for(String path:List.of(java,config,base)) {
            var unit=RubricSupport.unit(store,path);
            assertEquals(PreparationContext.Membership.SHARED,unit.membership());
            assertEquals(path.equals(base),entry(original,cop).sourceIds().contains(unit.id()));
            assertTrue(entry(original,show).sourceIds().contains(unit.id()));
            assertTrue(entry(original,other).sourceIds().contains(unit.id()));

            Files.writeString(samples.resolve(path),sources.get(path)+"\n");
            var changed=status(prepareIndexed(samples),"unknown");
            assertEquals(Map.of(cop,path.equals(base)?"STALE":"COVERED",show,"STALE",other,"STALE"),statuses(changed));
            assertEquals(List.of("SOURCES_CHANGED"),entry(changed,show).reasons());
            Files.writeString(samples.resolve(path),sources.get(path));
        }
    }

    private static String launcher(String packageName,String defaults) {
        return "package samples."+packageName+"; class Main extends com.luciad.lucy.TLcyMain {"
                +"static final String DEFAULT_ADD_ONS_FILE=\"samples/"+defaults+".xml\";"
                +"void start() { samples.front.Main.main(); } }";
    }

    private Path writeSamples(Map<String,String> sources) throws IOException {
        Path samples=Files.createDirectory(temp.resolve("indexed-samples"));
        for(var source:sources.entrySet()) {
            Path target=samples.resolve(source.getKey());
            Files.createDirectories(target.getParent());
            Files.writeString(target,source.getValue());
        }
        return samples;
    }

    private ContextSnapshotStore prepareIndexed(Path samples) {
        return (ContextSnapshotStore)new ContextPreparationService().prepare(samples,RubricSupport.SDK,null,
                ContextSnapshotStore.writer(temp.resolve("contexts"),samples));
    }

    private ContextSnapshotStore prepareLegacy(Path samples,Map<String,List<String>> originalLinks) {
        var writer=ContextSnapshotStore.writer(temp.resolve("contexts"),samples);
        return (ContextSnapshotStore)new ContextPreparationService().prepare(samples,RubricSupport.SDK,null,(context,blobs)->{
            var units=context.units().stream().map(u->originalLinks.containsKey(u.path())
                    ?new PreparationContext.Unit(u.id(),u.path(),u.sourceHash(),u.bytes(),u.lines(),u.kind(),u.packageName(),
                            u.imports(),u.recordIds(),u.membership(),u.application(),originalLinks.get(u.path()),u.entryHints(),u.descriptor())
                    :u).toList();
            var legacy=PreparationContext.create(context.sdkVersion(),"luciad-configuration-reachability/3",context.layoutDigest(),
                    context.recipeDigest(),units,context.issues());
            return writer.write(legacy,blobs);
        });
    }

    private void saveApplicationClaim(ContextSnapshotStore store,PreparationContext.Unit... sources) throws IOException {
        var evidence=Arrays.stream(sources).map(u->new PreparationContext.Evidence(u.id(),u.sourceHash(),1,1,u.descriptor())).toList();
        var claim=new AnalysisPackage.Claim("application",AnalysisPackage.Classification.EXPLANATION_CANDIDATE,
                "application: Demo interaction","Starts the demo.",evidence,List.of());
        String digest=ContentHashes.sourceHash(Files.readAllBytes(recipe));
        var provider=new AnalysisPackage.Provider("rubric","unknown",digest);
        var analysis=AnalysisPackage.create(store.context().digest(),provider,digest,List.of(claim),List.of(),List.of());
        check(store,ContextSnapshotStore.writeAnalysis(temp.resolve("candidates"),analysis,store));
    }

    @Test void cliPrintsUnitsAndCountsOrJsonAndRejectsBadOptions() throws Exception {
        var store=RubricSupport.prepare(temp.resolve("contexts"));
        check(store,accept(store,c->true,"unknown",null));
        String[] base={"analysis-status","--context",store.directory().toString(),"--candidates",temp.resolve("candidates").toString(),
                "--recipe",recipe.toString(),"--provider","rubric","--model","unknown"};
        var out=new ByteArrayOutputStream();var err=new ByteArrayOutputStream();
        assertEquals(0,CliMain.run(base,new PrintStream(out),new PrintStream(err)),err.toString());
        var lines=out.toString(StandardCharsets.UTF_8).lines().toList();
        assertEquals("covered=5 stale=0 missing=3 unchecked=0",lines.getLast());
        assertEquals(5,lines.stream().filter(l->l.startsWith("COVERED ")).count());
        assertTrue(lines.stream().anyMatch(l->l.startsWith("COVERED GUIDE_SECTION ") && l.contains(CREATING+" lines ")),lines.toString());
        var json=new ByteArrayOutputStream();var withFormat=Arrays.copyOf(base,base.length+2);withFormat[base.length]="--format";withFormat[base.length+1]="json";
        assertEquals(0,CliMain.run(withFormat,new PrintStream(json),System.err));
        var node=RubricSupport.JSON.readTree(json.toByteArray());
        assertEquals("analysis-status/1",node.get("version").asText());assertEquals(5,node.get("counts").get("COVERED").asInt());
        for(String[] bad:List.of(new String[]{"analysis-status"},Arrays.copyOf(base,base.length-2),
                new String[]{"analysis-status","--context","x","--candidates","y","--recipe","z","--provider","p","--model","m","--format","xml"},
                new String[]{"analysis-status","--context",store.directory().toString(),"--candidates","y","--recipe",temp.resolve("absent").toString(),"--provider","p","--model","m"})) {
            var e=new ByteArrayOutputStream();
            assertEquals(2,CliMain.run(bad,new PrintStream(new ByteArrayOutputStream()),new PrintStream(e)));
            assertFalse(e.toString().contains(temp.toString()),e.toString());
        }
    }
}
