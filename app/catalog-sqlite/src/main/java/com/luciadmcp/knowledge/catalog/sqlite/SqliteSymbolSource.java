package com.luciadmcp.knowledge.catalog.sqlite;

import com.luciadmcp.knowledge.domain.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import static com.luciadmcp.knowledge.domain.SymbolSourceException.Code.*;

/** Serving handle: never initializes schemas or opens a writable catalog. */
public final class SqliteSymbolSource implements SymbolSource, DocumentationSource {
    private static final String COLUMNS="record_id,sdk_version,canonical_key,kind,type_fqn,simple_name,relative_path,anchor";
    private final Connection db;
    private final SymbolSourceBinding binding;
    private final Map<String,List<StoredCatalogRecord>> simpleNames;
    private final Path path;
    /** Size and modification time of the file when it was checked; see {@link #connection()}. */
    private final String checkedStamp;
    private boolean closed;

    public SqliteSymbolSource(Path path) { this(path,BuildValidator.Operation.STARTUP); }
    public SqliteSymbolSource(Path path,BuildValidator.Operation operation) {
        if(path==null || !Files.isRegularFile(path))throw new SymbolSourceException(BUILD_UNAVAILABLE,"Existing source catalog required");
        this.path=path;
        // Taken before the check, so a write during it shows as a change later.
        checkedStamp=stamp(path);
        Connection opened=null;
        try {
            opened=DriverManager.getConnection("jdbc:sqlite:"+path.toAbsolutePath().normalize().toUri()+"?mode=ro");
            try(var s=opened.createStatement()) { s.execute("PRAGMA query_only=ON");s.execute("PRAGMA busy_timeout=0"); }
            opened.setAutoCommit(false);
            // The first read fixes the snapshot before metadata or validation is consulted.
            try(var s=opened.createStatement();var r=s.executeQuery("SELECT 1 FROM records LIMIT 1")) { r.next(); }
            String sdk,build,capabilities;
            try(var s=opened.createStatement();var r=s.executeQuery("SELECT CASE WHEN octet_length(sdk_version)<=2048 THEN sdk_version END,CASE WHEN octet_length(build_id)<=2048 THEN build_id END,CASE WHEN octet_length(capabilities)=64 THEN capabilities END FROM build_metadata LIMIT 2")) {
                if(!r.next())throw new SymbolSourceException(BUILD_INVALID,"Missing build metadata");
                sdk=r.getString(1);build=r.getString(2);capabilities=r.getString(3);
                if(r.next())throw new SymbolSourceException(BUILD_INVALID,"Multiple build identities");
            }
            var records=SqliteCatalogStore.validationRecords(opened,null);
            var validation=SqliteCatalogStore.validatePersisted(opened,new StandardBuildValidator(),operation,build,sdk,records);
            if(!validation.valid())throw new SymbolSourceException(BUILD_INVALID,"BUILD_INVALID: "+validation.reasons());
            // Check citation eligibility at admission rather than inventing locators while resolving.
            for(var record:records) locator(record.record());
            var names=new HashMap<String,List<StoredCatalogRecord>>();
            for(var record:records) {
                if(record.record().sdkVersion().equals(sdk))
                    names.computeIfAbsent(record.record().simpleName(),ignored->new ArrayList<>()).add(record);
            }
            names.replaceAll((name,matches)->matches.stream().sorted(Comparator.comparing(StoredCatalogRecord::recordId)).toList());
            simpleNames=Map.copyOf(names);
            binding=new SymbolSourceBinding(sdk,build,capabilities);
            db=opened;
        } catch(SQLException | RuntimeException failure) {
            if(opened!=null)try { opened.close(); }catch(SQLException ignored) { }
            if(failure instanceof SymbolSourceException typed)throw typed;
            throw new SymbolSourceException(BUILD_INVALID,"Cannot admit persisted symbol source",failure);
        }
    }
    private SqliteSymbolSource(SqliteSymbolSource checked, Connection opened) {
        path=checked.path;checkedStamp=checked.checkedStamp;binding=checked.binding;simpleNames=checked.simpleNames;db=opened;
    }

    /**
     * Readers of one catalog file that check it in full once, like a connection pool: later readers are new
     * connections that only confirm it is the same file (size, modification time, build identity). After a change the
     * next reader is checked in full again. No connection is held between readers, so writers are never blocked.
     */
    public static final class Readers {
        private final Path path;
        private SqliteSymbolSource checked;
        public Readers(Path path) { this.path=path; }
        /** A reader for one stage or thread; the caller closes it. */
        public synchronized SqliteSymbolSource reader() {
            if(checked!=null) { var same=checked.sameFile(); if(same!=null)return same; }
            checked=new SqliteSymbolSource(path);
            return checked;
        }
    }

