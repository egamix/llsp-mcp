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

    /** check_symbols: the standard EXACT reason, a qualifiedName equal to the input, false flags and the verdict's own rule record go. */
    @Test @SuppressWarnings("unchecked") void exactVerdictsLeaveOutWhatTheyRepeat() {
        var rules = List.of(map("text", "Take a write lock.", "recordId", A, "forImplementers", false),
                map("text", "Call super.", "recordId", B, "forImplementers", true));
        var verdicts = List.of(
                map("input", "p.T#m()", "proof", "EXACT", "selectedRecordId", A, "reason", "Exact match in source 2024.0: p.T#m()",
                        "qualifiedName", "p.T#m()", "usageRules", rules, "usageRulesTruncated", false),
                map("input", "p.I", "proof", "EXACT", "selectedRecordId", C, "reason", "Exact match in source 2024.0: import p.I; toImplement is partial",
                        "qualifiedName", "p.I", "usageRulesTruncated", true),
                map("input", "T#m", "proof", "EXACT", "selectedRecordId", A, "reason", "Exact match in source 2024.0: p.T#m()", "qualifiedName", "p.T#m()"),
                map("input", "p.T#x", "proof", "AMBIGUOUS", "reason", "2 candidates match: p.T#x(int), p.T#x(long); write the one you mean"));
        var response = map("contractVersion", "read-tools/5", "tool", "check_symbols", "sdkVersion", "2024.0", "buildId", "b-1",
                "data", map("verdicts", verdicts));
        var out = (List<Map<String, Object>>) ((Map<String, Object>) CompactResponse.of(response, id -> id.substring(0, CompactResponse.SHORT_ID)).get("data")).get("verdicts");
        assertEquals(Map.of("input", "p.T#m()", "proof", "EXACT", "selectedRecordId", A.substring(0, 16),
                "usageRules", List.of(Map.of("text", "Take a write lock."), Map.of("text", "Call super.", "recordId", B.substring(0, 16), "forImplementers", true))), out.get(0));
        assertEquals("toImplement is partial", out.get(1).get("reason"), "the note stays");
        assertEquals(true, out.get(1).get("usageRulesTruncated"));
        assertFalse(out.get(1).containsKey("qualifiedName"));
        assertEquals("p.T#m()", out.get(2).get("qualifiedName"), "a short input keeps the full name");
        assertFalse(out.get(2).containsKey("reason"));
        assertEquals(verdicts.get(3).get("reason"), out.get(3).get("reason"), "other verdicts keep their reason");
    }

    @Test void otherToolsGetNoTable() {
        var out = CompactResponse.of(map("tool", "get_record", "data", map("records", List.of())), id -> id);
        assertFalse(((Map<?, ?>) out.get("data")).containsKey("linkedRecords"));
    }
}
