package com.luciadmcp.knowledge.cli.preparation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.luciadmcp.knowledge.cli.CliMain;
import com.luciadmcp.knowledge.domain.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Predicate;

/** Shared synthetic grounding rubric: bundle preparation, draft expansion and an in-memory catalog port. */
final class RubricSupport {
    static final ObjectMapper JSON=new ObjectMapper();
    static final String SDK="rubric-1";
    private RubricSupport() { }

    static Path rubric() {
        for(Path dir=Path.of("").toAbsolutePath();dir!=null;dir=dir.getParent()) {
            Path candidate=dir.resolve("docs/contracts/fixtures/contextual/rubric");
            if(Files.isDirectory(candidate))return candidate;
        }
        throw new IllegalStateException("rubric fixtures missing");
    }
    static JsonNode cases() throws IOException { return JSON.readTree(rubric().resolve("rubric.json").toFile()).get("cases"); }

    /** Prepares samples + guides into one bundle through the CLI, exactly as an operator would. */
    static ContextSnapshotStore prepare(Path samples,Path guides,Path out,String sdk) {
        var stdout=new ByteArrayOutputStream();var stderr=new ByteArrayOutputStream();
        int code=CliMain.run(new String[]{"prepare-context","--samples",samples.toString(),"--guides",guides.toString(),
                "--layout",rubric().resolve("layout.json").toString(),"--out",out.toString(),"--sdk-version",sdk},new PrintStream(stdout),new PrintStream(stderr));
        if(code!=0)throw new AssertionError(stderr.toString());
        return ContextSnapshotStore.open(Path.of(stdout.toString().strip()));
    }
    static ContextSnapshotStore prepare(Path out) { return prepare(rubric().resolve("samples"),rubric().resolve("guides"),out,SDK); }

    static PreparationContext.Unit unit(ContextStore store,String path) {
        return store.context().units().stream().filter(u->u.path().equals(path)).findFirst().orElseThrow(()->new AssertionError(path));
    }
    static List<PreparationContext.Evidence> evidence(ContextStore store,JsonNode refs) {
        var out=new ArrayList<PreparationContext.Evidence>();
        for(var ref:refs) { var u=unit(store,ref.get(0).asText());out.add(new PreparationContext.Evidence(u.id(),u.sourceHash(),ref.get(1).asInt(),ref.get(2).asInt(),u.descriptor())); }
        return out;
    }
    static AnalysisPackage.Claim claim(ContextStore store,JsonNode c) {
        var claim=c.get("claim");var mentions=new ArrayList<AnalysisPackage.ApiMention>();
        for(var m:claim.get("apiMentions"))mentions.add(new AnalysisPackage.ApiMention(m.get("token").asText(),evidence(store,m.get("evidence"))));
        return new AnalysisPackage.Claim(c.get("id").asText(),AnalysisPackage.Classification.valueOf(claim.get("classification").asText()),
                claim.get("concept").asText(),claim.get("explanation").asText(),evidence(store,claim.get("evidence")),mentions);
    }
    static List<AnalysisPackage.Association> associations(ContextStore store,JsonNode c) {
        var out=new ArrayList<AnalysisPackage.Association>();
        for(var a:c.get("associations"))out.add(new AnalysisPackage.Association(AnalysisPackage.AssociationType.valueOf(a.get("type").asText()),
                c.get("id").asText(),unit(store,a.get("target").asText()).id(),evidence(store,a.get("evidence"))));
        return out;
    }
    /** Writes an analysis-draft/1 file and a selection of every retained source for the chosen cases. */
    static void draft(ContextStore store,Predicate<JsonNode> include,Path draft,Path selection) throws IOException {
        var claims=new ArrayList<AnalysisPackage.Claim>();var links=new ArrayList<AnalysisPackage.Association>();
        for(var c:cases())if(include.test(c)) { claims.add(claim(store,c));links.addAll(associations(store,c)); }
        Files.write(draft,ContextSnapshotStore.bytes(Map.of("version","analysis-draft/1","claims",claims,"associations",links,"issues",List.of())));
        Files.write(selection,ContextSnapshotStore.bytes(Map.of("sourceIds",store.context().units().stream().map(PreparationContext.Unit::id).toList())));
    }
    /** Accepts the chosen non-forged cases through the real acceptance operation. */
    static Path accept(ContextSnapshotStore store,Predicate<JsonNode> include,Path work,String model,String recipeText) throws IOException {
        return accept(store,include,work,model,recipeText,null);
    }
    /** As above, but with an explicit source selection (null selects every retained source). */
    static Path accept(ContextSnapshotStore store,Predicate<JsonNode> include,Path work,String model,String recipeText,List<String> sourceIds) throws IOException {
        Files.createDirectories(work);
        Path draft=work.resolve("draft.json"),selection=work.resolve("selection.json"),recipe=work.resolve("recipe.txt");
        draft(store,c->!c.get("forged").asBoolean() && include.test(c),draft,selection);Files.writeString(recipe,recipeText);
        if(sourceIds!=null)Files.write(selection,ContextSnapshotStore.bytes(Map.of("sourceIds",sourceIds)));
        return new AnalysisAcceptanceService().accept(store.directory(),draft,selection,"rubric",model,recipe,work.resolve("candidates"));
    }
    /** Forged cases cite locations acceptance rejects; the package is written directly to exercise the checker. */
    static Path forged(ContextSnapshotStore store,Path candidates) throws IOException {
        var claims=new ArrayList<AnalysisPackage.Claim>();var links=new ArrayList<AnalysisPackage.Association>();
        for(var c:cases())if(c.get("forged").asBoolean()) { claims.add(claim(store,c));links.addAll(associations(store,c)); }
        var analysis=AnalysisPackage.create(store.context().digest(),new AnalysisPackage.Provider("rubric","unknown",ContentHashes.sourceHash(new byte[0])),
                ContentHashes.sourceHash(new byte[0]),claims,links,List.of());
        Files.createDirectories(candidates);
        return Files.write(candidates.resolve(analysis.digest()+".json"),ContextSnapshotStore.bytes(analysis));
    }

