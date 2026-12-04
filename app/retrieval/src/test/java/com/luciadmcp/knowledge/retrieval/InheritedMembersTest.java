package com.luciadmcp.knowledge.retrieval;

import static com.luciadmcp.knowledge.domain.ExactSymbolResult.Proof.*;
import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteCatalogStore;
import com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource;
import com.luciadmcp.knowledge.domain.*;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Hierarchy: {@code app.Sub extends base.Middle extends base.Top}; {@code base.Middle implements api.Face};
 * {@code api.Face extends api.Root}. Members: Top#run(), Top#run(int), Middle#size(), Face#name(), Root#id(),
 * Sub#size() (an override), Top#Top() (a constructor).
 */
class InheritedMembersTest {
    @TempDir Path temp;
    private static final String SDK = "2024.0", BUILD = "b-" + "2".repeat(64);
    private final Map<String, String> ids = new HashMap<>();
    private final Map<String, List<RelationshipStore.Neighbor>> edges = new HashMap<>();

    private Path catalog() {
        Path path = temp.resolve("source.sqlite");
        try (var store = new SqliteCatalogStore(path); var schema = new com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore(path)) {
            store.bindManifest(new IndexManifest(BUILD, SDK, "synthetic"));
            for (String type : List.of("app.Sub", "base.Middle", "base.Top", "api.Face", "api.Root"))
                put(store, type, "TYPE", type, type.substring(type.indexOf('.') + 1));
            put(store, "base.Top#run()", "METHOD", "base.Top", "run");
            put(store, "base.Top#run(int)", "METHOD", "base.Top", "run");
            put(store, "base.Top#Top()", "CONSTRUCTOR", "base.Top", "Top");
            put(store, "base.Middle#size()", "METHOD", "base.Middle", "size");
            put(store, "app.Sub#size()", "METHOD", "app.Sub", "size");
            put(store, "api.Face#name()", "METHOD", "api.Face", "name");
            put(store, "api.Root#id()", "METHOD", "api.Root", "id");
            for (var r : store.allRecords()) ids.put(r.record().canonicalKey(), r.recordId());
        }
        edge("app.Sub", RelationshipType.EXTENDS_CLASS, "base.Middle");
        edge("base.Middle", RelationshipType.EXTENDS_CLASS, "base.Top");
        edge("base.Middle", RelationshipType.IMPLEMENTS, "api.Face");
        edge("api.Face", RelationshipType.EXTENDS_INTERFACE, "api.Root");
        return path;
    }

    private static void put(SqliteCatalogStore store, String key, String kind, String owner, String simple) {
        store.put(new CatalogRecord(SDK, key, kind, owner, simple, owner.replace('.', '/') + ".html", ""));
    }

    private void edge(String from, RelationshipType type, String to) {
        edges.computeIfAbsent(ids.get(from), k -> new ArrayList<>())
                .add(new RelationshipStore.Neighbor(type, true, ids.get(to), KnowledgeRecord.RecordType.API, to.replace('.', '/') + ".html"));
    }

    private RelationshipStore graph() {
        return new RelationshipStore() {
            @Override public Neighbors neighbors(String recordId, Set<RelationshipType> types, int maxEdges) {
                return new Neighbors(edges.getOrDefault(recordId, List.of()).stream().filter(n -> types.contains(n.type())).toList(), true);
            }
            @Override public PutResult put(RelationshipEdge edge) { throw new UnsupportedOperationException(); }
            @Override public Optional<StoredRelationshipEdge> findByEdgeId(String edgeId) { return Optional.empty(); }
            @Override public List<StoredRelationshipEdge> allEdges() { return List.of(); }
            @Override public void close() { }
        };
    }

    private Optional<InheritedMembers.Found> find(SqliteSymbolSource source, String symbol) {
        return new InheritedMembers(source, graph()).resolve(new ExactSymbolQuery(symbol));
    }

    @Test void membersResolveOnTheNearestSuperclassThenOnInterfaces() {
        try (var source = new SqliteSymbolSource(catalog())) {
            var run = find(source, "app.Sub#run()").orElseThrow();
            assertEquals(EXACT, run.result().proof());
            assertEquals("base.Top", run.declaringType());
            assertEquals("app.Sub", run.ownerType());
            assertEquals(ids.get("base.Top#run()"), run.result().matches().getFirst().recordId());

            // Simple owner names and the dot form resolve as Java source writes them.
            assertEquals(EXACT, find(source, "Sub.run()").orElseThrow().result().proof());
            assertEquals("api.Face", find(source, "Sub#name()").orElseThrow().declaringType());
            assertEquals("api.Root", find(source, "app.Sub#id()").orElseThrow().declaringType());

            // Overloads stay ambiguous without a parameter list, exactly as on the declaring type.
            assertNotEquals(EXACT, find(source, "app.Sub#run").orElseThrow().result().proof());
            assertEquals(ids.get("base.Top#run(int)"), find(source, "app.Sub#run(int)").orElseThrow().result().matches().getFirst().recordId());
        }
    }

    @Test void declaredMembersConstructorsAndUnknownNamesAreNotInherited() {
        try (var source = new SqliteSymbolSource(catalog())) {
            // Middle declares size() itself; no supertype does, so nothing is inherited.
            assertTrue(find(source, "base.Middle#size()").isEmpty());
            assertTrue(find(source, "app.Sub#Sub()").isEmpty(), "constructors are never inherited");
            assertTrue(find(source, "app.Sub#Top()").isEmpty(), "a superclass constructor is not a member of the subclass");
            assertTrue(find(source, "app.Sub#missing()").isEmpty());
            assertTrue(find(source, "app.Missing#run()").isEmpty());
            assertTrue(find(source, "app.Sub").isEmpty(), "a type name names no member");
        }
    }
}
