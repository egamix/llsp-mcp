package com.luciadmcp.knowledge.cli;

import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.config.ApplicationConfig;
import com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore;
import com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource;
import com.luciadmcp.knowledge.embeddings.onnx.*;
import com.luciadmcp.knowledge.retrieval.CitedRetrieval;
import com.luciadmcp.knowledge.search.lucene.*;
import com.luciadmcp.knowledge.cli.pipeline.PipelineResult;
import com.luciadmcp.knowledge.mcp.*;
import java.nio.file.*;
import java.nio.channels.*;
import java.io.*;
import java.security.*;
import java.util.*;
import static com.luciadmcp.knowledge.mcp.Wire.map;

/** CLI-owned immutable bundles and atomic pointer. Every entry route calls admit(). */
public final class BundleRepository {
    private final ApplicationConfig config;
    private final byte[] key=new byte[32];
    private final java.util.function.Function<ModelFolder,Embedder> embedders;
    private final java.util.function.Function<RerankerFolder,Reranker> rerankers;
    private Embedder embedder;
    private Reranker reranker;
    private static final int QUERY_THREADS=4, RERANK_THREADS=Math.max(1,Math.min(8,Runtime.getRuntime().availableProcessors()));
    public BundleRepository(ApplicationConfig config) { this(config,folder->new OnnxEmbedder(folder,QUERY_THREADS)); }
    /** @param embedders loads the in-process query model */
    public BundleRepository(ApplicationConfig config,java.util.function.Function<ModelFolder,Embedder> embedders) {
        this(config,embedders,folder->new OnnxReranker(folder,RERANK_THREADS,OnnxReranker.Device.of(config.rerankDevice())));
    }
    /** @param rerankers loads the in-process cross-encoder named by {@code rerankModel} */
    public BundleRepository(ApplicationConfig config,java.util.function.Function<ModelFolder,Embedder> embedders,
            java.util.function.Function<RerankerFolder,Reranker> rerankers) {
        this.config=config;this.embedders=embedders;this.rerankers=rerankers;new SecureRandom().nextBytes(key);
    }
    /**
     * The configured cross-encoder, loaded once for every build. Empty when none is configured, or when it cannot load
     * and {@code lexicalFallback} lets hybrid search run without reranking; otherwise a load failure stops admission.
     */
    private synchronized Optional<Reranker> reranker() {
        if(config.rerankModel().isEmpty())return Optional.empty();
        if(reranker==null) {
            Path path=config.rerankModel().orElseThrow();
            try { reranker=rerankers.apply(RerankerFolder.open(path,config.rerankMaxTokens())); }
            catch(RuntimeException e) {
                if(!config.lexicalFallback())throw invalid("RERANKER_UNAVAILABLE: "+e.getMessage());
                System.err.println("Reranker unavailable; hybrid search runs without reranking: "+e.getMessage());
                return Optional.empty();
            }
            System.err.println("Reranking the top hybrid hits with model "+reranker.modelHash()+" from "+path+" ("+config.rerankMaxTokens()+" tokens per pair, on "+config.rerankDevice()+")");
        }
        return Optional.of(reranker);
    }
    /** Why vector search cannot run; the code is safe to show agents, the message is for the operator. */
    private static final class VectorsUnavailable extends RuntimeException {
        final String code;
        VectorsUnavailable(String code,String detail) { super(code+": "+detail);this.code=code; }
    }
    /** The query model is loaded once and kept for later builds of the same embedding space. */
    private synchronized Embedder embedder(EmbeddingFingerprint expected) {
        if(embedder==null || !embedder.model().equals(expected.model())) {
            Path path=config.embeddingModel().orElseThrow(()->new VectorsUnavailable("MODEL_NOT_CONFIGURED","set embeddingModel in application.yaml"));
            ModelFolder folder;
            try { folder=ModelFolder.open(path); }catch(RuntimeException e) { throw new VectorsUnavailable("MODEL_UNAVAILABLE",e.getMessage()); }
            if(!folder.model().equals(expected.model()))throw new VectorsUnavailable("FINGERPRINT_MISMATCH","the configured embedding model, tokenizer or text settings differ from the indexed vectors");
            Embedder loaded;
            try { loaded=embedders.apply(folder); }catch(RuntimeException e) { throw new VectorsUnavailable("MODEL_UNAVAILABLE",e.getMessage()); }
            // A superseded model may still answer requests on the old build, so it is left to the process to release.
            embedder=loaded;
        }
        return embedder;
    }
    public static WriterLock writer(Path root) {
        try { Files.createDirectories(root);return new WriterLock(root.resolve(".writer.lock")); }
        catch(IOException e) { throw invalid("WRITER_UNAVAILABLE"); }
    }
    public static final class WriterLock implements AutoCloseable {
        private final FileChannel channel;private final FileLock lock;
        WriterLock(Path path) throws IOException {
            channel=FileChannel.open(path,StandardOpenOption.CREATE,StandardOpenOption.WRITE);
            try { lock=channel.tryLock();if(lock==null)throw new IOException(); }
            catch(IOException|OverlappingFileLockException e) { channel.close();throw invalid("WRITER_BUSY"); }
        }
        public void close() { try { lock.release();channel.close(); }catch(IOException e) { throw invalid("WRITER_UNAVAILABLE"); } }
    }
    private static IllegalStateException invalid(String reason) { return new IllegalStateException("BUILD_INVALID: "+reason); }
    private Path bundle(String sdk,String build) {
        if(sdk==null || !sdk.matches("[A-Za-z0-9][A-Za-z0-9._+-]{0,127}") || build==null || !build.matches("b-[a-f0-9]{64}"))throw invalid("INVALID_SCOPE");
        return config.indexRoot().resolve(sdk).resolve(build);
    }
    private static Optional<String> embeddingDigest(IndexManifest manifest) { return Optional.ofNullable(manifest.embedding()).map(EmbeddingFingerprint::digest); }
    public Path publish(PipelineResult result) {
        if(result.aborted() || result.failures().stream().anyMatch(f->f.severity().name().equals("BUILD_INVALIDATING")))throw invalid("BUILD_INVALIDATING_OUTCOME");
        var context=result.buildContext();var destination=bundle(context.sdkVersion(),context.buildId());
        if(Files.exists(destination)) { try(var handle=scoped(admit(destination,BuildValidator.Operation.CLI,false,true),context.sdkVersion(),context.buildId())) {
            // The build ID names the model, not the vectors, so other vectors can arrive for a sealed build.
            if(!embeddingDigest(handle.manifest).equals(embeddingDigest(result.manifest())))
                throw invalid("EMBEDDING_DIFFERS: "+context.buildId()+" is already published with different vectors; the sealed bundle was not changed");
            return destination;
        } }
        Path temporary=config.indexRoot().resolve(".publishing").resolve(UUID.randomUUID().toString());
        try {
            Files.createDirectories(temporary);
            Files.copy(context.catalogDbPath(),temporary.resolve("catalog.sqlite"));
            copyTree(context.lexicalIndexPath(),temporary.resolve("lexical-index"));
            if(result.manifest().capabilities().contains(IndexManifest.VECTOR_SEARCH))copyTree(context.vectorIndexPath(),temporary.resolve("vector-index"));
            String approved=com.luciadmcp.knowledge.cli.preparation.ApprovedAnalysis.DIRECTORY;
            if(result.manifest().capabilities().contains(IndexManifest.EXPLANATIONS))
                copyTree(context.stagingDir().resolve(approved),temporary.resolve(approved));
            Path report=context.stagingDir().getParent().getParent().resolve(context.buildId()).resolve("ingestion-report.json");
            Files.copy(report,temporary.resolve("ingestion-report.json"));
            Files.write(temporary.resolve("manifest.json"),Wire.bytes(result.manifest()));
            Files.write(temporary.resolve("bundle.json"),Wire.bytes(map("bundleVersion",1,"assets",inventory(temporary))));
            try(var candidate=admit(temporary,BuildValidator.Operation.CLI,false,true)) { }
            Files.createDirectories(destination.getParent());
            Files.move(temporary,destination,StandardCopyOption.ATOMIC_MOVE);
            return destination;
        }catch(IOException e) { throw invalid("PUBLICATION_FAILED"); }
    }
    private static void copyTree(Path from,Path to) throws IOException {
        try(var paths=Files.walk(from,8)) {
            for(Path p:paths.toList()) {
                if(Files.isSymbolicLink(p))throw invalid("LINK_ASSET");
                Path dest=to.resolve(from.relativize(p));
                if(Files.isDirectory(p))Files.createDirectories(dest);else if(Files.isRegularFile(p))Files.copy(p,dest);else throw invalid("INVALID_ASSET");
            }
        }
    }
    public void activate(String sdk,String build) {
        Path candidate=bundle(sdk,build);
        try(var admitted=scoped(admit(candidate,BuildValidator.Operation.ACTIVATION),sdk,build)) {
            Path temporary=config.indexRoot().resolve(".active-"+UUID.randomUUID()+".json");
            Files.write(temporary,Wire.bytes(map("pointerVersion",1,"source",config.sourceDefault(),"sdkVersion",sdk,"buildId",build)),StandardOpenOption.CREATE_NEW);
            try(var channel=FileChannel.open(temporary,StandardOpenOption.WRITE)) { channel.force(true); }
            Files.move(temporary,config.indexRoot().resolve("active.json"),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        }catch(IOException e) { throw invalid("ATOMIC_ACTIVATION_FAILED"); }
    }
    private com.fasterxml.jackson.databind.JsonNode pointer() { return read(config.indexRoot().resolve("active.json"),16384); }
    public Handle current(BuildValidator.Operation operation) { return current(pointer(),operation); }
    private Handle current(com.fasterxml.jackson.databind.JsonNode pointer,BuildValidator.Operation operation) {
        if(pointer.size()!=4 || pointer.path("pointerVersion").asInt()!=1 || !pointer.path("source").asText().equals(config.sourceDefault()))throw invalid("ACTIVE_POINTER");
        return scoped(admit(bundle(pointer.path("sdkVersion").asText(),pointer.path("buildId").asText()),operation),pointer.path("sdkVersion").asText(),pointer.path("buildId").asText());
    }
    public Handle validate(String sdk,String build) { return scoped(admit(bundle(sdk,build),BuildValidator.Operation.CLI),sdk,build); }
    private static Handle scoped(Handle handle,String sdk,String build) {
        if(!handle.manifest.sdkVersion().equals(sdk) || !handle.manifest.buildId().equals(build)) { handle.close();throw invalid("INVALID_SCOPE"); }return handle;
    }
    /** Checks a sealed bundle wherever it lies. CLI admission reads no serving configuration. */
    public static Handle inspect(Path directory) { return new BundleRepository((ApplicationConfig)null).admit(directory,BuildValidator.Operation.CLI); }
    /**
     * Checks a sealed bundle as a source of records for another build. The keyword index is left out: the new build
     * makes its own, so an index in an older format does not stop reuse. The handle has no tools.
     */
    public static Handle inspectRecords(Path directory) {
        return new BundleRepository((ApplicationConfig)null).admit(directory,BuildValidator.Operation.CLI,true,false);
    }
    public Handle admit(Path directory,BuildValidator.Operation operation) {
        return admit(directory,operation,true,true);
    }

    private Handle admit(Path directory,BuildValidator.Operation operation,boolean allowLegacySampleCardLabels,boolean keywordIndex) {
        SqliteSymbolSource source=null;LuceneLexicalIndex index=null;LuceneVectorIndex vectorIndex=null;SqliteRelationshipStore graph=null;
        try {
            if(!Files.isDirectory(directory) || Files.isSymbolicLink(directory))throw invalid("BUNDLE_UNAVAILABLE");
            var seal=read(directory.resolve("bundle.json"),1048576);
            if(seal.size()!=2 || seal.path("bundleVersion").asInt()!=1 || !seal.path("assets").equals(Wire.JSON.valueToTree(inventory(directory))))throw invalid("BUNDLE_INTEGRITY");
            var manifestNode=read(directory.resolve("manifest.json"),65536);Wire.validate("manifest",manifestNode);
            IndexManifest manifest=Wire.JSON.treeToValue(manifestNode,IndexManifest.class);
            boolean explanations=manifest.capabilities().contains(IndexManifest.EXPLANATIONS);
            boolean vectors=manifest.capabilities().contains(IndexManifest.VECTOR_SEARCH);
            if(vectors!=(manifest.embedding()!=null) || !manifest.capabilities().equals(IndexManifest.documentationCapabilities(explanations,vectors)) || !ContractVersions.PROFILE.equals(manifest.profile()) || !ContentHashes.runtimeFingerprint().equals(manifest.runtimeDigest())
                || !ContentHashes.recipeFingerprint(ContractVersions.PROFILE,List.of()).equals(manifest.recipeDigest())
                || !manifest.buildId().equals("b-"+manifest.inputDigest()))throw invalid("INCOMPATIBLE_PROFILE");
            var report=read(directory.resolve("ingestion-report.json"),Wire.MAX_REPORT_BYTES);Wire.validate("ingestion-report",report);
            if(!report.path("buildId").asText().equals(manifest.buildId()) || !report.path("sdkVersion").asText().equals(manifest.sdkVersion())
                || !report.path("toolchainFingerprint").asText().equals(manifest.toolchainFingerprint()) || !report.path("profile").asText().equals(manifest.profile()) || !report.path("runtimeFingerprint").asText().equals(manifest.runtimeDigest())
                || !report.path("recipeFingerprint").asText().equals(manifest.recipeDigest()) || !report.path("capabilityFingerprint").asText().equals(manifest.capabilityFingerprint())
                || report.path("aborted").asBoolean())throw invalid("REPORT_BINDING");
            for(var f:report.path("failures"))if(f.path("severity").asText().equals("BUILD_INVALIDATING"))throw invalid("BUILD_INVALIDATING_OUTCOME");
            for(String required:vectors?List.of("CATALOG","RELATIONSHIPS","LEXICAL_INDEX","EMBEDDINGS","VECTOR_INDEX","VALIDATION"):List.of("CATALOG","RELATIONSHIPS","LEXICAL_INDEX","VALIDATION")) {
                boolean done=false;for(var stage:report.path("stages"))if(stage.path("stage").asText().equals(required))done=Set.of("COMPLETED","SKIPPED_ON_RESUME").contains(stage.path("status").asText()) || required.equals("CATALOG")&&stage.path("status").asText().equals("FAILED");
                if(!done)throw invalid("INCOMPLETE_STAGING");
            }
            source=new SqliteSymbolSource(directory.resolve("catalog.sqlite"),operation);source.verifyManifest(manifest);
            if(keywordIndex) { index=new LuceneLexicalIndex(directory.resolve("lexical-index"),LexicalIndex.Binding.of(source));index.verifyIntegrity(); }
            Optional<CitedRetrieval.Vectors> search=Optional.empty();String fallback=null;Optional<Reranker> rerank=Optional.empty();
            if(vectors) {
                if(!report.path("embeddings").path("fingerprint").asText().equals(manifest.embedding().digest()))throw invalid("REPORT_BINDING");
                vectorIndex=new LuceneVectorIndex(directory.resolve("vector-index"),VectorIndex.Binding.of(source,manifest.embedding()));vectorIndex.verifyIntegrity();
                if(operation==BuildValidator.Operation.STARTUP || operation==BuildValidator.Operation.RELOAD)
                    try { search=Optional.of(new CitedRetrieval.Vectors(embedder(manifest.embedding()),vectorIndex,manifest.embedding())); }
                    catch(VectorsUnavailable e) { if(!config.lexicalFallback())throw invalid("VECTOR_SEARCH_UNAVAILABLE: "+e.getMessage());fallback=e.code; }
            }
            if(operation==BuildValidator.Operation.STARTUP || operation==BuildValidator.Operation.RELOAD)rerank=reranker();
            graph=new SqliteRelationshipStore(directory.resolve("catalog.sqlite"),manifest.buildId(),new RelationshipScope(manifest.sdkVersion()),key);
            com.luciadmcp.knowledge.cli.preparation.ExplanationCompiler.verify(
                    directory.resolve(com.luciadmcp.knowledge.cli.preparation.ApprovedAnalysis.DIRECTORY),
                    explanations,source,allowLegacySampleCardLabels);
            boolean complete=report.path("completion").asText().equals("COMPLETE_FOR_PROFILE");
            if(!keywordIndex)return new Handle(directory,manifest,source,null,vectorIndex,graph,null);
            var status=new ReadTools.Status(operation==BuildValidator.Operation.CLI?"VALIDATED":"ACTIVE",manifest,report,fallback);
            return new Handle(directory,manifest,source,index,vectorIndex,graph,new ReadTools(source,source,index,graph,status,search,rerank,key,complete,
                complete?"Complete for implemented ingestion profile; independent expectations may be unavailable":"Partial ingestion coverage; inspect ingestion report"));
        }catch(Exception e) {
            if(graph!=null)graph.close();if(index!=null)index.close();if(vectorIndex!=null)vectorIndex.close();if(source!=null)source.close();
            if(e instanceof IllegalStateException s && s.getMessage()!=null && s.getMessage().startsWith("BUILD_INVALID:"))throw s;
            throw invalid("INCOMPATIBLE_OR_CORRUPT_BUNDLE");
        }
    }
    private static com.fasterxml.jackson.databind.JsonNode read(Path path,int max) {
        try(var in=Files.newInputStream(path)) { byte[] bytes=in.readNBytes(max+1);if(bytes.length>max)throw invalid("METADATA_LIMIT");return Wire.JSON.readTree(bytes); }
        catch(IOException e) { throw invalid("METADATA_UNAVAILABLE"); }
    }
    private static Map<String,String> inventory(Path root) throws IOException {
        var assets=new TreeMap<String,String>();long bytes=0;
        try(var paths=Files.walk(root,8)) {
            var iterator=paths.iterator();int entries=0;
            while(iterator.hasNext()) {
                Path path=iterator.next();if(++entries>4096 || Files.isSymbolicLink(path))throw invalid("ASSET_LIMIT_OR_LINK");
                if(Files.isDirectory(path))continue;if(!Files.isRegularFile(path))throw invalid("INVALID_ASSET");
                String relative=root.relativize(path).toString().replace('\\','/');if(relative.equals("bundle.json"))continue;
                if((bytes+=Files.size(path))>32L*1024*1024*1024)throw invalid("BUNDLE_BYTE_LIMIT");
                MessageDigest digest;try { digest=MessageDigest.getInstance("SHA-256"); }catch(NoSuchAlgorithmException e) { throw new AssertionError(e); }
                try(var in=Files.newInputStream(path)) { byte[] block=new byte[65536];int n;while((n=in.read(block))!=-1)digest.update(block,0,n); }
                assets.put(relative,HexFormat.of().formatHex(digest.digest()));
            }
        }
        if(!assets.containsKey("catalog.sqlite") || !assets.containsKey("manifest.json") || !assets.containsKey("ingestion-report.json") || assets.keySet().stream().noneMatch(p->p.startsWith("lexical-index/")))throw invalid("MISSING_REQUIRED_ASSET");
        return assets;
    }
    public static final class Handle implements AutoCloseable {
        public final Path path;public final IndexManifest manifest;public final ReadTools tools;
        private final SqliteSymbolSource source;private final LuceneLexicalIndex index;private final LuceneVectorIndex vectors;private final SqliteRelationshipStore graph;
        Handle(Path path,IndexManifest manifest,SqliteSymbolSource source,LuceneLexicalIndex index,LuceneVectorIndex vectors,SqliteRelationshipStore graph,ReadTools tools) {
            this.path=path;this.manifest=manifest;this.source=source;this.index=index;this.vectors=vectors;this.graph=graph;this.tools=tools;
        }
        /** Read-only catalog port of this admitted build; valid until the handle closes. */
        public SymbolSource symbols() { return source; }
        public void close() { try { graph.close(); }finally { try { if(index!=null)index.close(); }finally { try { if(vectors!=null)vectors.close(); }finally { source.close(); } } } }
    }
    /** Publication swaps ownership; old handles close only after their last request lease. */
    public static final class Serving implements AutoCloseable {
        private final BundleRepository repository;private Entry current;private boolean closed;private com.fasterxml.jackson.databind.JsonNode observed;
        private static final class Entry { final Handle handle;int readers;boolean retired;Entry(Handle h) { handle=h; } }
        public Serving(BundleRepository repository) {
            this.repository=repository;var pointer=repository.pointer();
            current=new Entry(repository.current(pointer,BuildValidator.Operation.STARTUP));observed=pointer;
        }
        public synchronized Lease lease() { if(closed)throw invalid("SERVICE_CLOSED");current.readers++;return new Lease(current); }
        public boolean reloadIfChanged() {
            try { synchronized(this) { if(closed)return false;if(repository.pointer().equals(observed))return true; } }
            catch(RuntimeException e) { return false; }
            return reload();
        }
        public boolean reload() {
            Handle replacement;com.fasterxml.jackson.databind.JsonNode pointer;
            try { pointer=repository.pointer();replacement=repository.current(pointer,BuildValidator.Operation.RELOAD); }
            catch(RuntimeException e) { return false; }
            synchronized(this) {
                if(closed) { replacement.close();return false; }
                if(replacement.path.equals(current.handle.path)) { replacement.close();observed=pointer;return true; }
                Entry old=current;current=new Entry(replacement);observed=pointer;old.retired=true;if(old.readers==0)old.handle.close();return true;
            }
        }
        public final class Lease implements AutoCloseable {
            private Entry entry;Lease(Entry e) { entry=e; }
            public ReadTools tools() { return entry.handle.tools; }
            public IndexManifest manifest() { return entry.handle.manifest; }
            public void close() { synchronized(Serving.this) { if(entry!=null) { if(--entry.readers==0 && entry.retired)entry.handle.close();entry=null; } } }
        }
        public synchronized void close() { if(closed)return;closed=true;current.retired=true;if(current.readers==0)current.handle.close(); }
    }
}