    static MemoryCatalog catalog() throws IOException { return catalog(SDK); }
    static MemoryCatalog catalog(String sdk) throws IOException {
        var records=new ArrayList<CatalogRecord>();
        for(var r:JSON.readTree(rubric().resolve("catalog.json").toFile()).get("records")) {
            String key=r.get(0).asText(),kind=r.get(1).asText();int hash=key.indexOf('#');
            String owner=hash<0?key:key.substring(0,hash),member=hash<0?"":key.substring(hash+1);
            String simple=hash<0?owner.substring(owner.lastIndexOf('.')+1):member.substring(0,member.indexOf('(')<0?member.length():member.indexOf('('));
            records.add(new CatalogRecord(sdk,key,kind,owner,simple,owner.replace('.','/')+".html",hash<0?"class-description":member));
        }
        return new MemoryCatalog(sdk,records);
    }

    /** Read-only in-memory catalog port with the same lookups the published SQLite source offers. */
    static final class MemoryCatalog implements SymbolSource {
        private final SymbolSourceBinding binding;private final TreeMap<String,StoredCatalogRecord> records=new TreeMap<>();
        MemoryCatalog(String sdk,List<CatalogRecord> catalog) {
            binding=new SymbolSourceBinding(sdk,"b-"+sha("build:"+sdk),sha("capabilities"));
            for(var r:catalog)records.put(sha(r.canonicalKey()),new StoredCatalogRecord(sha(r.canonicalKey()),r));
        }
        @Override public SymbolSourceBinding binding() { return binding; }
        @Override public Optional<StoredCatalogRecord> canonical(String key) { return records.values().stream().filter(r->r.record().canonicalKey().equals(key)).findFirst(); }
        @Override public List<StoredCatalogRecord> after(String recordId,int limit) { return records.tailMap(recordId,false).values().stream().limit(limit).toList(); }
        @Override public Optional<StoredCatalogRecord> byRecordId(String recordId) { return Optional.ofNullable(records.get(recordId)); }
        @Override public Optional<List<StoredCatalogRecord>> bySimpleName(String name,int limit) {
            return Optional.of(records.values().stream().filter(r->r.record().simpleName().equals(name)).limit(limit).toList());
        }
        @Override public void close() { }
    }
    static String sha(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch(Exception e) { throw new AssertionError(e); }
    }

    /** Grades a saved candidate against the in-memory catalog and saves the sidecar beside it. */
    static GroundingCheckService.Report check(ContextSnapshotStore store,Path analysisFile,SymbolSource catalog) throws IOException {
        var analysis=ContextSnapshotStore.read(analysisFile,AnalysisPackage.class,PreparationContext.MAX_BYTES);
        var report=new GroundingCheckService().grade(store,analysis,catalog);
        GroundingCheckService.write(analysisFile.getParent(),report);return report;
    }
}