    /** A new connection sharing this source's check, or null when the file changed since the check. */
    private SqliteSymbolSource sameFile() {
        Connection opened=null;
        try {
            opened=open(path);
            String sdk=null,build=null,capabilities=null;
            try(var s=opened.createStatement();var r=s.executeQuery("SELECT sdk_version,build_id,capabilities FROM build_metadata LIMIT 2")) {
                if(r.next()) { sdk=r.getString(1);build=r.getString(2);capabilities=r.getString(3);if(r.next())sdk=null; }
            }
            if(sdk!=null && stamp(path).equals(checkedStamp) && binding.equals(new SymbolSourceBinding(sdk,build,capabilities)))
                return new SqliteSymbolSource(this,opened);
        } catch(SQLException | RuntimeException failure) { }
        if(opened!=null)try { opened.close(); }catch(SQLException ignored) { }
        return null;
    }

    /** A read-only connection whose first read fixes its snapshot. */
    private static Connection open(Path path) throws SQLException {
        var opened=DriverManager.getConnection("jdbc:sqlite:"+path.toAbsolutePath().normalize().toUri()+"?mode=ro");
        try {
            try(var s=opened.createStatement()) { s.execute("PRAGMA query_only=ON");s.execute("PRAGMA busy_timeout=0"); }
            opened.setAutoCommit(false);
            try(var s=opened.createStatement();var r=s.executeQuery("SELECT 1 FROM records LIMIT 1")) { r.next(); }
            return opened;
        } catch(SQLException | RuntimeException failure) { opened.close();throw failure; }
    }

    /** Size, modification time and SQLite's file change counter (header bytes 24-27, raised by every commit). */
    private static String stamp(Path path) {
        try(var channel=java.nio.channels.FileChannel.open(path,StandardOpenOption.READ)) {
            var header=java.nio.ByteBuffer.allocate(4);
            while(header.hasRemaining() && channel.read(header,24+header.position())>0) { }
            return Files.size(path)+"/"+Files.getLastModifiedTime(path).toInstant()+"/"+(header.hasRemaining()?-1:header.getInt(0));
        } catch(java.io.IOException e) { return "unreadable/"+System.nanoTime(); }
    }

