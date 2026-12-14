package com.luciadmcp.knowledge.mcp;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static com.luciadmcp.knowledge.mcp.Wire.map;
import static org.junit.jupiter.api.Assertions.*;

class CompactResponseTest {
    static final String A = "a".repeat(64), B = "b".repeat(64), C = "c".repeat(64);

    static Map<String, Object> link(String id, String relation, String title) {
        return map("recordId", id, "recordType", "API", "sourceKind", null, "relation", relation, "direction", "OUT", "title", title,
                "citation", map("relativePath", "p/" + title + ".html", "anchor", null, "lines", null, "section", null));
    }

    /** Linked type and title are given once per response; links keep ID, relation and direction; hits get no entry. */
    @Test @SuppressWarnings("unchecked") void linkedRecordsAreListedOnceAndHitsAreNotRepeated() {
        var hits = List.of(
                map("recordId", A, "recordType", "GUIDE", "linked", List.of(link(C, "SEE_ALSO", "Cee"), link(B, "SEE_ALSO", "Bee"))),
                map("recordId", B, "recordType", "API", "linked", List.of(link(C, "EXPLAINS_API", "Cee"))));
        var response = map("contractVersion", "read-tools/5", "tool", "search_knowledge", "sdkVersion", "2024.0", "buildId", "b-1",
                "data", map("hits", hits));
        var out = CompactResponse.of(response, id -> id.substring(0, CompactResponse.SHORT_ID));
        var data = (Map<String, Object>) out.get("data");
        var table = (Map<String, Map<String, Object>>) data.get("linkedRecords");
        assertEquals(List.of(C.substring(0, 16)), List.copyOf(table.keySet()), "B is a hit; C once");
        assertEquals(Map.of("recordType", "API", "title", "Cee"), table.get(C.substring(0, 16)), "no citation");
        var first = (List<Map<String, Object>>) ((Map<String, Object>) ((List<?>) data.get("hits")).get(0)).get("linked");
        assertEquals(List.of(Map.of("recordId", C.substring(0, 16), "relation", "SEE_ALSO", "direction", "OUT"),
                Map.of("recordId", B.substring(0, 16), "relation", "SEE_ALSO", "direction", "OUT")), first);
        var second = (List<Map<String, Object>>) ((Map<String, Object>) ((List<?>) data.get("hits")).get(1)).get("linked");
        assertEquals("EXPLAINS_API", second.getFirst().get("relation"), "each link keeps its own relation");
        Wire.validateAdvertised("search_knowledge.response", Map.of("contractVersion", "read-tools/5", "tool", "search_knowledge", "data", data));
    }

    @Test void otherToolsGetNoTable() {
        var out = CompactResponse.of(map("tool", "get_record", "data", map("records", List.of())), id -> id);
        assertFalse(((Map<?, ?>) out.get("data")).containsKey("linkedRecords"));
    }
}
