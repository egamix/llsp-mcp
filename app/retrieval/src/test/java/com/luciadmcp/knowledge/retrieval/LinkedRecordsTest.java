package com.luciadmcp.knowledge.retrieval;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.KnowledgeRecord.RecordType;
import com.luciadmcp.knowledge.domain.RelationshipStore.Neighbor;
import com.luciadmcp.knowledge.domain.RelationshipType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class LinkedRecordsTest {
    private static Neighbor in(RelationshipType type, String id, RecordType kind, String path) { return new Neighbor(type, false, id, kind, path); }
    private static List<String> ids(List<Neighbor> neighbors) { return LinkedRecords.ranked(neighbors).stream().map(Neighbor::recordId).toList(); }

    @Test void kindsTakeTurnsAndDifferentFilesComeFirst() {
        var neighbors = new ArrayList<>(List.of(
                in(RelationshipType.USES_TYPE, "e1", RecordType.EXAMPLE, "A.java"),
                in(RelationshipType.USES_TYPE, "e2", RecordType.EXAMPLE, "A.java"),
                in(RelationshipType.USES_TYPE, "e3", RecordType.EXAMPLE, "B.java"),
                in(RelationshipType.IMPLEMENTED_BY, "a1", RecordType.API, "X.html"),
                in(RelationshipType.SEE_ALSO, "g1", RecordType.GUIDE, "guide.html"),
                in(RelationshipType.EXPLAINS_API, "x1", RecordType.EXPLANATION, "package")));
        var expected = List.of("x1", "g1", "e1", "a1", "e3", "e2");
        assertEquals(expected, ids(neighbors));
        Collections.reverse(neighbors);
        assertEquals(expected, ids(neighbors), "stored edge order does not matter");
    }

    @Test void eachRecordAppearsOnceWithItsMostTellingEdge() {
        var ranked = LinkedRecords.ranked(List.of(
                in(RelationshipType.USES_TYPE, "e1", RecordType.EXAMPLE, "A.java"),
                in(RelationshipType.CONSTRUCTS, "e1", RecordType.EXAMPLE, "A.java"),
                in(RelationshipType.CALLS, "e1", RecordType.EXAMPLE, "A.java")));
        assertEquals(List.of(in(RelationshipType.CONSTRUCTS, "e1", RecordType.EXAMPLE, "A.java")), ranked);
    }

    @Test void typesAlreadyShownInASignatureAreLeftOut() {
        assertEquals(List.of(), ids(List.of(in(RelationshipType.PARAMETER_TYPE, "a1", RecordType.API, "X.html"))));
    }
}