    private static SourceLocator locator(CatalogRecord r) {
        return new SourceLocator(SourceLocator.Kind.SOURCE,r.relativePath(),r.anchor().isEmpty()?Optional.empty():Optional.of(r.anchor()),"");
    }
    public synchronized void verifyManifest(IndexManifest m) {
        try(var stmt=db.createStatement();var r=stmt.executeQuery("SELECT input_digest,recipe_digest,runtime_digest,profile,capabilities FROM build_metadata LIMIT 1")) {
            if(!r.next() || !binding.sdkVersion().equals(m.sdkVersion()) || !binding.buildId().equals(m.buildId()) || !m.inputDigest().equals(r.getString(1))
                || !m.recipeDigest().equals(r.getString(2)) || !m.runtimeDigest().equals(r.getString(3)) || !m.profile().equals(r.getString(4)) || !m.capabilityFingerprint().equals(r.getString(5)))
                throw new SymbolSourceException(BUILD_INVALID,"MANIFEST_BINDING");
        }catch(SQLException e) { throw new SymbolSourceException(BUILD_INVALID,"MANIFEST_BINDING",e); }
    }
    @Override public SymbolSourceBinding binding() { return binding; }
    @Override public synchronized Optional<StoredCatalogRecord> canonical(String key) {
        ExactSymbolQuery.text(key);
        return rows("SELECT "+COLUMNS+" FROM records WHERE sdk_version=? AND canonical_key=? ORDER BY record_id LIMIT 1",key,1).stream().findFirst();
    }
    @Override public synchronized Optional<StoredCatalogRecord> byRecordId(String recordId) {
        ExactSymbolQuery.text(recordId);
        return rows("SELECT "+COLUMNS+" FROM records WHERE sdk_version=? AND record_id=? LIMIT 1",recordId,1).stream().findFirst();
    }
    @Override public synchronized Optional<List<StoredCatalogRecord>> bySimpleName(String name,int limit) {
        ExactSymbolQuery.text(name);
        if(limit<1 || limit>10000)throw new IllegalArgumentException("bounded batch required");
        if(closed)throw new SymbolSourceException(BUILD_UNAVAILABLE,"Pinned source closed");
        var matches=simpleNames.getOrDefault(name,List.of());
        return Optional.of(matches.subList(0,Math.min(limit,matches.size())));
    }
    @Override public synchronized Optional<List<StoredCatalogRecord>> members(String typeKey,int limit) {
        if(typeKey==null || typeKey.isBlank() || limit<1 || limit>10000)throw new IllegalArgumentException("bounded batch required");
        if(closed)throw new SymbolSourceException(BUILD_UNAVAILABLE,"Pinned source closed");
        // Member keys are typeKey + '#' + member; '$' is the next character after '#', so this is a key range.
        try(var p=db.prepareStatement("SELECT "+COLUMNS+" FROM records WHERE sdk_version=? AND canonical_key>? AND canonical_key<? ORDER BY canonical_key LIMIT ?")) {
            p.setString(1,binding.sdkVersion());p.setString(2,typeKey+"#");p.setString(3,typeKey+"$");p.setInt(4,limit);
            var rows=new ArrayList<StoredCatalogRecord>();
            try(var r=p.executeQuery()) { while(r.next())rows.add(new StoredCatalogRecord(r.getString(1),new CatalogRecord(r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getString(6),r.getString(7),r.getString(8)))); }
            return Optional.of(List.copyOf(rows));
        }catch(SQLException e) { throw new SymbolSourceException(BUILD_UNAVAILABLE,"Pinned source read failed",e); }
    }
    @Override public synchronized List<StoredCatalogRecord> after(String recordId,int limit) {
        if(recordId==null || limit<1 || limit>256)throw new IllegalArgumentException("bounded cursor and batch required");
        return rows("SELECT "+COLUMNS+" FROM records WHERE sdk_version=? AND record_id>? ORDER BY record_id LIMIT ?",recordId,limit);
    }
    private List<StoredCatalogRecord> rows(String sql,String value,int limit) {
        try(var p=db.prepareStatement(sql)) {
            p.setString(1,binding.sdkVersion());p.setString(2,value);
            if(sql.endsWith("LIMIT ?"))p.setInt(3,limit);
            var rows=new ArrayList<StoredCatalogRecord>();
            try(var r=p.executeQuery()) { while(r.next())rows.add(new StoredCatalogRecord(r.getString(1),new CatalogRecord(r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getString(6),r.getString(7),r.getString(8)))); }
            return List.copyOf(rows);
        }catch(SQLException e) { throw new SymbolSourceException(BUILD_UNAVAILABLE,"Pinned source read failed",e); }
    }
    @Override public synchronized String runtimeFingerprint() {
        try(var s=db.createStatement();var r=s.executeQuery("SELECT runtime_digest FROM build_metadata LIMIT 1")) {
            if(!r.next())throw new IllegalStateException("MISSING_METADATA");return r.getString(1);
        }catch(SQLException e) { throw new SymbolSourceException(BUILD_UNAVAILABLE,"Pinned metadata read failed",e); }
    }
    @Override public synchronized List<String> documentationIdsAfter(String after,int limit) {
        boundedBatch(after,limit);
        // CROSS JOIN fixes the join order, so each page is an index range instead of a sort of every record.
        try(var p=db.prepareStatement("SELECT d.record_id FROM documentation d CROSS JOIN knowledge_records k USING(record_id) WHERE k.sdk_version=? AND d.record_id>? ORDER BY d.record_id LIMIT ?")) {
            p.setString(1,binding.sdkVersion());p.setString(2,after);p.setInt(3,limit);
            var ids=new ArrayList<String>();try(var r=p.executeQuery()) { while(r.next())ids.add(r.getString(1)); }return List.copyOf(ids);
        }catch(SQLException e) { throw new SymbolSourceException(BUILD_UNAVAILABLE,"Pinned documentation enumeration failed",e); }
    }
    private static void boundedBatch(String cursor,int limit) {
        if(cursor==null || limit<1 || limit>256)throw new IllegalArgumentException("bounded cursor and batch required");
        if(!cursor.isEmpty())ExactSymbolQuery.text(cursor);
    }
    @Override public synchronized Optional<KnowledgeRecord> knowledgeRecord(String id) {
        ExactSymbolQuery.text(id);
        try(var p=db.prepareStatement("SELECT CASE WHEN octet_length(d.metadata)<=1310724 THEN d.metadata END FROM documentation d JOIN knowledge_records k USING(record_id) WHERE d.record_id=? AND k.sdk_version=?")) {
            p.setString(1,id);p.setString(2,binding.sdkVersion());
            try(var r=p.executeQuery()) { if(!r.next())return Optional.empty();return Optional.of(SqliteDocumentationStore.decodeMetadata(DocumentationCodec.decode(r.getBytes(1)))); }
        }catch(SQLException e) { throw new SymbolSourceException(BUILD_UNAVAILABLE,"Pinned knowledge read failed",e); }
    }
    @Override public synchronized List<String> exampleRecordsInFile(String relativePath,int limit) {
        if(relativePath==null || relativePath.isBlank() || limit<1 || limit>256)throw new IllegalArgumentException("bounded batch required");
        boolean folder=relativePath.contains("/");
        String sql="SELECT record_id FROM knowledge_records WHERE sdk_version=? AND record_type='EXAMPLE' AND "
            +(folder?"source_path=?":"(source_path=? OR source_path LIKE ? ESCAPE '!')")+" ORDER BY source_path,source_first_line,record_id LIMIT ?";
        try(var p=db.prepareStatement(sql)) {
            int i=1;p.setString(i++,binding.sdkVersion());p.setString(i++,relativePath);
            if(!folder)p.setString(i++,"%/"+relativePath.replace("!","!!").replace("%","!%").replace("_","!_"));
            p.setInt(i,limit);
            var ids=new ArrayList<String>();
            try(var r=p.executeQuery()) { while(r.next())ids.add(r.getString(1)); }
            return List.copyOf(ids);
        }catch(SQLException e) { throw new SymbolSourceException(BUILD_UNAVAILABLE,"Pinned knowledge read failed",e); }
    }
    @Override public synchronized List<String> directSupertypeIds(String recordId) {
        if(recordId==null || recordId.isBlank())throw new IllegalArgumentException("record ID required");
        try(var p=db.prepareStatement("SELECT target_id FROM edges WHERE sdk_version=? AND source_id=? AND type IN ('EXTENDS_CLASS','EXTENDS_INTERFACE','IMPLEMENTS') ORDER BY edge_id LIMIT 64")) {
            p.setString(1,binding.sdkVersion());p.setString(2,recordId);
            var ids=new ArrayList<String>();
            try(var r=p.executeQuery()) { while(r.next())ids.add(r.getString(1)); }
            return List.copyOf(ids);
        }catch(SQLException e) {
            // A source built before any edge was written has no edges table.
            if(String.valueOf(e.getMessage()).contains("no such table"))return List.of();
            throw new SymbolSourceException(BUILD_UNAVAILABLE,"Pinned knowledge read failed",e);
        }
    }
    @Override public synchronized List<DocumentationPayload.Section> sections(String id,int offset,int limit) {
        boundedBatch(id,limit);
        if(offset<0 || offset>DocumentationPayload.MAX_SECTIONS)throw new IllegalArgumentException("INVALID_OFFSET");
        // Read bounded, verified sections from this connection, never a second SQLite snapshot.
        try(var p=db.prepareStatement("SELECT section_count FROM documentation WHERE record_id=?")) {
            p.setString(1,id);try(var r=p.executeQuery()) {
                if(!r.next())throw new IllegalArgumentException("MISSING_CONTENT");int count=r.getInt(1);
                if(count<1 || count>256)throw new IllegalStateException("CORRUPT_CONTENT");
                if(offset>=count)return List.of();
                return List.copyOf(SqliteDocumentationStore.read(db,id,offset,Math.min(limit,count-offset),DocumentationCodec.MAX_ENCODED_BYTES));
            }
        }catch(SQLException e) { throw new SymbolSourceException(BUILD_UNAVAILABLE,"Pinned section read failed",e); }
    }
    @Override public synchronized Optional<DocumentationStore.SectionPage> sectionPage(String id,int offset,int limit) {
        ExactSymbolQuery.text(id);DocumentationStore.checkLimit(limit);
        if(offset<0 || offset>=DocumentationPayload.MAX_SECTIONS)throw new IllegalArgumentException("INVALID_OFFSET");
        try(var p=db.prepareStatement("SELECT section_count,content_hash FROM documentation WHERE record_id=?")) {
            p.setString(1,id);
            try(var r=p.executeQuery()) {
                if(!r.next())return Optional.empty();
                int count=r.getInt(1);String hash=r.getString(2);
                if(count<1 || count>256 || offset>=count)throw new IllegalArgumentException("INVALID_OFFSET");
                var page=SqliteDocumentationStore.read(db,id,offset,Math.min(limit,count-offset),DocumentationCodec.MAX_ENCODED_BYTES);
                return Optional.of(new DocumentationStore.SectionPage(id,hash,ContentHashes.contentHash(DocumentationPayload.canonicalFields(page)),page,
                    offset+page.size()<count?Optional.of(Integer.toString(offset+page.size())):Optional.empty()));
            }
        } catch(SQLException e) { throw new SymbolSourceException(BUILD_UNAVAILABLE,"Pinned page read failed",e); }
    }
    /** Source records kept in the canonical store for precisely these input bytes. */
    public synchronized List<KnowledgeRecord> evidenceRecords(String path, String hash, KnowledgeRecord.RecordType type) {
        try(var p=db.prepareStatement("SELECT d.metadata FROM documentation d JOIN knowledge_records k USING(record_id)"
                + " WHERE k.sdk_version=? AND k.source_path=? AND k.record_type=? AND d.source_hash=? ORDER BY k.record_id LIMIT 10001")) {
            p.setString(1,binding.sdkVersion());p.setString(2,path);p.setString(3,type.name());p.setString(4,hash);
            var found=new ArrayList<KnowledgeRecord>();
            try(var r=p.executeQuery()) {
                while(r.next()) {
                    if(found.size()==10000)throw new IllegalStateException("EVIDENCE_RECORD_LIMIT");
                    found.add(SqliteDocumentationStore.decodeMetadata(DocumentationCodec.decode(r.getBytes(1))));
                }
            }
            return List.copyOf(found);
        }catch(SQLException e) { throw new IllegalStateException("Could not read cited source records",e); }
    }

