package com.luciadmcp.knowledge.cli.preparation;

import com.fasterxml.jackson.core.*;
import com.fasterxml.jackson.databind.*;
import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.ingest.examples.ContextPreparationService;
import java.io.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;
import static com.luciadmcp.knowledge.domain.PreparationContext.*;

/** Self-contained content-addressed offline bundle. No active-store or provider access. */
public final class ContextSnapshotStore implements ContextStore {
    private static final ObjectMapper JSON=new ObjectMapper(JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(32).maxStringLength(MAX_BYTES).build())
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES).enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);
    static {
        // Jackson's scalar flag excludes String targets: explicitly reject numbers/booleans as text.
        var text=JSON.coercionConfigFor(com.fasterxml.jackson.databind.type.LogicalType.Textual);
        for(var shape:List.of(com.fasterxml.jackson.databind.cfg.CoercionInputShape.Integer,
                com.fasterxml.jackson.databind.cfg.CoercionInputShape.Float,com.fasterxml.jackson.databind.cfg.CoercionInputShape.Boolean))
            text.setCoercion(shape,com.fasterxml.jackson.databind.cfg.CoercionAction.Fail);
    }
    private final Path directory;
    private final PreparationContext context;
    /**
     * Lines of each blob already read and verified through this store. Citations read the same files many times;
     * a file whose size or modified time changed since, or that is gone, is read and verified again.
     */
    private record Verified(long size,java.nio.file.attribute.FileTime modified,String[] lines) {}
    private final Map<String,Verified> verified=new java.util.concurrent.ConcurrentHashMap<>();
    private ContextSnapshotStore(Path directory,PreparationContext context) { this.directory=directory;this.context=context; }
    public Path directory() { return directory; }
    @Override public PreparationContext context() { return context; }
    /** Copy retained evidence into a new independent bundle; never retain a pointer to another store. */
    public static ContextSnapshotStore importBundle(ContextSnapshotStore source,Path output) {
        Path out=canonical(output);
        if(out.startsWith(canonical(source.directory)))throw invalid("OUTPUT_INSIDE_INPUT");
        var blobs=new TreeMap<String,byte[]>();long total=0;
        for(var u:source.context.units())if(!blobs.containsKey(u.sourceHash())) {
            byte[] content=source.blob(u);total+=content.length;
            if(total>ContextPreparationService.MAX_SOURCE_BYTES)throw invalid("SOURCE_BYTES_LIMIT");blobs.put(u.sourceHash(),content);
        }
        return write(out,source.context,blobs);
    }
    public static ContextPreparationService.BundleWriter writer(Path output,Path samples) {
        Path out=canonical(output),input=canonical(samples);
        if(out.startsWith(input))throw invalid("OUTPUT_INSIDE_INPUT");
        return (context,blobs)->write(out,context,blobs);
    }
    public static Path canonical(Path path) {
        Path abs=path.toAbsolutePath().normalize();
        try {
            Path ancestor=abs;while(!Files.exists(ancestor,LinkOption.NOFOLLOW_LINKS))ancestor=ancestor.getParent();
            return ancestor.toRealPath().resolve(ancestor.relativize(abs)).normalize();
        } catch(IOException e) { throw new UncheckedIOException("PATH_UNAVAILABLE",e); }
    }
    private static ContextSnapshotStore write(Path output,PreparationContext context,Map<String,byte[]> blobs) {
        byte[] manifest=bytes(context);if(manifest.length>MAX_BYTES)throw invalid("SNAPSHOT_TOO_LARGE");
        long total=0;
        for(byte[] blob:blobs.values()) {
            if(blob==null||blob.length>SourceAdmission.MAX_FILE_BYTES)throw invalid("SOURCE_BYTES_LIMIT");
            total+=blob.length;if(total>ContextPreparationService.MAX_SOURCE_BYTES)throw invalid("SOURCE_BYTES_LIMIT");
        }
        var expected=new HashSet<String>();for(var u:context.units()) {
            expected.add(u.sourceHash());byte[] b=blobs.get(u.sourceHash());
            if(b==null)throw invalid("MISSING_BLOB");verifyBlob(u,b);
        }
        if(!expected.equals(blobs.keySet()))throw invalid("FOREIGN_BLOB");
        Path target=output.resolve(context.digest()),temp=null;
        try {
            Files.createDirectories(output);
            if(Files.exists(target,LinkOption.NOFOLLOW_LINKS))return existing(target,context);
            temp=Files.createDirectory(output.resolve(".context-"+UUID.randomUUID()));Files.createDirectory(temp.resolve("sources"));
            for(var e:blobs.entrySet())Files.write(temp.resolve("sources").resolve(e.getKey()),e.getValue(),StandardOpenOption.CREATE_NEW);
            Files.write(temp.resolve("manifest.json"),manifest,StandardOpenOption.CREATE_NEW);
            try { Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE);temp=null; }
            catch(FileAlreadyExistsException race) { return existing(target,context); }
            return open(target);
        }catch(IOException e) { throw new UncheckedIOException("SNAPSHOT_WRITE_FAILED",e); }
        finally {
            if(temp!=null)try {
                // Only this invocation's newly created, flat staging bundle is removed.
                try(var stream=Files.newDirectoryStream(temp.resolve("sources"))) { for(Path p:stream)Files.delete(p); }
                Files.deleteIfExists(temp.resolve("manifest.json"));Files.delete(temp.resolve("sources"));Files.delete(temp);
            }catch(IOException ignored) { /* original failure is retained; staging is never an admitted bundle */ }
        }
    }
    private static ContextSnapshotStore existing(Path target,PreparationContext context) {
        var store=open(target);if(!store.context.equals(context))throw invalid("CONFLICTING_DIGEST_OVERWRITE");return store;
    }
    public static ContextSnapshotStore open(Path directory) {
        try {
            Path root=directory.toAbsolutePath().normalize();
            if(Files.isSymbolicLink(root)||!Files.isDirectory(root))throw invalid("INVALID_BUNDLE");
            PreparationContext context=read(root.resolve("manifest.json"),PreparationContext.class,MAX_BYTES);
            if(!root.getFileName().toString().equals(context.digest()))throw invalid("CONTEXT_DIGEST_MISMATCH");
            var store=new ContextSnapshotStore(root,context);
            var metrics=new HashMap<String,int[]>();
            long total=0;
            for(var u:context.units()) {
                if(!metrics.containsKey(u.sourceHash())) {
                    total+=u.bytes();if(total>ContextPreparationService.MAX_SOURCE_BYTES)throw invalid("SOURCE_BYTES_LIMIT");
                    byte[] content=store.blob(u);metrics.put(u.sourceHash(),new int[]{content.length,u.lines()});
                }
                int[] measured=metrics.get(u.sourceHash());
                if(u.bytes()!=measured[0]||u.lines()!=measured[1])throw invalid("ALTERED_BLOB_METADATA");
            }
            return store;
        }catch(IOException e) { throw new UncheckedIOException("CONTEXT_UNAVAILABLE",e); }
    }
    /** Published snapshots retain only byte sources required by the approved analysis. */
    static ContextSnapshotStore openRetained(Path directory) {
        try {
            var context = read(directory.resolve("manifest.json"), PreparationContext.class, MAX_BYTES);
            return new ContextSnapshotStore(directory, context);
        } catch (IOException e) {
            throw new UncheckedIOException("RETAINED_CONTEXT_UNAVAILABLE", e);
        }
    }
    void retain(Path target, Set<String> sources) throws IOException {
        Path sourceDir = target.resolve("sources");
        Files.createDirectories(sourceDir);
        var written = new HashSet<String>();
        for (var unit : context.units())
            if (sources.contains(unit.id()) && written.add(unit.sourceHash()))
                Files.write(sourceDir.resolve(unit.sourceHash()), blob(unit));
        Files.write(target.resolve("manifest.json"), bytes(context));
    }
    private byte[] blob(Unit unit) {
        try {
            Path path=directory.resolve("sources").resolve(unit.sourceHash());
            if(!path.toRealPath().startsWith(directory.toRealPath()) || Files.isSymbolicLink(path.getParent()) || Files.isSymbolicLink(path))throw invalid("SOURCE_ESCAPE");
            byte[] content=bounded(path,SourceAdmission.MAX_FILE_BYTES);
            verifyBlob(unit,content);return content;
        }catch(IOException e) { throw invalid("MISSING_BLOB"); }
    }
    private String[] lines(Unit unit) {
        java.nio.file.attribute.BasicFileAttributes now;
        try { now=Files.readAttributes(directory.resolve("sources").resolve(unit.sourceHash()),java.nio.file.attribute.BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS); }
        catch(IOException e) { throw invalid("MISSING_BLOB"); }
        var known=verified.get(unit.sourceHash());
        if(known!=null && now.isRegularFile() && known.size()==now.size() && known.modified().equals(now.lastModifiedTime()))return known.lines();
        String[] lines=decode(blob(unit)).split("\\r?\\n",-1);
        verified.put(unit.sourceHash(),new Verified(now.size(),now.lastModifiedTime(),lines));
        return lines;
    }
    private static void verifyBlob(Unit unit,byte[] content) {
        if(content.length!=unit.bytes() || !ContentHashes.sourceHash(content).equals(unit.sourceHash())
                || decode(content).split("\\r?\\n",-1).length!=unit.lines())throw invalid("ALTERED_BLOB");
    }
    @Override public Page units(Cursor cursor,int limit,int maxBytes) {
        bounds(limit,maxBytes);
        if(cursor!=null && (!context.digest().equals(cursor.inventoryDigest()) || cursor.afterId()==null
                || !cursor.afterId().isEmpty() && context.units().stream().noneMatch(u->u.id().equals(cursor.afterId()))))throw invalid("STALE_CURSOR");
        String after=cursor==null?"":cursor.afterId();var result=new ArrayList<Unit>();
        var remaining=context.units().stream().filter(u->u.id().compareTo(after)>0).toList();
        for(var u:remaining) {
            var candidate=new ArrayList<>(result);candidate.add(u);
            Cursor next=candidate.size()<remaining.size()?new Cursor(context.digest(),u.id()):null;
            if(bytes(new Page(candidate,next)).length>maxBytes) { if(result.isEmpty())throw invalid("READ_BUDGET");break; }
            result.add(u);if(result.size()==limit)break;
        }
        return new Page(result,result.size()<remaining.size()?new Cursor(context.digest(),result.getLast().id()):null);
    }
    @Override public String content(Evidence evidence,int maxBytes) {
        bounds(1,maxBytes);Unit unit=context.evidence(evidence);String[] lines=lines(unit);
        // Read range inclusive, preserving CRLF and LF evidence via the frozen blob; returned text normalizes separators.
        String content=String.join("\n",Arrays.copyOfRange(lines,evidence.first()-1,evidence.last()));
        if(content.getBytes(StandardCharsets.UTF_8).length>maxBytes)throw invalid("READ_BUDGET");return content;
    }
    private static void bounds(int limit,int bytes) { if(limit<1||limit>50||bytes<1||bytes>MAX_READ_BYTES)throw invalid("READ_BUDGET"); }
    private static String decode(byte[] bytes) {
        try { return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(bytes)).toString(); }
        catch(CharacterCodingException e) { throw invalid("INVALID_UTF8"); }
    }
    public static byte[] bytes(Object value) {
        try { return JSON.writeValueAsBytes(value); }catch(IOException e) { throw invalid("SERIALIZATION_FAILED"); }
    }
    public static <T> T read(Path path,Class<T> type,int max) throws IOException {
        if(max<1||max>MAX_BYTES)throw invalid("READ_BUDGET");
        try {
            byte[] value=bounded(path,max);
            // Streaming admission precedes record materialization; no oversized array is allocated.
            try(var parser=JSON.getFactory().createParser(value)) {
                var arrays=new ArrayDeque<Integer>();var containers=new ArrayDeque<Boolean>();
                while(parser.nextToken()!=null) {
                    JsonToken token=parser.currentToken();
                    if(token==JsonToken.END_ARRAY) { containers.pop();arrays.pop();continue; }
                    if(token==JsonToken.END_OBJECT) { containers.pop();continue; }
                    if(token!=JsonToken.FIELD_NAME && !containers.isEmpty() && containers.peek()) {
                        int count=arrays.pop()+1;if(count>MAX_UNITS)throw invalid("UNIT_LIMIT");arrays.push(count);
                    }
                    if(token==JsonToken.START_ARRAY) { containers.push(true);arrays.push(0); }
                    else if(token==JsonToken.START_OBJECT)containers.push(false);
                }
            }
            return JSON.readValue(value,type);
        }
        catch(com.fasterxml.jackson.core.JacksonException e) { throw invalid("INVALID_PREPARATION_JSON"); }
    }
    private static byte[] bounded(Path path,int max) throws IOException {
        if(Files.isSymbolicLink(path))throw invalid("SOURCE_ESCAPE");
        try(var in=Files.newInputStream(path)) { byte[] b=in.readNBytes(max+1);if(b.length>max)throw invalid("SNAPSHOT_TOO_LARGE");return b; }
    }
    public static AnalysisPackage readAnalysis(Path file,ContextStore context) throws IOException {
        var result=read(file,AnalysisPackage.class,MAX_BYTES);result.validate(context);return result;
    }
    public static AnalysisPackage.Approval readApproval(Path file,AnalysisPackage output) throws IOException {
        var result=read(file,AnalysisPackage.Approval.class,MAX_BYTES);result.validateBinding(output);return result;
    }
    public static Path writeAnalysis(Path output,AnalysisPackage analysis,ContextStore context) throws IOException {
        analysis.validate(context);byte[] value=bytes(analysis);if(value.length>MAX_BYTES)throw invalid("SNAPSHOT_TOO_LARGE");
        Files.createDirectories(output);Path target=output.resolve(analysis.digest()+".json");
        if(Files.exists(target)) { if(!Arrays.equals(bounded(target,MAX_BYTES),value))throw invalid("CONFLICTING_DIGEST_OVERWRITE");return target; }
        Path stage=Files.createTempFile(output,".analysis-",".json");
        try { Files.write(stage,value);Files.move(stage,target,StandardCopyOption.ATOMIC_MOVE);return target; }
        finally { Files.deleteIfExists(stage); }
    }
}
