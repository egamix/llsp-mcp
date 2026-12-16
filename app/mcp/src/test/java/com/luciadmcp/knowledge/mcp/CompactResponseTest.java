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
        assertEquals(Map.of("type", "API", "title", "Cee"), table.get(C.substring(0, 16)), "no citation");
        var first = (Map<String, Object>) ((Map<String, Object>) ((List<?>) data.get("hits")).get(0)).get("linked");
        assertEquals(Map.of("SEE_ALSO OUT", List.of(C.substring(0, 16), B.substring(0, 16))), first, "H3: grouped by relation and direction");
        var second = (Map<String, Object>) ((Map<String, Object>) ((List<?>) data.get("hits")).get(1)).get("linked");
        assertEquals(Map.of("EXPLAINS_API OUT", List.of(C.substring(0, 16))), second, "each link keeps its own relation");
        Wire.validateAdvertised("search_knowledge.response", Map.of("contractVersion", "read-tools/5", "tool", "search_knowledge", "data", data));
    }

    /** check_symbols: class rules keep their text and only a true flag; an empty ruleClasses goes. */
    @Test @SuppressWarnings("unchecked") void classRulesStayAndEmptyRuleClassesGo() {
        var verdicts = List.of(
                map("input", "p.T#m()", "proof", "EXACT", "selectedRecordId", A, "reason", "x", "ruleClasses", List.of("p.T")),
                map("input", "p.I", "proof", "EXACT", "selectedRecordId", C, "reason", "x", "ruleClasses", List.of()));
        var classRules = map("p.T", map("rules", List.of(map("text", "Take a write lock.", "forImplementers", false),
                map("text", "Call super.", "forImplementers", true)), "truncated", true));
        var response = map("contractVersion", "read-tools/5", "tool", "check_symbols", "sdkVersion", "2024.0", "buildId", "b-1",
                "data", map("verdicts", verdicts, "classRules", classRules));
        var data = (Map<String, Object>) CompactResponse.of(response, id -> id.substring(0, CompactResponse.SHORT_ID)).get("data");
        var out = (List<Map<String, Object>>) data.get("verdicts");
        assertEquals(List.of("p.T"), out.get(0).get("ruleClasses"));
        assertFalse(out.get(1).containsKey("ruleClasses"));
        assertEquals(Map.of("p.T", Map.of("rules", List.of(Map.of("text", "Take a write lock."), Map.of("text", "Call super.", "forImplementers", true)),
                "truncated", true)), data.get("classRules"));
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
        assertEquals(Map.of("input", "p.T#m()", "proof", "EXACT", "recordId", A.substring(0, 16),
                "usageRules", List.of(Map.of("text", "Take a write lock."), Map.of("text", "Call super.", "recordId", B.substring(0, 16), "forImplementers", true))), out.get(0));
        assertEquals("toImplement is partial", out.get(1).get("reason"), "the note stays");
        assertEquals(true, out.get(1).get("usageRulesTruncated"));
        assertFalse(out.get(1).containsKey("qualifiedName"));
        assertEquals("p.T#m()", out.get(2).get("qualifiedName"), "a short input keeps the full name");
        assertFalse(out.get(2).containsKey("input"), "H5: the agent sent the input");
        assertEquals("p.T#m()", out.get(0).get("input"), "H5: without a qualifiedName the input stays");
        assertEquals("p.T#x", out.get(3).get("input"), "H5: only EXACT verdicts leave out the input");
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
        assertEquals(Map.of("originalTarget", "dec5e6719bb649d5", "locator", Map.of("path", "guide/b.html", "lines", Map.of("first", 1, "last", 2))), kept,
                "the label is the locator's path and goes; the SDK version is the response's and goes; the locator stays");
    }

    @Test @SuppressWarnings("unchecked") void linkToAnApiRecordKeepsLabelAndLocatorAndGetsAShortTarget() {
        var api = link("com.luciad.Foo", SEC3, API_LOC);
        var secs = List.of(map("id", "explanation", "title", "T", "locator", LOC, "blocks", List.of(block("API mention EXACT", "Foo", List.of(api)))));
        var kept = ((List<Map<String, Object>>) blocksOf(sectionsOf(compact(fetched(secs))).getFirst()).getFirst().get("links")).getFirst();
        assertEquals("com.luciad.Foo", kept.get("label"));
        assertEquals(SEC3.substring(0, 16), kept.get("originalTarget"));
        assertEquals("api/Foo.html", ((Map<String, Object>) kept.get("locator")).get("path"));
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

    @SuppressWarnings("unchecked")
    @Test void excerptsOfConfigurationFilesKeepTheirTags() {
        String text = "<param name=\"map\" value=\"2\"/><script>keep()</script> TLcyMapAddOn.foo=<p>bar";
        for (String path : List.of("config/lucy/map/map_addon.cfg", "build/setup.xml")) {
            var b = block("source excerpt", text, List.of());
            var loc = map("kind", "SOURCE", "relativePath", path, "lines", map("first", 3, "last", 9));
            var response = fetched(List.of(map("id", "explanation", "title", "T", "locator", loc, "blocks", List.of(b))));
            assertEquals(text, blocksOf(sectionsOf(compact(response)).getFirst()).getFirst().get("text"), path);
        }
        assertEquals("keep this", excerpt("<script>x</script>keep this", "PARAGRAPH"));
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

    // ---- Part H: one test per rule, each with a case where the rule must not apply ----

    static final java.util.function.UnaryOperator<String> SHORT = id -> id.substring(0, CompactResponse.SHORT_ID);

    @SuppressWarnings("unchecked")
    static Map<String, Object> data(Map<String, Object> out) { return (Map<String, Object>) out.get("data"); }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> list(Object value) { return (List<Map<String, Object>>) value; }

    /** H1: a link with a locator leaves out the raw href; one without a locator, or naming a section of the response, keeps its target. */
    @Test @SuppressWarnings("unchecked") void h1RawHrefGoesWhenTheLocatorHasTheTarget() {
        var raw = link("com.luciad.Foo", "../../../gui/Foo.html", API_LOC);
        var bare = map("label", "elsewhere", "originalTarget", "https://example.com/x.html", "sdkVersion", "2024.0", "locator", null);
        var secs = List.of(map("id", "explanation", "title", "T", "locator", LOC, "blocks", List.of(block("API mention EXACT", "Foo", List.of(raw, bare)))));
        var links = list(blocksOf(sectionsOf(compact(fetched(secs))).getFirst()).getFirst().get("links"));
        assertFalse(links.get(0).containsKey("originalTarget"));
        assertEquals("api/Foo.html", ((Map<String, Object>) links.get(0).get("locator")).get("path"));
        assertEquals("https://example.com/x.html", links.get(1).get("originalTarget"), "no locator: the target is all there is");
        // A link that names a section of this response keeps its (short) target.
        var cited = link("guide/b.html", SEC1, LOC2);
        var two = List.of(map("id", "explanation", "title", "T", "locator", LOC, "blocks", List.of(block("explanation", "Text", List.of(cited)))),
                map("id", SEC1, "title", "guide/b.html", "locator", LOC2, "blocks", List.of()));
        assertEquals("dec5e6719bb649d5", list(blocksOf(sectionsOf(compact(fetched(two))).getFirst()).getFirst().get("links")).getFirst().get("originalTarget"));
    }

    /** H2: an API hit with a symbol has no citations; other hits keep them. */
    @Test void h2ApiHitsWithASymbolHaveNoCitations() {
        var cite = List.of(map("locator", API_LOC, "sectionId", "api"));
        var hits = List.of(map("recordId", A, "recordType", "API", "symbol", "p.Foo", "citations", cite, "summary", "S."),
                map("recordId", B, "recordType", "API", "citations", cite, "summary", "S."),
                map("recordId", C, "recordType", "GUIDE", "symbol", "p.Bar", "citations", cite, "summary", "S."));
        var out = list(data(compact(map("contractVersion", "read-tools/5", "tool", "search_knowledge", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("hits", hits)))).get("hits"));
        assertFalse(out.get(0).containsKey("citations"));
        assertTrue(out.get(1).containsKey("citations"), "no symbol: keeps its citations");
        assertTrue(out.get(2).containsKey("citations"), "not an API record: keeps its citations");
    }

    /** H3: linked is an object keyed by relation and direction, in the order of first use; moreLinks follows H12. */
    @Test void h3LinkedIsGroupedByRelationAndDirection() {
        var hits = List.of(map("recordId", A, "recordType", "API", "linked", List.of(link(B, "CONSTRUCTS", "Bee"), link(C, "CALLS", "Cee"), link("d".repeat(64), "CONSTRUCTS", "Dee"),
                map("recordId", "e".repeat(64), "recordType", "API", "relation", "CALLS", "direction", "IN", "title", "Eee", "citation", null)), "linkedTruncated", true));
        var hit = list(data(compact(map("contractVersion", "read-tools/5", "tool", "search_knowledge", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("hits", hits)))).get("hits")).getFirst();
        assertEquals(List.of("CONSTRUCTS OUT", "CALLS OUT", "CALLS IN"), List.copyOf(((Map<?, ?>) hit.get("linked")).keySet()));
        assertEquals(List.of(B.substring(0, 16), "d".repeat(16)), ((Map<?, ?>) hit.get("linked")).get("CONSTRUCTS OUT"));
        assertEquals(true, hit.get("moreLinks"));
        assertFalse(hit.containsKey("linkedTruncated"));
    }

    /** H4: a SOURCE locator has no kind; another kind keeps it. */
    @Test @SuppressWarnings("unchecked") void h4SourceKindIsLeftOut() {
        var secs = List.of(map("id", "explanation", "title", "T", "locator", LOC, "blocks", List.of()),
                map("id", "other", "title", "T", "locator", map("kind", "ABSENT", "reason", "none"), "blocks", List.of()));
        var out = sectionsOf(compact(fetched(secs)));
        var citations = list(((Map<String, Object>) firstSection(compact(fetched(secs))).get("record")).get("citations"));
        assertFalse(((Map<String, Object>) citations.get(0).get("locator")).containsKey("kind"));
        assertEquals("ABSENT", ((Map<String, Object>) out.get(1).get("locator")).get("kind"));
        assertEquals("PARAGRAPH", blocksOf(sectionsOf(compact(fetched(List.of(map("id", "x", "title", "T", "locator", LOC, "blocks", List.of(block("l", "t", List.of()))))))).getFirst()).getFirst().get("kind"), "a block's kind is not a locator's");
    }

    /** H5: covered with H3 in exactVerdictsLeaveOutWhatTheyRepeat; a non-EXACT verdict with a qualifiedName keeps its input. */
    @Test void h5OnlyExactVerdictsWithAQualifiedNameLoseTheirInput() {
        var verdicts = List.of(map("input", "T#m", "proof", "EXACT", "selectedRecordId", A, "qualifiedName", "p.T#m()"),
                map("input", "T#n", "proof", "AMBIGUOUS", "qualifiedName", "p.T#n()"),
                map("input", "p.U", "proof", "EXACT", "selectedRecordId", B, "qualifiedName", "p.U"));
        var out = list(data(compact(map("contractVersion", "read-tools/5", "tool", "check_symbols", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("verdicts", verdicts)))).get("verdicts"));
        assertFalse(out.get(0).containsKey("input"));
        assertEquals("T#n", out.get(1).get("input"));
        assertEquals("p.U", out.get(2).get("input"));
        assertFalse(out.get(2).containsKey("qualifiedName"), "equal to the input: the existing rule");
    }

    /** H6: the build's standing incomplete coverage is left out; a different coverage and index_status keep theirs. */
    @Test void h6StandingCoverageIsLeftOut() {
        var standing = new CompactResponse.Context("Partial ingestion coverage", java.util.Set.of());
        java.util.function.BiFunction<String, Map<String, Object>, Map<String, Object>> make = (tool, coverage) ->
                map("contractVersion", "read-tools/5", "tool", tool, "sdkVersion", "2024.0", "buildId", "b-1", "data", map("hits", List.of()), "coverage", coverage);
        assertFalse(CompactResponse.of(make.apply("search_knowledge", map("complete", false, "reason", "Partial ingestion coverage")), SHORT, standing).containsKey("coverage"));
        assertTrue(CompactResponse.of(make.apply("search_knowledge", map("complete", false, "reason", "Another reason")), SHORT, standing).containsKey("coverage"));
        assertTrue(CompactResponse.of(make.apply("search_knowledge", map("complete", true, "reason", "")), SHORT, standing).containsKey("coverage"));
        assertTrue(CompactResponse.of(make.apply("index_status", map("complete", false, "reason", "Partial ingestion coverage")), SHORT, standing).containsKey("coverage"));
        assertTrue(CompactResponse.of(make.apply("search_knowledge", map("complete", false, "reason", "Partial ingestion coverage")), SHORT).containsKey("coverage"), "no standing coverage known");
    }

    /** H7: matchedBy LEXICAL_AND_VECTOR is left out; other values stay. */
    @Test void h7UsualMatchedByIsLeftOut() {
        var hits = List.of(map("recordId", A, "recordType", "GUIDE", "matchedBy", "LEXICAL_AND_VECTOR"), map("recordId", B, "recordType", "GUIDE", "matchedBy", "LEXICAL"),
                map("recordId", C, "recordType", "GUIDE", "matchedBy", "COORDINATE"));
        var out = list(data(compact(map("contractVersion", "read-tools/5", "tool", "search_knowledge", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("hits", hits)))).get("hits"));
        assertFalse(out.get(0).containsKey("matchedBy"));
        assertEquals("LEXICAL", out.get(1).get("matchedBy"));
        assertEquals("COORDINATE", out.get(2).get("matchedBy"));
    }

    /** H8: an API title in linkedRecords loses leading modifiers and the extends, implements and permits clauses; members and other types keep theirs. */
    @Test void h8ApiTitlesInLinkedRecordsAreShortened() {
        assertEquals("class TLspCreateController", CompactResponse.typeTitle("public class TLspCreateController extends ALspController implements ILcdUndoableSource"));
        assertEquals("class TLcdGXYPanController", CompactResponse.typeTitle("@Deprecated public class TLcdGXYPanController extends ALcdGXYSmartController implements MouseListener, MouseMotionLis\u2026"));
        assertEquals("interface ILcdLogger", CompactResponse.typeTitle("public interface ILcdLogger"));
        assertEquals("class ALcdUndoable", CompactResponse.typeTitle("public abstract class ALcdUndoable extends Object implements ILcdUndoable"), "abstract is a modifier");
        assertEquals("interface I<T extends Number>", CompactResponse.typeTitle("public interface I<T extends Number> extends Base<T>"), "the type's own generic bound stays");
        assertEquals("interface Shape", CompactResponse.typeTitle("public sealed interface Shape permits Circle, Square"));
        assertEquals("enum Mode", CompactResponse.typeTitle("public enum Mode implements Flag"));
        assertEquals("public void addListener(Listener l)", CompactResponse.typeTitle("public void addListener(Listener l)"), "a member title is unchanged");
        assertEquals("void addUndoableListener(ILcdUndoableListener aUndoableListener)", CompactResponse.typeTitle("void addUndoableListener(ILcdUndoableListener aUndoableListener)"));
        var hits = List.of(map("recordId", A, "recordType", "API", "linked", List.of(link(B, "IMPLEMENTS", "public class Bee extends Base"),
                map("recordId", C, "recordType", "GUIDE", "relation", "SEE_ALSO", "direction", "IN", "title", "A guide extends nothing", "citation", null))));
        var table = (Map<String, Map<String, Object>>) data(compact(map("contractVersion", "read-tools/5", "tool", "search_knowledge", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("hits", hits)))).get("linkedRecords");
        assertEquals("class Bee", table.get(B.substring(0, 16)).get("title"));
        assertEquals("A guide extends nothing", table.get(C.substring(0, 16)).get("title"), "only API titles");
    }

    /** H9: tool and contractVersion are left out, also on errors. */
    @Test void h9ToolAndContractVersionAreLeftOut() {
        var ok = compact(map("contractVersion", "read-tools/5", "tool", "check_symbols", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("verdicts", List.of())));
        assertFalse(ok.containsKey("tool"));
        assertFalse(ok.containsKey("contractVersion"));
        assertEquals("2024.0", ok.get("sdkVersion"), "the SDK version stays");
        var failed = compact(map("contractVersion", "read-tools/5", "tool", "check_symbols", "error", map("code", "INVALID_REQUEST", "message", "m", "retryable", false)));
        assertFalse(failed.containsKey("tool"));
        assertFalse(failed.containsKey("contractVersion"));
    }

    /** H10: the build is its first 16 characters after b-; anything else is unchanged. */
    @Test void h10BuildIdIsSixteenCharacters() {
        String build = "b-" + "0123456789abcdef".repeat(4);
        var out = compact(map("contractVersion", "read-tools/5", "tool", "check_symbols", "sdkVersion", "2024.0", "buildId", build, "data", map("verdicts", List.of())));
        assertEquals("b-0123456789abcdef", out.get("buildId"));
        assertEquals("b-1", compact(map("contractVersion", "read-tools/5", "tool", "check_symbols", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("verdicts", List.of()))).get("buildId"), "not a hash: unchanged");
        assertEquals("b-0123456789abcdef", CompactResponse.shortBuild(build));
    }

    /** H11: an interface member's public abstract modifiers are left out; static, default and class members keep theirs. */
    @Test void h11InterfaceMemberModifiersAreLeftOut() {
        var verdicts = List.of(map("input", "p.I#a()", "proof", "EXACT", "selectedRecordId", A, "modifiers", List.of("public", "abstract")),
                map("input", "p.I#b()", "proof", "EXACT", "selectedRecordId", B, "modifiers", List.of("public", "static")),
                map("input", "p.I#c()", "proof", "EXACT", "selectedRecordId", C, "modifiers", List.of("public", "default")),
                map("input", "p.K#d()", "proof", "EXACT", "selectedRecordId", "d".repeat(64), "modifiers", List.of("public", "abstract")));
        var context = new CompactResponse.Context(null, java.util.Set.of(A, B, C));
        var out = list(data(CompactResponse.of(map("contractVersion", "read-tools/5", "tool", "check_symbols", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("verdicts", verdicts)), SHORT, context)).get("verdicts"));
        assertFalse(out.get(0).containsKey("modifiers"));
        assertEquals(List.of("public", "static"), out.get(1).get("modifiers"));
        assertEquals(List.of("public", "default"), out.get(2).get("modifiers"));
        assertEquals(List.of("public", "abstract"), out.get(3).get("modifiers"), "a class's abstract method is not an interface member");
    }

    /** H12: four keys have shorter names wherever they appear; other keys are unchanged. */
    @Test @SuppressWarnings("unchecked") void h12KeysGetShorterNames() {
        var hits = List.of(map("recordId", A, "recordType", "API", "symbol", "p.Foo", "linked", List.of(), "linkedTruncated", false, "summary", "S.", "citations", List.of()));
        var verdicts = List.of(map("input", "p.A", "proof", "EXACT", "selectedRecordId", A, "path", "p/A.java"));
        var search = compact(map("contractVersion", "read-tools/5", "tool", "search_knowledge", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("hits", hits)));
        var hit = list(data(search).get("hits")).getFirst();
        assertEquals("API", hit.get("type"));
        assertFalse(hit.containsKey("recordType"));
        assertEquals(A.substring(0, 16), hit.get("recordId"), "recordId keeps its name");
        var check = list(data(compact(map("contractVersion", "read-tools/5", "tool", "check_symbols", "sdkVersion", "2024.0", "buildId", "b-1", "data", map("verdicts", verdicts)))).get("verdicts")).getFirst();
        assertEquals(A.substring(0, 16), check.get("recordId"));
        assertFalse(check.containsKey("selectedRecordId"));
        var fetched = compact(fetched(List.of(map("id", "explanation", "title", "T", "locator", LOC, "blocks", List.of()))));
        var locator = (Map<String, Object>) sectionsOf(fetched).getFirst().getOrDefault("locator", Map.of());
        var record = (Map<String, Object>) firstSection(fetched).get("record");
        assertEquals("EXPLANATION", record.get("type"));
        assertEquals("guide/a.html", ((Map<String, Object>) list(record.get("citations")).getFirst().get("locator")).get("path"));
        assertTrue(locator.isEmpty() || !locator.containsKey("relativePath"));
        assertEquals("2024.0", fetched.get("sdkVersion"), "other keys are unchanged");
    }

    /** Error shape: an error response holds only the error and the build. */
    @Test void errorResponsesHoldOnlyTheErrorAndTheBuild() {
        var error = map("code", "INVALID_REQUEST", "message", "pageSize: 500 is over the maximum of 50.", "retryable", false);
        var failed = map("contractVersion", "read-tools/5", "tool", "search_knowledge", "sdkVersion", "2024.0", "buildId", "b-" + "a".repeat(64), "proof", "NOT_APPLICABLE",
                "data", null, "error", error, "counts", map("value", null, "relation", "UNKNOWN"), "coverage", map("complete", false, "reason", "Request did not produce evidence"),
                "emptyReason", "NOT_APPLICABLE", "truncated", false, "continuation", null, "trace", map("normalizedQuery", ""), "versionNotices", List.of());
        var out = compact(failed);
        assertEquals(List.of("error", "buildId"), List.copyOf(out.keySet()));
        assertEquals("b-" + "a".repeat(16), out.get("buildId"));
        assertEquals(error, out.get("error"));
        var unbound = compact(map("contractVersion", "read-tools/5", "tool", "search_knowledge", "sdkVersion", null, "buildId", null, "proof", "NOT_APPLICABLE", "error", error));
        assertEquals(List.of("error"), List.copyOf(unbound.keySet()));
        // A response without an error keeps its proof and counts.
        var ok = compact(map("contractVersion", "read-tools/5", "tool", "search_knowledge", "sdkVersion", "2024.0", "buildId", "b-1", "proof", "EXACT", "data", map("hits", List.of()),
                "counts", map("value", 0, "relation", "EXACT"), "truncated", false));
        assertEquals("EXACT", ok.get("proof"));
        assertTrue(ok.containsKey("counts"));
    }

    private static final String LICENSE = "/*\n * Copyright (c) 1999-2024 Luciad. All rights reserved.\n * More license text.\n */\n";

    private static Map<String, Object> source(Map<String, Object> locator, String text, String kind) {
        var b = block("source", text, List.of());
        b.put("kind", kind);
        var response = fetched(List.of(map("id", "explanation", "title", "T", "locator", locator, "blocks", List.of(b))));
        return blocksOf(sectionsOf(compact(response)).getFirst()).getFirst();
    }
    private static final Map<String, Object> FILE = map("kind", "SOURCE", "relativePath", "samples/A.java", "lines", map("first", 1, "last", 40));

    @Test void aLicenseCommentAtLineOneIsLeftOutAndTheFirstLineGiven() {
        var out = source(FILE, LICENSE + "\npackage samples;\n\nclass A {}", "CODE");
        assertEquals("package samples;\n\nclass A {}", out.get("text"));
        assertEquals(6, out.get("firstLine"), "4 comment lines and the blank line follow line 1");
    }

    @Test void aLicenseCommentIsKeptWhenItDoesNotApply() {
        // Not at line 1 of the file, not a Luciad copyright, only the comment, not CODE, or a method record.
        assertEquals(LICENSE + "class A {}", source(map("kind", "SOURCE", "relativePath", "samples/A.java", "lines", map("first", 5, "last", 40)), LICENSE + "class A {}", "CODE").get("text"));
        assertEquals("/* Copyright (c) 2020 Other */\nclass A {}", source(FILE, "/* Copyright (c) 2020 Other */\nclass A {}", "CODE").get("text"));
        assertEquals(LICENSE, source(FILE, LICENSE, "CODE").get("text"), "a block that is only the comment is unchanged");
        assertEquals(LICENSE + "class A {}", source(FILE, LICENSE + "class A {}", "PARAGRAPH").get("text"));
        assertEquals("class A {}", source(FILE, "class A {}", "CODE").get("text"));
        assertFalse(source(FILE, "class A {}", "CODE").containsKey("firstLine"));
        assertFalse(source(FILE, LICENSE, "CODE").containsKey("firstLine"));
    }
}
