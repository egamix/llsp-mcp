package com.luciadmcp.knowledge.catalog.sqlite;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.*;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Batched bulk-load writers store exactly what one-transaction-per-row writers store. */
class BatchedWriterTest {
    @TempDir Path temp;

    static final List<String> TABLES = List.of("records", "knowledge_records", "documentation",
            "documentation_sections", "build_metadata", "edges", "reference_resolutions", "reference_candidates");

    static CatalogRecord tuple(int i) {
        return new CatalogRecord("1", "p.T#m" + i + "(int)", "METHOD", "p.T", "m" + i, "p/T.html", "m" + i + "-int-");
    }

    static DocumentationPayload payload(KnowledgeRecord record, String text) {
        var block = new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, "description", text, List.of());
        var sections = List.of(new DocumentationPayload.Section("description", "Description", record.locator(), List.of(block)));
        return new DocumentationPayload(record.id(), ContentHashes.sourceHash(text.getBytes()), sections,
                ContentHashes.contentHash(DocumentationPayload.canonicalFields(sections)));
    }

    /** Writes the same catalog and graph through stores from {@code catalogs} and {@code graphs}. */
    static void load(Path db, int records, Function<Path, SqliteCatalogStore> catalogs,
            Function<Path, SqliteRelationshipStore> graphs) {
        try (var catalog = catalogs.apply(db)) {
            catalog.bindManifest(IndexManifest.withDocumentation(DocumentationStoreTest.BUILD, "1", "synthetic"));
            catalog.put(new CatalogRecord("1", "p.T", "TYPE", "p.T", "T", "p/T.html", ""));
            for (int i = 0; i < records; i++) {
                var tuple = tuple(i);
                var record = DocumentationStoreTest.knowledge(tuple);
                assertEquals(CatalogStore.PutStatus.INSERTED, catalog.putDocumented(tuple, record, payload(record, "text " + i)).status());
                if (i == 3) {
                    // A duplicate and an identity clash inside the batch roll back only themselves.
                    assertEquals(CatalogStore.PutStatus.DUPLICATE, catalog.putDocumented(tuple, record, payload(record, "text " + i)).status());
                    assertEquals(CatalogStore.PutStatus.IDENTITY_CLASH, catalog.putDocumented(tuple, record, payload(record, "changed")).status());
                }
            }
        }
        String type = IdentityFields.recordId(new CatalogRecord("1", "p.T", "TYPE", "p.T", "T", "p/T.html", ""));
        try (var graph = graphs.apply(db)) {
            for (int i = 0; i < records; i++) {
                var edge = new RelationshipEdge(tuple(i).canonicalKey(), "p.T", RelationshipType.RETURN_TYPE, "1");
                assertEquals(RelationshipStore.PutStatus.INSERTED, graph.put(edge).status());
                assertEquals(RelationshipStore.PutStatus.DUPLICATE, graph.put(edge).status());
                String source = IdentityFields.recordId(tuple(i));
                var exact = new ReferenceResolution("1", source, "p/T.html", tuple(i).anchor(), RelationshipType.RETURN_TYPE,
                        "T", "T.html", ReferenceResolution.Status.EXACT, ReferenceResolution.Kind.LOCAL_LOCATOR,
                        ReferenceResolution.Reason.MATCHED, List.of(type), type);
                graph.putResolution(exact);
                if (i == 3) {
                    // A conflicting occurrence rolls back only itself; the open batch survives.
                    var conflict = new ReferenceResolution("1", source, "p/T.html", tuple(i).anchor(), RelationshipType.RETURN_TYPE,
                            "T", "T.html", ReferenceResolution.Status.UNRESOLVED, ReferenceResolution.Kind.LOCAL_LOCATOR,
                            ReferenceResolution.Reason.MISSING_LOCATOR, List.of(), "");
                    assertThrows(IllegalStateException.class, () -> graph.putResolution(conflict));
                }
            }
        }
    }

    static Map<String, List<String>> dump(Path db) throws SQLException {
        var out = new LinkedHashMap<String, List<String>>();
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + db.toAbsolutePath().toUri() + "?mode=ro");
                var s = c.createStatement()) {
            for (String table : TABLES) {
                var rows = new ArrayList<String>();
                try (var rs = s.executeQuery("SELECT * FROM " + table)) {
                    int n = rs.getMetaData().getColumnCount();
                    while (rs.next()) {
                        var row = new StringBuilder();
                        for (int i = 1; i <= n; i++) {
                            Object v = rs.getObject(i);
                            row.append(v instanceof byte[] b ? HexFormat.of().formatHex(b) : String.valueOf(v)).append('|');
                        }
                        rows.add(row.toString());
                    }
                }
                Collections.sort(rows);
                out.put(table, rows);
            }
        }
        return out;
    }

    @Test void batchedWritersStoreTheSameRowsAsPerRowWriters() throws SQLException {
        Path plain = temp.resolve("plain.sqlite"), batched = temp.resolve("batched.sqlite");
        load(plain, 12, SqliteCatalogStore::new, SqliteRelationshipStore::new);
        load(batched, 12, SqliteCatalogStore::batchedWriter, SqliteRelationshipStore::batchedWriter);
        var expected = dump(plain);
        assertEquals(12, expected.get("documentation").size());
        assertEquals(12, expected.get("edges").size());
        assertEquals(12, expected.get("reference_resolutions").size());
        assertEquals(expected, dump(batched));
    }

    @Test void batchedWritersCommitAcrossBatchBoundariesAndOnClose() throws SQLException {
        int records = Math.max(SqliteCatalogStore.BATCH_RECORDS, SqliteRelationshipStore.BATCH_ROWS / 2) + 7;
        Path db = temp.resolve("bulk.sqlite");
        load(db, records, SqliteCatalogStore::batchedWriter, SqliteRelationshipStore::batchedWriter);
        var rows = dump(db);
        assertEquals(records, rows.get("documentation").size());
        assertEquals(records, rows.get("edges").size());
        assertEquals(records, rows.get("reference_resolutions").size());
    }
}
