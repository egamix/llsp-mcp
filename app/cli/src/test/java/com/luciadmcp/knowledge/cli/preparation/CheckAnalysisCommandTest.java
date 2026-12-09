package com.luciadmcp.knowledge.cli.preparation;

import com.fasterxml.jackson.databind.JsonNode;
import com.luciadmcp.knowledge.cli.BundleRepository;
import com.luciadmcp.knowledge.cli.CliMain;
import com.luciadmcp.knowledge.cli.IngestArguments;
import com.luciadmcp.knowledge.cli.pipeline.FailurePolicy;
import com.luciadmcp.knowledge.cli.pipeline.IngestPipelineRunner;
import com.luciadmcp.knowledge.cli.testsupport.EgressGuard;
import com.luciadmcp.knowledge.config.ApplicationConfig;
import com.luciadmcp.knowledge.domain.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CheckAnalysisCommandTest {
    @TempDir Path temp;
    @AfterEach void disarm() { EgressGuard.disarm(); }

    private static Map<String,GroundingCheckService.ClaimResult> byId(GroundingCheckService.Report... reports) {
        var out=new LinkedHashMap<String,GroundingCheckService.ClaimResult>();
        for(var r:reports)for(var c:r.claims())out.put(c.id(),c);return out;
    }
    private static String locator(GroundingCheckService.Locator l) { return l==null?null:l.unit()+" "+l.first()+"-"+l.last(); }
    private static String text(JsonNode node) { return node==null || node.isNull()?null:node.asText(); }

    /** AC3/AC5: every positive is GROUNDED, every negative WITHHELD or INCOMPLETE, scored on grounding facts. */
    @Test void syntheticRubricScoresGroundingNotJsonValidity() throws Exception {
        EgressGuard.assertInstalledAndTrips();EgressGuard.arm();
        var store=RubricSupport.prepare(temp.resolve("contexts"));
        Path accepted=RubricSupport.accept(store,c->true,temp.resolve("work"),"unknown","synthetic rubric recipe\n");
        Path forged=RubricSupport.forged(store,temp.resolve("work/candidates"));
        // A forged location never passes acceptance; the checker must still grade it rather than trust it.
        assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.readAnalysis(forged,store));
        try(var catalog=RubricSupport.catalog()) {
            var claims=byId(RubricSupport.check(store,accepted,catalog),RubricSupport.check(store,forged,catalog));
            int checks=0,passed=0;var failures=new ArrayList<String>();int positives=0,negatives=0;
            for(var c:RubricSupport.cases()) {
                String id=c.get("id").asText();var expected=c.get("expected");var actual=claims.get(id);
                assertNotNull(actual,id);
                boolean positive=c.get("polarity").asText().equals("positive");
                if(positive) { positives++;assertEquals("GROUNDED",actual.verdict(),id+" "+actual.reasons()); }
                else { negatives++;assertTrue(Set.of("WITHHELD","INCOMPLETE").contains(actual.verdict()),id+" "+actual.verdict()); }
                var facts=new ArrayList<Object[]>();
                facts.add(new Object[]{"verdict",expected.get("verdict").asText(),actual.verdict()});
                facts.add(new Object[]{"kind",expected.get("kind").asText(),actual.kind()});
                var reasons=new ArrayList<String>();expected.get("reasons").forEach(r->reasons.add(r.asText()));
                facts.add(new Object[]{"reasons",reasons,actual.reasons()});
                var mentions=expected.get("mentions");
                assertEquals(mentions.size(),actual.mentions().size(),id);
                for(int i=0;i<mentions.size();i++) {
                    facts.add(new Object[]{"token",mentions.get(i).get("token").asText(),actual.mentions().get(i).token()});
                    facts.add(new Object[]{"status "+actual.mentions().get(i).token(),mentions.get(i).get("status").asText(),actual.mentions().get(i).status()});
                }
                if(expected.has("evidence"))for(var e:expected.get("evidence")) {
                    var found=actual.evidence().stream().filter(x->e.get("path").asText().equals(x.path()) && x.first()==e.get("first").asInt() && x.last()==e.get("last").asInt()).findFirst().orElseThrow();
                    facts.add(new Object[]{"verified",true,found.verified()});
                    facts.add(new Object[]{"section",text(e.get("section")),found.section()});
                    facts.add(new Object[]{"locator",text(e.get("locator")),locator(found.locator())});
                    facts.add(new Object[]{"notes",text(e.get("notes")),found.notes()});
                }
                for(var f:facts) { checks++;if(Objects.equals(f[1],f[2]))passed++;else failures.add(id+" "+f[0]+": expected "+f[1]+" got "+f[2]); }
            }
            System.out.println("grounding rubric: "+passed+"/"+checks+" facts; "+positives+" positives, "+negatives+" negatives");
            assertTrue(failures.isEmpty(),String.join("\n",failures));
            assertTrue(positives>=9 && negatives>=7);
            // Positives cover the AC1 shapes: application, component roles, ordered interaction and a concept implementation.
            for(String kind:List.of("APPLICATION","COMPONENT","INTERACTION","CONCEPT"))
                assertTrue(claims.values().stream().anyMatch(c->c.kind().equals(kind) && c.verdict().equals("GROUNDED")),kind);
            assertTrue(claims.get("routes-interaction").evidence().stream().allMatch(GroundingCheckService.EvidenceResult::verified));
        }
        // The sidecar is keyed by package digest; the ratified package bytes are untouched.
        var report=GroundingCheckService.readReport(accepted.getParent().resolve(accepted.getFileName().toString().replace(".json",GroundingCheckService.REPORT_SUFFIX)));
        assertEquals(accepted.getFileName().toString(),report.packageDigest()+".json");
        assertEquals(store.context().digest(),report.contextDigest());
        assertEquals("grounding-report/1",report.version());
        assertEquals(report.claims().size(),report.summary().claims());
        assertEquals(report.summary().claims(),report.summary().grounded()+report.summary().withheld()+report.summary().incomplete());
        assertNotNull(ContextSnapshotStore.readAnalysis(accepted,store));
        // Units: both applications and only the guide sections whose lines grounded claims cite; the shared helper is no unit.
        var units=report.units().stream().collect(java.util.stream.Collectors.toMap(GroundingCheckService.UnitCoverage::label,
                GroundingCheckService.UnitCoverage::covered,(a,b)->a,TreeMap::new));
        assertEquals(Map.of("apps/routes",true,"apps/tracks",true,"layers-deck.md :: Demo layers > Creating a layer",true,
                "layers-deck.md :: Demo layers > Prerequisites",true,"styling-article.html :: Styling demo layers > Line styles",true),units);
        assertTrue(EgressGuard.violations().isEmpty(),EgressGuard.violations().toString());
    }

    @Test void gradingIsDeterministicAndReplacesItsOwnSidecarAtomically() throws Exception {
        var store=RubricSupport.prepare(temp.resolve("contexts"));
        Path accepted=RubricSupport.accept(store,c->true,temp.resolve("work"),"unknown","recipe\n");
        byte[] packageBytes=Files.readAllBytes(accepted);
        try(var catalog=RubricSupport.catalog()) {
            RubricSupport.check(store,accepted,catalog);
            Path sidecar=accepted.resolveSibling(accepted.getFileName().toString().replace(".json",GroundingCheckService.REPORT_SUFFIX));
            byte[] first=Files.readAllBytes(sidecar);RubricSupport.check(store,accepted,catalog);
            assertArrayEquals(first,Files.readAllBytes(sidecar));
        }
        assertArrayEquals(packageBytes,Files.readAllBytes(accepted));
        try(var files=Files.list(accepted.getParent())) { assertTrue(files.noneMatch(p->p.getFileName().toString().startsWith(".grounding-"))); }
    }

    @Test void wrongCatalogStaleContextAndInvalidInputsRejectWithoutReport() throws Exception {
        var store=RubricSupport.prepare(temp.resolve("contexts"));
        Path accepted=RubricSupport.accept(store,c->true,temp.resolve("work"),"unknown","recipe\n");
        var analysis=ContextSnapshotStore.readAnalysis(accepted,store);
        try(var other=RubricSupport.catalog("rubric-2")) {
            var failure=assertThrows(GroundingCheckService.Failure.class,()->new GroundingCheckService().grade(store,analysis,other));
            assertEquals(GroundingCheckService.Code.WRONG_CATALOG,failure.code());
        }
        // A package bound to another context is stale for this bundle.
        Path changed=Files.createDirectories(temp.resolve("changed"));
        copyTree(RubricSupport.rubric().resolve("samples"),changed);
        Files.writeString(changed.resolve("apps/routes/Main.java"),Files.readString(changed.resolve("apps/routes/Main.java"))+"// changed\n");
        var newer=RubricSupport.prepare(changed,RubricSupport.rubric().resolve("guides"),temp.resolve("contexts"),RubricSupport.SDK);
        try(var catalog=RubricSupport.catalog()) {
            assertEquals(GroundingCheckService.Code.STALE_CONTEXT,assertThrows(GroundingCheckService.Failure.class,()->new GroundingCheckService().grade(newer,analysis,catalog)).code());
        }
        try(var files=Files.list(accepted.getParent())) { assertTrue(files.noneMatch(p->p.toString().endsWith(GroundingCheckService.REPORT_SUFFIX))); }
        for(String[] args:List.of(new String[]{"check-analysis"},new String[]{"check-analysis","--context",store.directory().toString()},
                new String[]{"check-analysis","--context","a","--analysis","b","--catalog","c","--extra","d"},
                new String[]{"check-analysis","--context",store.directory().toString(),"--analysis",accepted.toString(),"--catalog",temp.resolve("missing").toString()})) {
            var err=new ByteArrayOutputStream();
            assertEquals(2,CliMain.run(args,new PrintStream(new ByteArrayOutputStream()),new PrintStream(err)));
            assertTrue(err.toString().length()<160 && !err.toString().contains(temp.toString()),err.toString());
        }
    }

    /** --approve-if-grounded writes a machine approval only for a non-empty, fully grounded, unchanged batch. */
    @Test void machineApprovalOnlyForFullyGroundedUnchangedBatches() throws Exception {
        var store=RubricSupport.prepare(temp.resolve("contexts"));
        Path grounded=RubricSupport.accept(store,c->c.get("polarity").asText().equals("positive"),temp.resolve("good"),"unknown","recipe\n");
        Path mixed=RubricSupport.accept(store,c->true,temp.resolve("mixed"),"unknown","recipe\n");
        try(var catalog=RubricSupport.catalog()) {
            var report=RubricSupport.check(store,grounded,catalog);
            assertEquals(report.summary().claims(),report.summary().grounded());
            Path target=temp.resolve("approvals/good.json");
            assertEquals("approved as grounding-check: "+target,CheckAnalysisCommand.approve(store.directory(),grounded,report,target));
            var analysis=ContextSnapshotStore.readAnalysis(grounded,store);
            var approval=ContextSnapshotStore.readApproval(target,analysis);
            assertEquals(CheckAnalysisCommand.MACHINE_OWNER,approval.owner());
            // Running again is harmless; a different approval already in place is never replaced.
            assertTrue(CheckAnalysisCommand.approve(store.directory(),grounded,report,target).startsWith("already approved"));
            Path human=temp.resolve("approvals/human.json");
            Files.write(human,ContextSnapshotStore.bytes(new AnalysisPackage.Approval("analysis-approval/1","owner",analysis.digest(),analysis.contextDigest(),analysis.evidenceDigest())));
            byte[] before=Files.readAllBytes(human);
            assertTrue(CheckAnalysisCommand.approve(store.directory(),grounded,report,human).contains("already holds an approval by owner"));
            assertArrayEquals(before,Files.readAllBytes(human));

            var mixedReport=RubricSupport.check(store,mixed,catalog);
            assertTrue(mixedReport.summary().grounded()<mixedReport.summary().claims());
            Path refused=temp.resolve("approvals/mixed.json");
            assertEquals("not approved: not every claim is grounded",CheckAnalysisCommand.approve(store.directory(),mixed,mixedReport,refused));
            // A report for other bytes, or for no claims, approves nothing.
            var other=new GroundingCheckService.Report(report.version(),"0".repeat(64),report.contextDigest(),report.catalogBuildId(),report.catalogSdkVersion(),
                    report.recipeDigest(),report.provider(),report.model(),report.claims(),report.units(),report.summary());
            assertEquals("not approved: the analysis changed after it was checked",CheckAnalysisCommand.approve(store.directory(),grounded,other,refused));
            var empty=new GroundingCheckService.Report(report.version(),report.packageDigest(),report.contextDigest(),report.catalogBuildId(),report.catalogSdkVersion(),
                    report.recipeDigest(),report.provider(),report.model(),List.of(),report.units(),new GroundingCheckService.Summary(0,0,0,0,Map.of(),Map.of()));
            assertEquals("not approved: the batch has no claims",CheckAnalysisCommand.approve(store.directory(),grounded,empty,refused));
            assertFalse(Files.exists(refused));
        }
    }

    /** The CLI admits a real published build read-only, grades through it, and rejects a catalog for another SDK. */
    @Test void cliChecksAgainstPublishedBuildAndRejectsWrongCatalog() throws Exception {
        Path index=publishWidgetCatalog();
        Path samples=Files.createDirectories(temp.resolve("samples/demo"));
        Files.writeString(samples.resolve("Use.java"),"package demo;\n\nimport com.example.Widget;\n\npublic class Use {\n  void run(Widget w) {\n    w.doThing(1, \"x\");\n    w.contains(1, 2);\n  }\n}\n");
        Path layout=Files.writeString(temp.resolve("layout.json"),"{\"version\":\"sample-layout/1\",\"roots\":[\"demo\"],\"shared\":[]}");
        for(String sdk:List.of("2023.5","2024.0")) {
            var out=new ByteArrayOutputStream();
            assertEquals(0,CliMain.run(new String[]{"prepare-context","--samples",temp.resolve("samples").toString(),"--layout",layout.toString(),
                    "--out",temp.resolve("contexts-"+sdk).toString(),"--sdk-version",sdk},new PrintStream(out),System.err));
            var store=ContextSnapshotStore.open(Path.of(out.toString().strip()));var u=store.context().units().getFirst();
            var e=(java.util.function.BiFunction<Integer,Integer,PreparationContext.Evidence>)(a,b)->new PreparationContext.Evidence(u.id(),u.sourceHash(),a,b,u.descriptor());
            var claim=new AnalysisPackage.Claim("use",AnalysisPackage.Classification.EXPLANATION_CANDIDATE,
                    "component: Widget user","Use calls doThing and contains on a Widget.",List.of(e.apply(5,9)),
                    // Member mentions also cite the line declaring their owner (Widget w), as instructed.
                    List.of(new AnalysisPackage.ApiMention("Widget",List.of(e.apply(6,6))),new AnalysisPackage.ApiMention("Widget#contains",List.of(e.apply(6,6),e.apply(8,8))),
                            new AnalysisPackage.ApiMention("com.example.Widget#doThing(int,String)",List.of(e.apply(6,6),e.apply(7,7)))));
            Path work=Files.createDirectories(temp.resolve("work-"+sdk));
            Files.write(work.resolve("draft.json"),ContextSnapshotStore.bytes(Map.of("version","analysis-draft/1","claims",List.of(claim),"associations",List.of(),"issues",List.of())));
            Files.write(work.resolve("selection.json"),ContextSnapshotStore.bytes(Map.of("sourceIds",List.of(u.id()))));
            Files.writeString(work.resolve("recipe.txt"),"recipe");
            Path candidate=new AnalysisAcceptanceService().accept(store.directory(),work.resolve("draft.json"),work.resolve("selection.json"),"synthetic","unknown",work.resolve("recipe.txt"),work.resolve("candidates"));
            var stdout=new ByteArrayOutputStream();var stderr=new ByteArrayOutputStream();
            int code=CliMain.run(new String[]{"check-analysis","--context",store.directory().toString(),"--analysis",candidate.toString(),"--catalog",index.toString()},
                    new PrintStream(stdout),new PrintStream(stderr));
            Path sidecar=candidate.resolveSibling(candidate.getFileName().toString().replace(".json",GroundingCheckService.REPORT_SUFFIX));
            if(sdk.equals("2023.5")) {
                assertEquals(0,code,stderr.toString());
                assertEquals(sidecar.toString(),stdout.toString().lines().findFirst().orElseThrow());
                var report=GroundingCheckService.readReport(sidecar);var mentions=report.claims().getFirst().mentions();
                assertEquals(List.of("EXACT","AMBIGUOUS","EXACT"),mentions.stream().map(GroundingCheckService.MentionResult::status).toList());
                assertEquals("com.example.Widget",mentions.getFirst().recordKey());
                assertEquals("GROUNDED",report.claims().getFirst().verdict());
                assertTrue(report.catalogBuildId().startsWith("b-"));
                // --approve-if-grounded writes the machine approval; a refusal prints why and fails the command.
                Path approval=work.resolve("approval.json");
                String[] approve={"check-analysis","--context",store.directory().toString(),"--analysis",candidate.toString(),"--catalog",index.toString(),"--approve-if-grounded",approval.toString()};
                assertEquals(0,CliMain.run(approve,new PrintStream(new ByteArrayOutputStream()),System.err));
                var analysis=ContextSnapshotStore.readAnalysis(candidate,store);
                assertEquals(CheckAnalysisCommand.MACHINE_OWNER,ContextSnapshotStore.readApproval(approval,analysis).owner());
                Files.write(approval,ContextSnapshotStore.bytes(new AnalysisPackage.Approval("analysis-approval/1","owner",analysis.digest(),analysis.contextDigest(),analysis.evidenceDigest())));
                var refusedOut=new ByteArrayOutputStream();var refusedErr=new ByteArrayOutputStream();
                assertEquals(2,CliMain.run(approve,new PrintStream(refusedOut),new PrintStream(refusedErr)));
                assertTrue(refusedOut.toString().contains("not approved:"),refusedOut.toString());
                assertTrue(refusedErr.toString().contains("NOT_APPROVED"),refusedErr.toString());
                assertEquals("owner",ContextSnapshotStore.readApproval(approval,analysis).owner());
            } else {
                assertEquals(2,code);assertTrue(stderr.toString().contains("WRONG_CATALOG:SDK_MISMATCH"),stderr.toString());
                assertFalse(Files.exists(sidecar));
            }
        }
    }

    private Path publishWidgetCatalog() throws Exception {
        Path root=temp.resolve("ingest"),docs=Files.createDirectories(root.resolve("javadoc/com/example"));
        Path fixtures=RubricSupport.rubric();while(!Files.isDirectory(fixtures.resolve("app")))fixtures=fixtures.getParent();
        Files.copy(fixtures.resolve("app/ingest-javadoc/src/test/resources/javadoc-fixtures/extract/jdk17/Widget.html"),docs.resolve("Widget.html"));
        var args=new IngestArguments(root.resolve("javadoc"),Files.createDirectories(root.resolve("samples")),Files.createDirectories(root.resolve("guides")),
                root.resolve("unused-model"),root.resolve("out"),Optional.empty(),Optional.of("2023.5"));
        var result=IngestPipelineRunner.withCatalogStage(FailurePolicy.COLLECT_AND_CONTINUE,args).runToResult(args);
        assertFalse(result.aborted(),result.failures().toString());
        var config=new ApplicationConfig(temp.resolve("index"),"2023.5",8080,true);var repo=new BundleRepository(config);
        try(var writer=BundleRepository.writer(config.indexRoot())) { repo.publish(result);repo.activate("2023.5",result.manifest().buildId()); }
        return config.indexRoot();
    }

    static void copyTree(Path from,Path to) throws IOException {
        try(var paths=Files.walk(from)) {
            for(Path p:paths.toList()) {
                Path dest=to.resolve(from.relativize(p).toString());
                if(Files.isDirectory(p))Files.createDirectories(dest);else Files.copy(p,dest,StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }
}