    public synchronized List<String> explanationIds() {
        try(var p=db.prepareStatement("SELECT record_id FROM knowledge_records WHERE sdk_version=? AND record_type='EXPLANATION' ORDER BY record_id LIMIT 10001")) {
            p.setString(1,binding.sdkVersion());
            var found=new ArrayList<String>();
            try(var r=p.executeQuery()) { while(r.next())found.add(r.getString(1)); }
            if(found.size()>10000)throw new IllegalStateException("EXPLANATION_LIMIT");
            return List.copyOf(found);
        }catch(SQLException e) { throw new IllegalStateException("Could not read explanation records",e); }
    }

    public record DescribedSample(String source, String evidence) {}

    /** Every DESCRIBES_SAMPLE link of this version: the describing section and the link evidence. */
    public synchronized List<DescribedSample> describedSamples() {
        try(var p=db.prepareStatement("SELECT source_id,evidence FROM edges WHERE sdk_version=? AND type='DESCRIBES_SAMPLE' ORDER BY edge_id LIMIT 10001")) {
            p.setString(1,binding.sdkVersion());
            var found=new ArrayList<DescribedSample>();
            try(var r=p.executeQuery()) { while(r.next())found.add(new DescribedSample(r.getString(1),r.getString(2))); }
            if(found.size()>10000)throw new IllegalStateException("DESCRIBED_SAMPLE_LIMIT");
            return List.copyOf(found);
        }catch(SQLException e) { throw new IllegalStateException("Could not read sample descriptions",e); }
    }

