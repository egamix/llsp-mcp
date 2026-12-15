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

    static final String SEC1 = "dec5e6719bb649d5" + "1".repeat(48), SEC2 = "ab".repeat(32), SEC3 = "cd".repeat(32);
    static final Map<String, Object> LOC = map("kind", "SOURCE", "relativePath", "guide/a.html", "lines", map("first", 3, "last", 9));
    static final Map<String, Object> LOC2 = map("kind", "SOURCE", "relativePath", "guide/b.html", "lines", map("first", 1, "last", 2));
    static final Map<String, Object> API_LOC = map("kind", "SOURCE", "relativePath", "api/Foo.html");

    static Map<String, Object> block(String label, String text, Object links) {
        return map("kind", "PARAGRAPH", "label", label, "text", text, "links", links, "table", null, "items", List.of(), "ordered", false, "picture", null);
    }

    static Map<String, Object> link(String label, String target, Map<String, Object> locator) {
        return map("label", label, "originalTarget", target, "sdkVersion", "2024.0", "locator", locator);
    }

    /** A fetched explanation record with the given sections; its first citation is the first section's. */
    @SuppressWarnings("unchecked")
    static Map<String, Object> fetched(List<? extends Map<String, Object>> sections) {
        var citations = sections.stream().map(sec -> (Object) map("recordId", A, "sdkVersion", "2024.0", "buildId", "b-1", "locator", sec.get("locator"), "sectionId", sec.get("id"))).toList();
        var item = map("recordId", A, "recordType", "EXPLANATION", "citations", citations, "snippet", null);
        var found = map("inputRecordId", A, "status", "FOUND", "record", item, "documentContentHash", B, "pageContentHash", C, "sections", sections, "sectionContinuation", null);
        return map("contractVersion", "read-tools/5", "tool", "get_record", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("records", List.of(found)));
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> firstSection(Map<String, Object> response) {
        var found = (Map<String, Object>) ((List<?>) ((Map<String, Object>) response.get("data")).get("records")).getFirst();
        return found;
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> sectionsOf(Map<String, Object> response) { return (List<Map<String, Object>>) (List<?>) firstSection(response).get("sections"); }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> blocksOf(Map<String, Object> section) { return (List<Map<String, Object>>) (List<?>) section.get("blocks"); }

    static Map<String, Object> compact(Map<String, Object> response) { return CompactResponse.of(response, id -> id.substring(0, CompactResponse.SHORT_ID)); }

    @Test @SuppressWarnings("unchecked") void sectionIdsHashesAndDefaultsAreShortened() {
        var secs = List.of(map("id", "explanation", "title", "T", "locator", LOC, "blocks", List.of(block("explanation", "Text", List.of()))),
                map("id", SEC1, "title", "guide/b.html", "locator", LOC2, "blocks", List.of(block("source excerpt", "plain", List.of()))));
        var found = firstSection(compact(fetched(secs)));
        assertFalse(found.containsKey("documentContentHash"));
        assertFalse(found.containsKey("pageContentHash"));
        var out = sectionsOf(compact(fetched(secs)));
        assertEquals("explanation", out.get(0).get("id"), "named IDs stay");
        assertEquals("dec5e6719bb649d5", out.get(1).get("id"));
        assertFalse(((List<Map<String, Object>>) out.get(1).get("blocks")).getFirst().containsKey("ordered"), "ordered: false is left out");
        var citations = (List<Map<String, Object>>) ((Map<String, Object>) found.get("record")).get("citations");
        assertEquals("dec5e6719bb649d5", citations.get(1).get("sectionId"));
    }

    @Test @SuppressWarnings("unchecked") void sectionsSharingSixteenCharactersKeepTheirFullIds() {
        String twin = SEC1.substring(0, 16) + "2".repeat(48);
        var secs = List.of(map("id", SEC1, "title", "x", "locator", LOC, "blocks", List.of()), map("id", twin, "title", "y", "locator", LOC2, "blocks", List.of()),
                map("id", SEC2, "title", "z", "locator", LOC2, "blocks", List.of()));
        var out = sectionsOf(compact(fetched(secs)));
        assertEquals(List.of(SEC1, twin, SEC2.substring(0, 16)), out.stream().map(x -> x.get("id")).toList());
    }

    @Test @SuppressWarnings("unchecked") void linkToACitedSectionOfTheResponseKeepsOnlyItsShortTarget() {
        var cited = link("guide/b.html", SEC1, LOC2);
        var secs = List.of(map("id", "explanation", "title", "T", "locator", LOC, "blocks", List.of(block("explanation", "Text", List.of(cited)))),
                map("id", SEC1, "title", "guide/b.html", "locator", LOC2, "blocks", List.of()));
        var blocks = blocksOf(sectionsOf(compact(fetched(secs))).getFirst());
        assertEquals(List.of(Map.of("originalTarget", "dec5e6719bb649d5")), blocks.getFirst().get("links"));
    }

    @Test @SuppressWarnings("unchecked") void linkWhoseSectionIsNotInTheResponseIsKeptWholeWithAShortTarget() {
        var cited = link("guide/b.html", SEC1, LOC2);
        var secs = List.of(map("id", "explanation", "title", "T", "locator", LOC, "blocks", List.of(block("explanation", "Text", List.of(cited)))));
        var blocks = blocksOf(sectionsOf(compact(fetched(secs))).getFirst());
        var kept = ((List<Map<String, Object>>) blocks.getFirst().get("links")).getFirst();
        assertEquals(Map.of("originalTarget", "dec5e6719bb649d5", "locator", Map.of("kind", "SOURCE", "relativePath", "guide/b.html", "lines", Map.of("first", 1, "last", 2))), kept,
                "the label is the locator's path and goes; the SDK version is the response's and goes; the locator stays");
    }

    @Test @SuppressWarnings("unchecked") void linkToAnApiRecordKeepsLabelAndLocatorAndGetsAShortTarget() {
        var api = link("com.luciad.Foo", SEC3, API_LOC);
        var secs = List.of(map("id", "explanation", "title", "T", "locator", LOC, "blocks", List.of(block("API mention EXACT", "Foo", List.of(api)))));
        var kept = ((List<Map<String, Object>>) blocksOf(sectionsOf(compact(fetched(secs))).getFirst()).getFirst().get("links")).getFirst();
        assertEquals("com.luciad.Foo", kept.get("label"));
        assertEquals(SEC3.substring(0, 16), kept.get("originalTarget"));
        assertEquals("api/Foo.html", ((Map<String, Object>) kept.get("locator")).get("relativePath"));
        assertFalse(kept.containsKey("sdkVersion"));
    }

    @Test @SuppressWarnings("unchecked") void sourceHashesAreShortened() {
        var picture = map("relativePath", "img/a.png", "sha256", SEC2, "mediaType", "image/png", "width", 1, "height", 1, "alt", "a");
        var original = map("sourceKind", "pdf", "relativePath", "a.pdf", "sourceSha256", SEC3, "notesBaselineSha256", SEC2);
        var response = fetched(List.of(map("id", "explanation", "title", "T", "locator", LOC, "blocks", List.of()),
                map("id", "cited", "title", "T", "locator", map("kind", "SOURCE", "relativePath", "a.md", "original", original),
                "blocks", List.of(map("kind", "PICTURE", "label", "picture", "text", "c", "links", List.of(), "picture", picture)))));
        var section = sectionsOf(compact(response)).get(1);
        Wire.validateAdvertised("get_record.response", compact(response).entrySet().stream().collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
        var block = blocksOf(section).getFirst();
        assertEquals(SEC2.substring(0, 16), ((Map<String, Object>) block.get("picture")).get("sha256"));
        var out = (Map<String, Object>) ((Map<String, Object>) section.get("locator")).get("original");
        assertEquals(SEC3.substring(0, 16), out.get("sourceSha256"));
        assertEquals(SEC2.substring(0, 16), out.get("notesBaselineSha256"));
    }

    @SuppressWarnings("unchecked")
    private static String excerpt(String text, String kind) {
        var b = block("source excerpt", text, List.of());
        b.put("kind", kind);
        var response = fetched(List.of(map("id", "explanation", "title", "T", "locator", LOC, "blocks", List.of(b))));
        return (String) blocksOf(sectionsOf(compact(response)).getFirst()).getFirst().get("text");
    }

    @Test void htmlExcerptsBecomePlainText() {
        assertEquals("Layer factories create layers & styles", excerpt("<p>Layer factories  create <a href=\"x\">layers</a> &amp; styles</p>", "PARAGRAPH"));
        assertEquals("A\nB", excerpt("<ul><li>A</li><li>B</li></ul>", "PARAGRAPH"));
        assertEquals("a | b\nc | d", excerpt("<table><tr><td>a</td><td>b</td></tr><tr><td>c</td><td>d</td></tr></table>", "PARAGRAPH"));
        assertEquals("before\n  int x;\n  y();\nafter", excerpt("<p>before</p><pre>  int x;\n  y();</pre><p>after</p>", "PARAGRAPH"));
        assertEquals("keep this", excerpt("<script>var x = 1;</script><style>p { }</style>keep this", "PARAGRAPH"));
        assertEquals("1 < 2 &nope; &#0; ok", excerpt("<b>1 &lt; 2 &nope; &#0; ok</b>", "PARAGRAPH"));
    }

    @Test void genericsAreNotTagsButRealTagsAroundThemAre() {
        assertEquals("TLcdDimensionInterval<TLcdMapScale> scaleRange", excerpt("TLcdDimensionInterval<TLcdMapScale> scaleRange", "PARAGRAPH"));
        assertEquals("List<String> names", excerpt("List<String> names", "PARAGRAPH"));
        assertEquals("Use List<String> names here", excerpt("<p>Use <code>List<String></code> names <b>here</b></p>", "PARAGRAPH"));
        assertEquals("Map<K,V> and more", excerpt("<i>Map<K,V></i> and<br>more", "PARAGRAPH").replace("\n", " "));
    }

    @Test void textWithoutTagsAndCodeStayAsTheyAre() {
        assertEquals("if a<b then", excerpt("if a<b then", "PARAGRAPH"));
        assertEquals("if  a < b  and x<y", excerpt("if  a < b  and x<y", "PARAGRAPH"));
        assertEquals("List<String> names", excerpt("List<String> names", "CODE"));
        assertEquals("<p>List<String> names</p>", excerpt("<p>List<String> names</p>", "CODE"), "CODE blocks are never converted");
    }

    @Test @SuppressWarnings("unchecked") void toImplementIsGroupedByDeclaringType() {
        var verdicts = List.of(map("input", "p.A", "proof", "EXACT", "selectedRecordId", A, "reason", "Exact match in source 2024.0: import p.A",
                "toImplement", List.of("p.A#a()", "p.B#b(int)", "p.A#c(int,long)")));
        var response = map("contractVersion", "read-tools/5", "tool", "check_symbols", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("verdicts", verdicts));
        var out = (Map<String, Object>) ((List<Map<String, Object>>) ((Map<String, Object>) compact(response).get("data")).get("verdicts")).getFirst();
        assertEquals(Map.of("p.A", List.of("a()", "c(int,long)"), "p.B", List.of("b(int)")), out.get("toImplement"));
        assertEquals(List.of("p.A", "p.B"), List.copyOf(((Map<String, Object>) out.get("toImplement")).keySet()), "types in the order of their first member");
    }

    @Test @SuppressWarnings("unchecked") void aSharedPathIsListedOnce() {
        var verdicts = List.of(map("input", "p.A", "proof", "EXACT", "selectedRecordId", A, "path", "p/A.java"),
                map("input", "p.B", "proof", "EXACT", "selectedRecordId", B, "path", "p/B.java"),
                map("input", "p.A#a()", "proof", "EXACT", "selectedRecordId", A, "path", "p/A.java"),
                map("input", "p.Nope", "proof", "UNKNOWN_IN_SCOPE"));
        var response = map("contractVersion", "read-tools/5", "tool", "check_symbols", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("verdicts", verdicts));
        var data = (Map<String, Object>) compact(response).get("data");
        var out = (List<Map<String, Object>>) data.get("verdicts");
        assertEquals(List.of("p/A.java"), data.get("paths"), "only a path two verdicts share");
        assertEquals(0, out.get(0).get("path"));
        assertEquals("p/B.java", out.get(1).get("path"), "a path used once stays a string");
        assertEquals(0, out.get(2).get("path"));
        assertFalse(out.get(3).containsKey("path"));
        var single = map("contractVersion", "read-tools/5", "tool", "check_symbols", "sdkVersion", "2024.0", "buildId", "b-1",
                "data", map("verdicts", List.of(map("input", "p.A", "proof", "EXACT", "selectedRecordId", A, "path", "p/A.java"))));
        assertFalse(((Map<String, Object>) compact(single).get("data")).containsKey("paths"), "no shared path, no list");
    }

    @Test @SuppressWarnings("unchecked") void aHitWithASummaryHasNoSnippet() {
        var hits = List.of(map("recordId", A, "recordType", "API", "citations", List.of(), "snippet", "raw window", "summary", "One sentence."),
                map("recordId", B, "recordType", "API", "citations", List.of(), "snippet", "kept window"));
        var response = map("contractVersion", "read-tools/5", "tool", "search_knowledge", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("hits", hits));
        var out = (List<Map<String, Object>>) ((Map<String, Object>) compact(response).get("data")).get("hits");
        assertEquals("One sentence.", out.get(0).get("summary"));
        assertFalse(out.get(0).containsKey("snippet"));
        assertEquals("kept window", out.get(1).get("snippet"));
    }

    @Test void otherToolsGetNoTable() {
        var out = CompactResponse.of(map("tool", "get_record", "data", map("records", List.of())), id -> id);
        assertFalse(((Map<?, ?>) out.get("data")).containsKey("linkedRecords"));
    }
}
