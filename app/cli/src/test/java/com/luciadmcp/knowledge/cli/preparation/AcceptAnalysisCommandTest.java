package com.luciadmcp.knowledge.cli.preparation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.luciadmcp.knowledge.cli.CliMain;
import com.luciadmcp.knowledge.cli.testsupport.EgressGuard;
import com.luciadmcp.knowledge.domain.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Consumer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AcceptAnalysisCommandTest {
    private static final ObjectMapper JSON=new ObjectMapper();
    private static final String CONTEXT="ab095fc52f9767a86ed7910107734119510768e3984cad6aa568ead5e40473c1";
    private static final String EXPECTED="19ba12713c7b08d6cb319ff95bb79b8e1875645e86d75863bd1feb60ae3da1cb";
    @TempDir Path temp;
    private Path bundle,draft,selection,recipe,out;
    private ObjectNode original;

    private static Path fixtures() {
        for(Path p:List.of(Path.of("../docs/contracts/fixtures/contextual"),Path.of("../../docs/contracts/fixtures/contextual"),Path.of("docs/contracts/fixtures/contextual")))
            if(Files.isDirectory(p))return p;
        throw new AssertionError("synthetic fixtures missing");
    }
    @BeforeEach void inputs() throws Exception {
        bundle=ContextSnapshotStore.importBundle(ContextSnapshotStore.open(fixtures().resolve(CONTEXT)),temp.resolve("contexts")).directory();
        draft=Files.copy(fixtures().resolve("analysis-draft.example.json"),temp.resolve("draft.json"));
        selection=Files.copy(fixtures().resolve("analysis-selection.example.json"),temp.resolve("selection.json"));
        recipe=Files.copy(fixtures().resolve("agent-analysis-recipe.txt"),temp.resolve("recipe.txt"));
        out=temp.resolve("output");original=(ObjectNode)JSON.readTree(Files.readAllBytes(draft));
    }
    @AfterEach void disarm() { EgressGuard.disarm(); }
    private Path accept() { return new AnalysisAcceptanceService().accept(bundle,draft,selection,"synthetic","unknown",recipe,out); }
    private ObjectNode claim(ObjectNode node) { return (ObjectNode)node.withArray("claims").get(0); }
    private ObjectNode evidence(ObjectNode node) { return (ObjectNode)claim(node).withArray("evidence").get(0); }
    private void mutate(Consumer<ObjectNode> mutation) throws IOException {
        ObjectNode copy=original.deepCopy();mutation.accept(copy);Files.write(draft,JSON.writeValueAsBytes(copy));
    }
    private AnalysisAcceptanceService.Failure rejected() {
        var error=assertThrows(AnalysisAcceptanceService.Failure.class,this::accept);
        assertTrue(error.getMessage().length()<140,error.getMessage());
        assertFalse(Files.exists(out),"invalid input must fail before output creation");
        return error;
    }
    private String[] args() { return new String[]{"accept-analysis","--context",bundle.toString(),"--draft",draft.toString(),"--sources",selection.toString(),
            "--provider","synthetic","--model","unknown","--recipe",recipe.toString(),"--out",out.toString()}; }

    @Test void multisourceServiceCliReplayRelocationAndIndependentIdentityOffline() throws Exception {
        EgressGuard.assertInstalledAndTrips();EgressGuard.arm();
        byte[] manifest=Files.readAllBytes(bundle.resolve("manifest.json"));
        Path first=accept();byte[] saved=Files.readAllBytes(first);var stamp=Files.getLastModifiedTime(first);
        assertEquals(EXPECTED+".json",first.getFileName().toString());
        var store=ContextSnapshotStore.open(bundle);var result=ContextSnapshotStore.readAnalysis(first,store);
        assertEquals(2,result.claims().getFirst().evidence().size());
        for(var ref:result.claims().getFirst().evidence())assertFalse(store.content(ref,PreparationContext.MAX_READ_BYTES).isBlank());
        var sorted=store.context().units().stream().map(PreparationContext.Unit::id).sorted().toList();
        var configuration=new ArrayList<>(List.of("synthetic","unknown",""+sorted.size()));configuration.addAll(sorted);
        assertEquals(independent("analysis-acceptance-configuration/1",configuration),result.provider().configurationDigest());
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(recipe))),result.recipeDigest());
        var stdout=new ByteArrayOutputStream();var stderr=new ByteArrayOutputStream();
        assertEquals(0,CliMain.run(args(),new PrintStream(stdout),new PrintStream(stderr)),stderr.toString());
        assertEquals(first.toString(),stdout.toString().strip());assertArrayEquals(saved,Files.readAllBytes(first));assertEquals(stamp,Files.getLastModifiedTime(first));
        // Source order and every machine-local input/output path are absent from identity.
        var reverse=new ArrayList<>(sorted);Collections.reverse(reverse);Files.write(selection,ContextSnapshotStore.bytes(Map.of("sourceIds",reverse)));
        bundle=ContextSnapshotStore.importBundle(store,temp.resolve("relocated")).directory();
        draft=Files.move(draft,temp.resolve("moved-draft.json"));recipe=Files.move(recipe,temp.resolve("moved-recipe.txt"));out=temp.resolve("other-output");
        assertArrayEquals(saved,Files.readAllBytes(accept()));assertArrayEquals(manifest,Files.readAllBytes(bundle.resolve("manifest.json")));
        assertTrue(EgressGuard.violations().isEmpty(),EgressGuard.violations().toString());
    }

    private static String independent(String domain,List<String> fields) throws Exception {
        var hash=MessageDigest.getInstance("SHA-256");var all=new ArrayList<String>();all.add(domain);all.addAll(fields);
        for(String field:all) { byte[] bytes=field.getBytes(StandardCharsets.UTF_8);hash.update((bytes.length+":").getBytes(StandardCharsets.US_ASCII));hash.update(bytes); }
        return HexFormat.of().formatHex(hash.digest());
    }

    @Test void strictDraftTopLevelVersionsMissingUnknownDuplicatesAndTrailing() throws Exception {
        for(String key:List.of("version","claims","associations","issues")) { mutate(n->n.remove(key));rejected(); }
        for(String key:List.of("provider","model","digest","contextDigest","recipeDigest","approval","approved","usage","cost")) {
            mutate(n->n.put(key,"not-agent-owned"));rejected();
        }
        mutate(n->n.put("version","analysis-draft/2"));rejected();
        for(String invalid:List.of("{", "null", "[]", Files.readString(fixtures().resolve("analysis-draft.example.json"))+" {}",
                Files.readString(fixtures().resolve("analysis-draft.example.json")).replace("\"version\":", "\"version\":\"analysis-draft/1\",\"version\":"))) {
            Files.writeString(draft,invalid);rejected();
        }
    }

    @Test void strictNestedTypesAndMissingFieldsRejectWithoutCoercion() throws Exception {
        List<Consumer<ObjectNode>> invalid=List.of(
            n->claim(n).put("classification",0),n->claim(n).put("concept",42),n->claim(n).put("id"," "),
            n->evidence(n).put("first","1"),n->evidence(n).put("first",1.5),n->evidence(n).putNull("first"),
            n->((ObjectNode)evidence(n).get("descriptor")).put("notes","false"),
            n->((ObjectNode)evidence(n).get("descriptor")).put("page",1.5),
            n->evidence(n).put("extra",1),n->evidence(n).remove("last"),n->claim(n).remove("apiMentions"),
            n->claim(n).putNull("evidence"),n->n.putNull("associations"),n->n.withArray("issues").addNull());
        for(var mutation:invalid) { mutate(mutation);rejected(); }
    }

    @Test void emptyDuplicateInvalidOrForeignSelectionsReject() throws Exception {
        String id=ContextSnapshotStore.open(bundle).context().units().getFirst().id();
        for(String invalid:List.of("{}","{\"sourceIds\":[]}","{\"sourceIds\":null}","{\"sourceIds\":[1]}",
                "{\"sourceIds\":[\"bad\"]}","{\"sourceIds\":[\"s-"+"a".repeat(64)+"\"]}",
                "{\"sourceIds\":[\""+id+"\",\""+id+"\"]}","{\"sourceIds\":[],\"extra\":true}",
                "{\"sourceIds\":[],\"sourceIds\":[]}")) {
            Files.writeString(selection,invalid);rejected();
        }
    }

    @Test void invalidRangesDescriptorsStaleForeignAndUngroundedReferencesReject() throws Exception {
        List<Consumer<ObjectNode>> invalid=List.of(
            n->n.withArray("claims").removeAll(),n->claim(n).withArray("evidence").removeAll(),
            n->n.withArray("claims").add(claim(n).deepCopy()),
            n->evidence(n).put("first",0),n->evidence(n).put("last",9999),n->evidence(n).put("first",3),
            n->evidence(n).put("sourceHash","a".repeat(64)),n->evidence(n).put("sourceId","s-"+"a".repeat(64)),
            n->((ObjectNode)evidence(n).get("descriptor")).put("notes",true),
            n->((ObjectNode)n.withArray("associations").get(0)).put("fromClaim","missing"),
            n->((ObjectNode)n.withArray("associations").get(0)).put("targetSourceId","s-"+"a".repeat(64)),
            n->((ObjectNode)claim(n).withArray("apiMentions").get(0)).withArray("evidence").removeAll());
        for(var mutation:invalid) { mutate(mutation);rejected(); }
    }

    @Test void allReferenceKindsAndTargetsMustBeWithinSelection() throws Exception {
        String selected=evidence(original).get("sourceId").asText(),other=claim(original).withArray("evidence").get(1).get("sourceId").asText();
        Files.write(selection,ContextSnapshotStore.bytes(Map.of("sourceIds",List.of(selected))));
        assertEquals(AnalysisAcceptanceService.Code.OUT_OF_SELECTION,rejected().code());
        // Isolate association evidence, API evidence, and the association target in turn.
        mutate(n->claim(n).withArray("evidence").remove(1));
        assertEquals(AnalysisAcceptanceService.Code.OUT_OF_SELECTION,rejected().code());
        mutate(n->{ claim(n).withArray("evidence").remove(1);((ObjectNode)n.withArray("associations").get(0)).withArray("evidence").remove(1);
            ((ObjectNode)claim(n).withArray("apiMentions").get(0)).withArray("evidence").set(0,claim(original).withArray("evidence").get(1)); });
        assertEquals(AnalysisAcceptanceService.Code.OUT_OF_SELECTION,rejected().code());
        mutate(n->{ claim(n).withArray("evidence").remove(1);var a=(ObjectNode)n.withArray("associations").get(0);a.withArray("evidence").remove(1);a.put("targetSourceId",other); });
        assertEquals(AnalysisAcceptanceService.Code.OUT_OF_SELECTION,rejected().code());
    }

    @Test void missingOrCorruptSelectedSourcesRejectAndLeaveEvidenceUnchanged() throws Exception {
        var unit=ContextSnapshotStore.open(bundle).context().units().getFirst();Path blob=bundle.resolve("sources").resolve(unit.sourceHash());
        Files.writeString(blob,"corrupt");byte[] corrupt=Files.readAllBytes(blob);rejected();assertArrayEquals(corrupt,Files.readAllBytes(blob));
        Files.delete(blob);rejected();
    }

    @Test void depthArrayByteAndRecipeBoundsRejectBeforeSaving() throws Exception {
        Files.writeString(draft,"[".repeat(34)+"0"+"]".repeat(34));rejected();
        mutate(n->{ for(int i=0;i<=PreparationContext.MAX_UNITS;i++)n.withArray("issues").add("x"); });rejected();
        Files.write(draft,new byte[PreparationContext.MAX_BYTES+1]);rejected();
        Files.write(draft,JSON.writeValueAsBytes(original));Files.write(recipe,new byte[AnalysisAcceptanceService.MAX_RECIPE_BYTES+1]);rejected();
    }

    @Test void outputContainmentConflictsBusyAndMissingInputsReject() throws Exception {
        out=bundle.resolve("nested");assertEquals(AnalysisAcceptanceService.Code.OUTPUT_INSIDE_CONTEXT,rejected().code());
        out=temp.resolve("conflicts");Files.createDirectories(out);Path target=out.resolve(EXPECTED+".json");Files.writeString(target,"conflict");
        assertThrows(AnalysisAcceptanceService.Failure.class,this::accept);assertEquals("conflict",Files.readString(target));
        Files.delete(target);Files.createFile(out.resolve(".accept-analysis.lock"));
        assertEquals(AnalysisAcceptanceService.Code.OUTPUT_BUSY,assertThrows(AnalysisAcceptanceService.Failure.class,this::accept).code());
        out=temp.resolve("missing");Files.delete(recipe);rejected();
    }

    @Test void providerLabelsAndCliOptionsAreRequiredAndFailuresStayBounded() throws Exception {
        for(String label:List.of(""," ","x".repeat(4097)))assertThrows(AnalysisAcceptanceService.Failure.class,
                ()->new AnalysisAcceptanceService().accept(bundle,draft,selection,label,"unknown",recipe,out));
        for(String[] invalid:List.of(new String[]{"accept-analysis"},new String[]{"accept-analysis","--context"},
                new String[]{"accept-analysis","--bad","value"},new String[]{"accept-analysis","--out","a","--out","b"})) {
            var stdout=new ByteArrayOutputStream();var stderr=new ByteArrayOutputStream();
            assertEquals(2,CliMain.run(invalid,new PrintStream(stdout),new PrintStream(stderr)));
            assertEquals("",stdout.toString());assertTrue(stderr.toString().contains("INVALID_OPTIONS"));assertTrue(stderr.size()<160);
        }
        assertFalse(Files.exists(out));
    }

    @Test void escapingLinksAreRejected() throws Exception {
        Path link=temp.resolve("linked-output"),elsewhere=Files.createDirectory(temp.resolve("elsewhere"));
        try { Files.createSymbolicLink(link,elsewhere); }
        catch(FileSystemException unsupported) {
            assertEquals(0,new ProcessBuilder("cmd","/c","mklink","/J",link.toString(),elsewhere.toString()).redirectErrorStream(true).start().waitFor());
        }
        try {
            out=link.resolve("candidate");assertEquals(AnalysisAcceptanceService.Code.SOURCE_ESCAPE,rejected().code());
            out=temp.resolve("output");Files.copy(draft,elsewhere.resolve("draft.json"));draft=link.resolve("draft.json");
            assertEquals(AnalysisAcceptanceService.Code.SOURCE_ESCAPE,rejected().code());
        } finally { Files.deleteIfExists(link); }
    }
}