    public record LinkEvidence(String target, RelationshipType type, String evidence) {}

    /** Read content links from the same version-scoped snapshot as their cited records. */
    public synchronized List<LinkEvidence> contentLinks(String sourceId) {
        ExactSymbolQuery.text(sourceId);
        try (var query=db.prepareStatement("SELECT COALESCE(r.canonical_key,e.target_id),e.type,e.evidence"
                + " FROM edges e LEFT JOIN records r ON r.sdk_version=e.sdk_version AND r.record_id=e.target_id"
                + " WHERE e.sdk_version=? AND e.source_id=? ORDER BY e.edge_id LIMIT 10001")) {
            query.setString(1,binding.sdkVersion());
            query.setString(2,sourceId);
            var links=new ArrayList<LinkEvidence>();
            try(var rows=query.executeQuery()) {
                while(rows.next()) {
                    if(links.size()==10000)throw new IllegalStateException("CONTENT_LINK_LIMIT");
                    links.add(new LinkEvidence(rows.getString(1),RelationshipType.valueOf(rows.getString(2)),rows.getString(3)));
                }
            }
            return List.copyOf(links);
        } catch(SQLException e) {
            throw new IllegalStateException("Could not read content links (SQLite error " + e.getErrorCode() + ")",e);
        }
    }

    @Override public synchronized void close() {
        closed=true;
        try { db.close(); }catch(SQLException e) { throw new SymbolSourceException(BUILD_UNAVAILABLE,"Source close failed",e); }
    }
}
