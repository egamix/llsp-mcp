package com.luciadmcp.knowledge.cli;

import com.luciadmcp.knowledge.cli.preparation.*;
import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.ingest.examples.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.luciadmcp.knowledge.domain.PreparationContext.*;

class PrepareContextCommandTest {
    @TempDir Path temp;
    private Path samples() throws IOException {
        Path root=Files.createDirectory(temp.resolve("samples"));
        Files.createDirectories(root.resolve("one"));Files.createDirectories(root.resolve("two"));
        Files.writeString(root.resolve("one/Main.java"),"public class Main {\n // retained\n}\n");
        Files.writeString(root.resolve("two/Other.java"),"public class Other {\n // retained\n}\n");return root;
    }
    private ContextSnapshotStore prepare(Path root,String name) {
        return (ContextSnapshotStore)new ContextPreparationService().prepare(root,"v1",null,ContextSnapshotStore.writer(temp.resolve(name),root));
    }
    /** The shared contract fixtures at the repository root, found from whichever directory Gradle runs the test in. */
    private static Path fixtures() {
        for(Path dir=Path.of("").toAbsolutePath();dir!=null;dir=dir.getParent()) {
            Path candidate=dir.resolve("docs/contracts/fixtures/contextual");
            if(Files.isDirectory(candidate))return candidate;
        }
        throw new IllegalStateException("docs/contracts/fixtures/contextual not found above "+Path.of("").toAbsolutePath());
    }
    private Evidence evidence(ContextStore store) { var u=store.context().units().getFirst();return new Evidence(u.id(),u.sourceHash(),1,u.lines(),u.descriptor()); }
    @Test void serviceCliEquivalentReopenWithoutOriginalsRelocateAndDeduplicate() throws Exception {
        Path root=samples();Files.write(root.resolve("two/Copy.java"),Files.readAllBytes(root.resolve("one/Main.java")));
        var service=prepare(root,"service");var output=new ByteArrayOutputStream();
        var imported=ContextSnapshotStore.importBundle(service,temp.resolve("imported"));
        assertEquals(0,CliMain.run(new String[]{"prepare-context","--samples",root.toString(),"--out",temp.resolve("cli").toString(),"--sdk-version","v1"},new PrintStream(output),System.err));
        var cli=ContextSnapshotStore.open(Path.of(output.toString().trim()));assertEquals(service.context(),cli.context());
        try(var files=Files.list(cli.directory().resolve("sources"))) { assertEquals(2,files.count()); }
        Files.move(root,temp.resolve("relocated-input"));var reopened=ContextSnapshotStore.open(cli.directory());
        var importedRef=evidence(imported);
        Files.move(service.directory(),temp.resolve("old-retained-store"));
        assertTrue(imported.content(importedRef,1024).contains("retained"));
        assertTrue(reopened.content(evidence(reopened),1024).contains("retained"));
        assertEquals(service.context(),prepare(temp.resolve("relocated-input"),"replay").context());
        var moved=Files.move(cli.directory(),temp.resolve(cli.context().digest()));assertEquals(cli.context(),ContextSnapshotStore.open(moved).context());
        var page=reopened=ContextSnapshotStore.open(imported.directory());
        var first=page.units(null,1,1024*1024);assertNotNull(first.next());
        assertNotEquals(first.units().getFirst().id(),page.units(first.next(),1,1024*1024).units().getFirst().id());
        assertThrows(IllegalArgumentException.class,()->service.units(new ContextStore.Cursor("a".repeat(64),""),1,1000));
        assertThrows(IllegalArgumentException.class,()->service.units(null,51,1000));
        assertThrows(IllegalArgumentException.class,()->imported.content(evidence(imported),1));
    }
    @Test void absentAlteredForeignAndInvalidRangesRejectAtOpenAndAtRead() throws Exception {
        var store=prepare(samples(),"out");var e=evidence(store);
        assertThrows(IllegalArgumentException.class,()->store.content(new Evidence("foreign",e.sourceHash(),1,1,e.descriptor()),1000));
        assertThrows(IllegalArgumentException.class,()->store.content(new Evidence(e.sourceId(),e.sourceHash(),1,999,e.descriptor()),1000));
        Path blob=store.directory().resolve("sources").resolve(e.sourceHash());byte[] original=Files.readAllBytes(blob);
        Files.writeString(blob,"changed");assertThrows(IllegalArgumentException.class,()->store.content(e,1000));
        assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.open(store.directory()));
        Files.write(blob,original);Files.delete(blob);assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.open(store.directory()));
    }
    @Test void deduplicatedUnitsEachValidateTheirMetadataBeforeWriteAndAtOpen() throws Exception {
        Path root=samples();Files.write(root.resolve("two/Copy.java"),Files.readAllBytes(root.resolve("one/Main.java")));
        var store=prepare(root,"out");var units=new ArrayList<>(store.context().units());
        // Tamper the later occurrence, leaving the first unit for the same hash truthful.
        int index=-1;var seen=new HashSet<String>();for(int i=0;i<units.size();i++)if(!seen.add(units.get(i).sourceHash()))index=i;
        assertTrue(index>=0);var u=units.get(index);
        units.set(index,new Unit(u.id(),u.path(),u.sourceHash(),u.bytes(),u.lines()+1,u.kind(),u.packageName(),u.imports(),u.recordIds(),u.membership(),u.application(),u.sharedSourceIds(),u.entryHints(),u.descriptor()));
        var c=store.context();var tampered=PreparationContext.create(c.sdkVersion(),c.profile(),c.layoutDigest(),c.recipeDigest(),units,c.issues());
        var blobs=new TreeMap<String,byte[]>();for(var item:c.units())blobs.put(item.sourceHash(),Files.readAllBytes(store.directory().resolve("sources").resolve(item.sourceHash())));
        Path rejected=temp.resolve("rejected");
        assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.writer(rejected,root).write(tampered,blobs));assertFalse(Files.exists(rejected));
        Path manual=Files.createDirectory(temp.resolve(tampered.digest()));Files.createDirectory(manual.resolve("sources"));
        Files.write(manual.resolve("manifest.json"),ContextSnapshotStore.bytes(tampered));
        for(var entry:blobs.entrySet())Files.write(manual.resolve("sources").resolve(entry.getKey()),entry.getValue());
        assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.open(manual));
    }
    @Test void multiSourceAnalysisAndCopiedApprovalRemainCandidatesAndStaleRejects() throws Exception {
        var store=prepare(samples(),"out");var refs=store.context().units().stream().map(u->new Evidence(u.id(),u.sourceHash(),1,1,u.descriptor())).toList();
        var result=AnalysisPackage.create(store.context().digest(),new AnalysisPackage.Provider("fixture","offline","a".repeat(64)),"b".repeat(64),
                List.of(new AnalysisPackage.Claim("c1",AnalysisPackage.Classification.EXPLANATION_CANDIDATE,"concept","Explanation",refs,List.of(new AnalysisPackage.ApiMention("TLcdFoo",refs.subList(0,1))))),
                List.of(new AnalysisPackage.Association(AnalysisPackage.AssociationType.EXPLAINS,"c1",refs.getFirst().sourceId(),refs)),List.of("partial"));
        Path artifact=ContextSnapshotStore.writeAnalysis(temp.resolve("analysis"),result,store);assertEquals(result,ContextSnapshotStore.readAnalysis(artifact,store));
        var approval=new AnalysisPackage.Approval("analysis-approval/1","claimed-human",result.digest(),store.context().digest(),result.evidenceDigest());
        Path file=temp.resolve("copied-approval.json");Files.write(file,ContextSnapshotStore.bytes(approval));
        assertEquals(approval,ContextSnapshotStore.readApproval(file,result));
        Files.writeString(file,new String(ContextSnapshotStore.bytes(approval)).replace(result.digest(),"c".repeat(64)));
        assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.readApproval(file,result));
        Files.writeString(file,new String(ContextSnapshotStore.bytes(result)).replaceFirst("\\{","{\"approval\":true,"));
        assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.readAnalysis(file,store));
        var foreign=AnalysisPackage.create(store.context().digest(),result.provider(),result.recipeDigest(),List.of(new AnalysisPackage.Claim("c1",AnalysisPackage.Classification.CONCEPT_CANDIDATE,"a","b",List.of(new Evidence("foreign",refs.getFirst().sourceHash(),1,1,Descriptor.file())),List.of())),List.of(),List.of());
        assertThrows(IllegalArgumentException.class,()->foreign.validate(store));
        // A blob changed after it was read and verified is caught on the next read.
        Path blob=store.directory().resolve("sources").resolve(refs.getFirst().sourceHash());byte[] original=Files.readAllBytes(blob);
        blob.toFile().setWritable(true);Files.write(blob,(new String(original,java.nio.charset.StandardCharsets.UTF_8)+"x").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class,()->result.validate(store));
        Files.write(blob,original);result.validate(store);
        Files.delete(store.directory().resolve("sources").resolve(refs.getFirst().sourceHash()));assertThrows(IllegalArgumentException.class,()->result.validate(store));
    }
    @Test void admissionBoundsUnknownVersionsAndOutputContainmentBeforeWriting() throws Exception {
        Path root=samples();assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.writer(root.resolve("out"),root));
        Path json=temp.resolve("bad.json");
        Files.writeString(json,"[".repeat(33)+"0"+"]".repeat(33));assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.read(json,Object.class,MAX_BYTES));
        Files.writeString(json,"["+"0,".repeat(MAX_UNITS)+"0]");assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.read(json,Object.class,MAX_BYTES));
        try(var out=Files.newOutputStream(json)) { out.write(new byte[MAX_BYTES+1]); }
        assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.read(json,Object.class,MAX_BYTES));
        Files.writeString(json,"{\"version\":\"sample-layout/999\",\"roots\":[],\"shared\":[]}");
        assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.read(json,SampleContextExtractor.Layout.class,MAX_BYTES));
        var tooMany=Collections.nCopies(MAX_UNITS+1,new Unit(sourceId("v1","a.java"),"a.java","a".repeat(64),0,1,Kind.JAVA,"",List.of(),List.of(),Membership.UNASSIGNED,"",List.of(),List.of(),Descriptor.file()));
        assertThrows(IllegalArgumentException.class,()->PreparationContext.create("v1","test/1","a".repeat(64),"b".repeat(64),tooMany,List.of()));
    }
    @Test void independentPythonFixtureRetainsGuideNotesAndKnownDigests() throws Exception {
        Path fixture=fixtures();
        var store=ContextSnapshotStore.open(fixture.resolve("ab095fc52f9767a86ed7910107734119510768e3984cad6aa568ead5e40473c1"));
        var output=ContextSnapshotStore.readAnalysis(fixture.resolve("analysis.example.json"),store);
        assertEquals("4d7c5f20f536c4da49265fbfc77a61fd1cc2ae2844ad146514bd1fa18b8524dc",output.digest());
        assertNotNull(ContextSnapshotStore.readApproval(fixture.resolve("approval.example.json"),output));
        Path embedded=fixture.resolve("embedded-approval.invalid.json"),stale=fixture.resolve("stale-approval.invalid.json");
        assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.readAnalysis(embedded,store));
        assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.readApproval(stale,output));
        var guide=store.context().units().stream().filter(u->u.kind()==Kind.GUIDE).findFirst().orElseThrow();
        assertTrue(guide.descriptor().notes());assertEquals(3,guide.descriptor().slide());
        assertTrue(store.content(new Evidence(guide.id(),guide.sourceHash(),3,3,guide.descriptor()),1000).contains("Speaker note"));
    }
    @Test void numericClassificationRejectsThroughAnalysisReader() throws Exception {
        Path fixture=fixtures();
        var store=ContextSnapshotStore.open(fixture.resolve("ab095fc52f9767a86ed7910107734119510768e3984cad6aa568ead5e40473c1"));
        Path valid=fixture.resolve("analysis.example.json");
        assertNotNull(ContextSnapshotStore.readAnalysis(valid,store));
        Path numeric=temp.resolve("numeric-classification.json");
        Files.writeString(numeric,Files.readString(valid).replace("\"EXPLANATION_CANDIDATE\"","1"));
        var failure=assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.readAnalysis(numeric,store));
        assertEquals("INVALID_PREPARATION_JSON",failure.getMessage());
    }
    @Test void stringScalarCoercionsRejectThroughAnalysisReader() throws Exception {
        Path fixture=fixtures();
        var store=ContextSnapshotStore.open(fixture.resolve("ab095fc52f9767a86ed7910107734119510768e3984cad6aa568ead5e40473c1"));
        String valid=Files.readString(fixture.resolve("analysis.example.json"));
        for(String changed:List.of(valid.replace("\"notes\": false","\"notes\": \"false\""),valid.replace("\"first\": 1","\"first\": \"1\""))) {
            assertNotEquals(valid,changed);
            Path coerced=temp.resolve("coerced-analysis.json");Files.writeString(coerced,changed);
            var failure=assertThrows(IllegalArgumentException.class,()->ContextSnapshotStore.readAnalysis(coerced,store));
            assertEquals("INVALID_PREPARATION_JSON",failure.getMessage());
        }
    }
    @Test void escapingLinkRejected() throws Exception {
        Path root=samples(),outside=Files.writeString(temp.resolve("external.java"),"class External {}");
        // Junctions exercise directory escapes on Windows accounts without symlink privilege.
        try { Files.createSymbolicLink(root.resolve("escape.java"),outside); }
        catch(FileSystemException e) {
            Path externalDir=Files.createDirectory(temp.resolve("external-dir"));
            Files.writeString(externalDir.resolve("Main.java"),"class Main {}");
            assertEquals(0,new ProcessBuilder("cmd","/c","mklink","/J",root.resolve("escape-dir").toString(),externalDir.toString()).redirectErrorStream(true).start().waitFor());
        }
        try { assertThrows(RuntimeException.class,()->prepare(root,"out"));assertFalse(Files.exists(temp.resolve("out"))); }
        finally { Files.deleteIfExists(root.resolve("escape.java"));Files.deleteIfExists(root.resolve("escape-dir")); }
    }

    @Test void configurationResourcesRetainEvidenceAndCliServiceReplayWithoutOriginals() throws Exception {
        Path root=Files.createDirectory(temp.resolve("configured"));
        Files.createDirectories(root.resolve("src/samples/app"));Files.createDirectories(root.resolve("src/samples/addon"));Files.createDirectories(root.resolve("resources/samples"));
        Files.writeString(root.resolve("index.xml"),"<index><sample main=\"samples.app.Main\"/></index>");
        Files.writeString(root.resolve("src/samples/app/Main.java"),"package samples.app; class Main extends com.luciad.lucy.TLcyMain {static final String DEFAULT_ADD_ONS_FILE=\"samples/root.xml\";}");
        Files.writeString(root.resolve("src/samples/addon/Addon.java"),"package samples.addon; class Addon {}");
        Files.writeString(root.resolve("resources/samples/root.xml"),"<addonConfiguration><addons><addon><class>samples.addon.Addon</class><configFile>samples/root.cfg</configFile></addon></addons></addonConfiguration>");
        Files.writeString(root.resolve("resources/samples/root.cfg"),"includeConfig=lucy/missing.cfg\n");
        Files.writeString(root.resolve("resources/samples/unrelated.properties"),"label=hello");
        var service=prepare(root,"configured-service");var output=new ByteArrayOutputStream();
        assertEquals(0,CliMain.run(new String[]{"prepare-context","--samples",root.toString(),"--out",temp.resolve("configured-cli").toString(),"--sdk-version","v1"},new PrintStream(output),System.err));
        var cli=ContextSnapshotStore.open(Path.of(output.toString().trim()));assertEquals(service.context(),cli.context());
        var cfg=cli.context().units().stream().filter(u->u.path().equals("resources/samples/root.cfg")).findFirst().orElseThrow();
        assertEquals(Kind.METADATA,cfg.kind());assertEquals(Membership.APPLICATION,cfg.membership());
        var old=service.context();Files.writeString(root.resolve("resources/samples/root.cfg"),"includeConfig=lucy/changed.cfg\n");
        assertNotEquals(old.digest(),prepare(root,"changed-config").context().digest());
        Files.move(root,temp.resolve("moved-configured"));
        assertTrue(ContextSnapshotStore.open(cli.directory()).content(new Evidence(cfg.id(),cfg.sourceHash(),1,cfg.lines(),cfg.descriptor()),4096).contains("lucy/missing.cfg"));
        Path bad=Files.createDirectory(temp.resolve("hostile"));Files.createDirectories(bad.resolve("resources/samples"));
        Files.writeString(bad.resolve("resources/samples/unused.xml"),"<!DOCTYPE x SYSTEM 'https://example.com/x'><x/>");
        assertThrows(IllegalArgumentException.class,()->prepare(bad,"rejected-config"));assertFalse(Files.exists(temp.resolve("rejected-config")));
    }
}
