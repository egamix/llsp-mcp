package com.luciadmcp.knowledge.mcp;

import com.luciadmcp.knowledge.domain.SymbolCoordinate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * read-tools/5: the read-tools/4 response with repeated and default values left out (Work Item 5.9).
 * The response is built and checked against the full schema first, then compacted, so the two versions
 * carry the same information:
 * <ul>
 * <li>Fields whose value is null, an empty string or an empty list are left out. Lists directly under
 * {@code data} stay, so an empty result still says {@code "hits":[]}.</li>
 * <li>A citation leaves out {@code recordId}, {@code sdkVersion} and {@code buildId} when they equal its
 * record's ID and the response's {@code sdkVersion} and {@code buildId}.</li>
 * <li>{@code applicability} is left out when it is the default: product LuciadLightspeed, the response's SDK
 * version only, no conditions, version scoped. {@code governance} is left out when the record is APPROVED.</li>
 * <li>{@code sourceEvidence} leaves out its {@code sourceId} and {@code sourceHash}, and {@code notes} when it is
 * "not-applicable"; an object left empty this way is left out.</li>
 * <li>A section's {@code locator} is left out when it equals its record's first citation locator.</li>
 * <li>A record leaves out {@code knowledgeKind} when it is the one its {@code recordType} implies (EXPLANATION:
 * DERIVED_EXPLANATION, RECIPE: RECIPE, PRACTICE: EXPERT_APPROVED_PRACTICE, others: AUTHORITATIVE_FACT), and
 * {@code proof} when it is NOT_APPLICABLE. The response's own {@code proof} stays.</li>
 * <li>The diagnostic {@code trace} is left out.</li>
 * <li>Record IDs are given by their first 16 characters when no other record of the build starts with them;
 * every tool accepts both forms. {@code edgeId} is cut to 16 characters (it is not an input).</li>
 * <li>{@code symbol} is the readable name, for example {@code com.luciad.model.TLcdVectorModel#addElement(Object,int)},
 * which {@code resolve_symbol} and {@code check_symbols} accept.</li>
 * <li>In the graph, a node summary leaves out {@code key} when it equals {@code recordId}, and an edge leaves
 * out {@code originalToken} when it equals {@code targetId}.</li>
 * <li>Search: linked records' type and title are given once (no citation), in {@code data.linkedRecords} keyed by record ID
 * (not for records that are hits themselves); each link keeps its record ID, relation and direction.</li>
 * <li>check_symbols: an {@code EXACT} verdict leaves out the standard reason "Exact match in source …" (a note after it,
 * such as "toImplement is partial", stays as the reason), and {@code qualifiedName} when it equals {@code input}.
 * {@code usageRulesTruncated} is left out when false; a usage rule, also one of {@code data.classRules}, leaves out
 * {@code forImplementers} when false, and a verdict's rule {@code recordId} when it equals its {@code selectedRecordId}.</li>
 * <li>Search hits leave out {@code snippet} when they carry a {@code summary}.</li>
 * <li>A 64-hex section ID ({@code sections[].id}, {@code sectionId}, a link's {@code originalTarget} naming a section of its
 * record) and the hashes {@code sourceSha256}, {@code notesBaselineSha256} and a picture's {@code sha256} are given by their
 * first 16 characters; sections of a response that would share 16 characters keep their full IDs.</li>
 * <li>A {@code source excerpt} paragraph of an HTML page that holds HTML tags is given as plain text ({@link HtmlText}).</li>
 * <li>A block link leaves out {@code label} when it equals the locator's path, {@code sdkVersion} when it equals the response's,
 * and {@code locator} when it names a section of the same response with the same locator.</li>
 * <li>{@code documentContentHash}, {@code pageContentHash} and {@code ordered: false} are left out.</li>
 * <li>A {@code CODE} block that starts at line 1 of a file with a block comment holding "Copyright (c)" and "Luciad" leaves
 * that comment out and gives {@code firstLine}, the number of its first remaining line; a block that is only the comment
 * is unchanged.</li>
 * <li>check_symbols {@code toImplement} is an object: the declaring type's name, then its member signatures.</li>
 * <li>check_symbols: a {@code path} shared by two or more verdicts is listed once in {@code data.paths}; those verdicts give its
 * position there.</li>
 * </ul>
 */
final class CompactResponse {
    static final int SHORT_ID = 16;
    private static final Pattern FULL_ID = Pattern.compile("[0-9a-f]{64}");
    private static final Set<String> ID_FIELDS = Set.of("recordId", "inputRecordId", "selectedRecordId", "sourceId", "targetId", "key");
    private static final Set<String> ID_LISTS = Set.of("candidateRecordIds", "nodes");
    private static final String PRODUCT = "LuciadLightspeed";
    /** The knowledge kind every record of a type has; left out when a record has it. */
    private static final Map<String, String> DEFAULT_KIND = Map.of("RECIPE", "RECIPE", "PRACTICE", "EXPERT_APPROVED_PRACTICE",
            "EXPLANATION", "DERIVED_EXPLANATION");

    private static final Set<String> HASH_FIELDS = Set.of("sourceSha256", "notesBaselineSha256", "sha256");
    private static final Set<String> LEFT_OUT = Set.of("documentContentHash", "pageContentHash");

    private final String sdkVersion, buildId;
    private final UnaryOperator<String> shortId;
    /** Section IDs that share their first 16 characters with another section ID of the response; given in full. */
    private final Set<String> clashing = new java.util.HashSet<>();
    /** Per fetched record (by identity of its item): the full section IDs of the response and their locators. */
    private final java.util.IdentityHashMap<Object, Map<String, Object>> sectionLocators = new java.util.IdentityHashMap<>();
    /** Whether the section being mapped cites an HTML page; only then is a {@code source excerpt} read as HTML. */
    private boolean htmlSection = true;

    private final Context context;

    private CompactResponse(String sdkVersion, String buildId, UnaryOperator<String> shortId, Context context) {
        this.sdkVersion = sdkVersion; this.buildId = buildId; this.shortId = shortId; this.context = context;
    }

    /**
     * What the server knows about the build and the request that the response itself does not say.
     *
     * @param coverageReason the reason of the build's standing incomplete coverage ({@code index_status} gives the same);
     *     a response whose {@code coverage} is incomplete for exactly this reason leaves it out. Null: no standing coverage.
     * @param interfaceMembers IDs of the records of interface members; their {@code modifiers} are left out when they are
     *     {@code public} and {@code abstract}, which an interface member always has
     */
    record Context(String coverageReason, java.util.Set<String> interfaceMembers) {
        static final Context NONE = new Context(null, java.util.Set.of());
    }

    static Map<String, Object> of(Map<String, Object> response, UnaryOperator<String> shortId) { return of(response, shortId, Context.NONE); }

    /** @param shortId gives the short form of a full record ID, or the full ID when the short one is not unique */
    @SuppressWarnings("unchecked")
    static Map<String, Object> of(Map<String, Object> response, UnaryOperator<String> shortId, Context context) {
        String tool = (String) response.get("tool");
        // An error response holds only the error and the build.
        if (response.get("error") instanceof Map<?, ?> error && !error.isEmpty()) {
            var out = new LinkedHashMap<String, Object>();
            out.put("error", error);
            if (response.get("buildId") instanceof String build && !build.isEmpty()) out.put("buildId", shortBuild(build));
            return out;
        }
        var compact = new CompactResponse((String) response.get("sdkVersion"), (String) response.get("buildId"), shortId, context);
        compact.scan(response);
        var out = compact.map(response, null, null);
        if ("search_knowledge".equals(tool) && out.get("data") instanceof Map<?, ?> data) linkedRecords((Map<String, Object>) data);
        if ("check_symbols".equals(tool) && out.get("data") instanceof Map<?, ?> data) verdicts((Map<String, Object>) data);
        // The caller sent both; the response holds neither.
        out.remove("tool");
        out.remove("contractVersion");
        if (out.get("buildId") instanceof String build) out.put("buildId", shortBuild(build));
        if (!"index_status".equals(tool) && context.coverageReason() != null && out.get("coverage") instanceof Map<?, ?> c && c.size() == 2
                && Boolean.FALSE.equals(c.get("complete")) && context.coverageReason().equals(c.get("reason"))) out.remove("coverage");
        return out;
    }

    /** Reads the section IDs and locators of the response before it is compacted. */
    @SuppressWarnings("unchecked")
    private void scan(Map<String, Object> response) {
        if (!(response.get("data") instanceof Map<?, ?> data)) return;
        var prefixes = new java.util.HashMap<String, Set<String>>();
        java.util.function.Consumer<Object> note = id -> {
            if (id instanceof String s && FULL_ID.matcher(s).matches()) prefixes.computeIfAbsent(s.substring(0, SHORT_ID), k -> new java.util.HashSet<>()).add(s);
        };
        if (data.get("records") instanceof List<?> records) for (Object r : records) {
            if (!(r instanceof Map<?, ?> found)) continue;
            var locators = new java.util.HashMap<String, Object>();
            if (found.get("sections") instanceof List<?> sections) for (Object sec : sections)
                if (sec instanceof Map<?, ?> m) { note.accept(m.get("id")); locators.put((String) m.get("id"), m.get("locator")); }
            if (found.get("record") instanceof Map<?, ?> item) {
                if (item.get("citations") instanceof List<?> cs) for (Object c : cs) if (c instanceof Map<?, ?> m) note.accept(m.get("sectionId"));
                sectionLocators.put(item, locators);
            }
        }
        if (data.get("hits") instanceof List<?> hits) for (Object h : hits)
            if (h instanceof Map<?, ?> hit && hit.get("citations") instanceof List<?> cs) for (Object c : cs) if (c instanceof Map<?, ?> m) note.accept(m.get("sectionId"));
        prefixes.values().stream().filter(ids -> ids.size() > 1).forEach(clashing::addAll);
    }

    /** {@code b-} and the first 16 characters of the build hash; anything else unchanged. */
    static String shortBuild(String buildId) {
        return buildId != null && buildId.matches("b-[0-9a-f]{64}") ? buildId.substring(0, 2 + SHORT_ID) : buildId;
    }

    private String section(String id) { return clashing.contains(id) ? id : id.substring(0, SHORT_ID); }

    /**
     * A block link without what the same response already says: the label when it is the locator's path, the SDK version when
     * it is the response's, the locator when it is that of the section the link names (which the response holds). The target
     * is shortened when it is a section of this record or a record.
     */
    private Map<?, ?> link(Map<?, ?> in, Map<?, ?> record) {
        var out = new LinkedHashMap<Object, Object>(in);
        Object locator = in.get("locator");
        String path = locator instanceof Map<?, ?> l ? (String) l.get("relativePath") : null;
        if (path != null && path.equals(in.get("label"))) out.remove("label");
        if (sdkVersion != null && sdkVersion.equals(in.get("sdkVersion"))) out.remove("sdkVersion");
        if (in.get("originalTarget") instanceof String target && FULL_ID.matcher(target).matches()) {
            var known = record == null ? null : sectionLocators.get(record);
            if (known != null && known.containsKey(target)) {
                out.put("originalTarget", section(target));
                if (locator != null && locator.equals(known.get(target))) out.remove("locator");
            } else if (!shortId.apply(target).equals(target)) out.put("originalTarget", shortId.apply(target));
            // A link whose label is its path points at a section of the record (a cited excerpt), here paged out or not selected.
            else if (path != null && path.equals(in.get("label"))) out.put("originalTarget", section(target));
        } else if (locator != null && in.get("originalTarget") instanceof String target) {
            // The raw href: the locator names the same target. A target that names a section of this response stays.
            var known = record == null ? null : sectionLocators.get(record);
            if (known == null || !known.containsKey(target)) out.remove("originalTarget");
        }
        return out;
    }

    static final String EXACT_REASON = "Exact match in source ";

    /**
     * check_symbols: leaves out what an {@code EXACT} verdict already says. The standard reason repeats the proof and the
     * name; only a note after it ("; toImplement is partial") stays. {@code qualifiedName} goes when it equals the input,
     * false flags go, and a rule's {@code recordId} goes when it is the verdict's own record.
     */
    @SuppressWarnings("unchecked")
    private static void verdicts(Map<String, Object> data) {
        if (!(data.get("verdicts") instanceof List<?> verdicts)) return;
        for (Object entry : verdicts) {
            if (!(entry instanceof Map<?, ?> m)) continue;
            var verdict = (Map<String, Object>) m;
            if ("EXACT".equals(verdict.get("proof")) && verdict.get("reason") instanceof String reason && reason.startsWith(EXACT_REASON)) {
                int note = reason.indexOf("; ");
                if (note < 0) verdict.remove("reason");
                else verdict.put("reason", reason.substring(note + 2));
            }
            if (verdict.containsKey("qualifiedName") && verdict.get("qualifiedName").equals(verdict.get("input"))) verdict.remove("qualifiedName");
            // The agent sent the input and verdicts are in request order; the name found is the new information.
            else if (verdict.containsKey("qualifiedName") && "EXACT".equals(verdict.get("proof"))) verdict.remove("input");
            if (Boolean.FALSE.equals(verdict.get("usageRulesTruncated"))) verdict.remove("usageRulesTruncated");
            if (verdict.get("toImplement") instanceof List<?> keys && !keys.isEmpty() && keys.stream().allMatch(k -> k instanceof String t && t.indexOf('#') > 0)) {
                var byType = new LinkedHashMap<String, List<String>>();
                for (Object k : keys) {
                    String t = (String) k;
                    int hash = t.indexOf('#');
                    byType.computeIfAbsent(t.substring(0, hash), x -> new ArrayList<>()).add(t.substring(hash + 1));
                }
                verdict.put("toImplement", byType);
            }
            if (!(verdict.get("usageRules") instanceof List<?> rules)) continue;
            for (Object r : rules) {
                var rule = (Map<String, Object>) r;
                if (Boolean.FALSE.equals(rule.get("forImplementers"))) rule.remove("forImplementers");
                if (rule.containsKey("recordId") && rule.get("recordId").equals(verdict.get("recordId"))) rule.remove("recordId");
            }
        }
        if (data.get("classRules") instanceof Map<?, ?> classes) for (Object of : classes.values())
            if (of instanceof Map<?, ?> entry && entry.get("rules") instanceof List<?> rules)
                for (Object r : rules) if (Boolean.FALSE.equals(((Map<?, ?>) r).get("forImplementers"))) ((Map<?, ?>) r).remove("forImplementers");
        paths(data, (List<?>) verdicts);
    }

    /**
     * check_symbols: a path that two or more verdicts share is listed once in {@code data.paths}, in the order of first use,
     * and those verdicts give its position there; a path used once stays a string on its verdict.
     */
    @SuppressWarnings("unchecked")
    private static void paths(Map<String, Object> data, List<?> verdicts) {
        var uses = new LinkedHashMap<String, Integer>();
        for (Object v : verdicts) if (v instanceof Map<?, ?> m && m.get("path") instanceof String p) uses.merge(p, 1, Integer::sum);
        var shared = new ArrayList<String>();
        uses.forEach((p, n) -> { if (n > 1) shared.add(p); });
        if (shared.isEmpty()) return;
        for (Object v : verdicts) {
            var verdict = (Map<String, Object>) v;
            if (verdict.get("path") instanceof String p && shared.contains(p)) verdict.put("path", shared.indexOf(p));
        }
        data.put("paths", shared);
    }

    private static final Set<String> LINK_FIELDS = Set.of("recordId", "relation", "direction");

    /**
     * Search: each linked record's type and title go once into {@code data.linkedRecords}, keyed by record ID,
     * as graph results list nodes once and edges by ID. A link keeps {@code recordId}, {@code relation} and
     * {@code direction}. A record that is itself a hit of the response has no entry. The citation is left out: get_record
     * returns it when the record is opened.
     */
    @SuppressWarnings("unchecked")
    private static void linkedRecords(Map<String, Object> data) {
        if (!(data.get("hits") instanceof List<?> hits)) return;
        var hitIds = new java.util.HashSet<Object>();
        for (Object hit : hits) if (hit instanceof Map<?, ?> h) hitIds.add(h.get("recordId"));
        var records = new LinkedHashMap<String, Object>();
        for (Object hit : hits) {
            if (!(hit instanceof Map<?, ?> h) || !(h.get("linked") instanceof List<?> linked)) continue;
            for (Object entry : linked) {
                var link = (Map<String, Object>) entry;
                var details = new LinkedHashMap<String, Object>();
                link.forEach((field, value) -> { if (!LINK_FIELDS.contains(field) && !field.equals("citation")) details.put(field, value); });
                link.keySet().retainAll(LINK_FIELDS);
                Object id = link.get("recordId");
                if ("API".equals(details.get("type")) && details.get("title") instanceof String title) details.put("title", typeTitle(title));
                if (!hitIds.contains(id)) records.putIfAbsent((String) id, details);
            }
            // The links of a hit are its record IDs grouped by relation and direction, in the order of first use.
            var grouped = new LinkedHashMap<String, List<Object>>();
            for (Object entry : linked) {
                var link = (Map<?, ?>) entry;
                grouped.computeIfAbsent(link.get("relation") + " " + link.get("direction"), k -> new ArrayList<>()).add(link.get("recordId"));
            }
            ((Map<String, Object>) h).put("linked", grouped);
        }
        if (!records.isEmpty()) data.put("linkedRecords", records);
    }

    private static final Pattern TYPE_TITLE = Pattern.compile(
            "^(?:(?:@\\w+(?:\\([^)]*\\))?|public|protected|private|abstract|final|static|sealed|non-sealed|strictfp)\\s+)*((?:class|interface|enum|record|@interface)\\s+[^\\s(<]+.*)$", Pattern.DOTALL);

    /**
     * A type's title without its leading modifiers and annotations and without its {@code extends}, {@code implements} and
     * {@code permits} clauses: {@code public class X extends Y implements Z} becomes {@code class X}. The type's own generic
     * parameters stay. A title that is not a type's (a member's) is unchanged.
     */
    static String typeTitle(String title) {
        var m = TYPE_TITLE.matcher(title);
        if (!m.matches()) return title;
        String rest = m.group(1);
        int depth = 0;
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c == '<') depth++;
            else if (c == '>') depth = Math.max(0, depth - 1);
            else if (depth == 0 && c == ' ' && (rest.startsWith(" extends ", i) || rest.startsWith(" implements ", i) || rest.startsWith(" permits ", i)))
                return rest.substring(0, i);
        }
        return rest;
    }

    private Map<String, Object> map(Map<?, ?> in, String key, Map<?, ?> record) {
        boolean outerHtml = htmlSection;
        try { return mapFields(in, key, record); } finally { htmlSection = outerHtml; }
    }

    private Map<String, Object> mapFields(Map<?, ?> in, String key, Map<?, ?> record) {
        if (in.containsKey("recordId") && in.containsKey("citations")) record = in;
        else if (in.get("record") instanceof Map<?, ?> fetched && fetched.containsKey("citations")) record = fetched; // get_record: sections sit beside it
        if ("sections".equals(key) && in.get("blocks") instanceof List<?> blocks) {
            in = withoutLicense(in, blocks, record);
            htmlSection = htmlPage(in.containsKey("locator") ? in.get("locator") : record == null ? null : firstLocator(record));
        }
        boolean link = "links".equals(key) && in.containsKey("originalTarget");
        if (link) in = link(in, record);
        boolean excerpt = "blocks".equals(key) && "PARAGRAPH".equals(in.get("kind")) && "source excerpt".equals(in.get("label"));
        var out = new LinkedHashMap<String, Object>();
        boolean citation = in.containsKey("locator") && in.containsKey("buildId") && in.containsKey("sdkVersion") && key != null;
        for (var entry : in.entrySet()) {
            String field = (String) entry.getKey();
            Object value = entry.getValue();
            if (value == null || "".equals(value)) continue;
            if (citation && (field.equals("recordId") && record != null && value.equals(record.get("recordId"))
                    || field.equals("sdkVersion") && value.equals(sdkVersion) || field.equals("buildId") && value.equals(buildId))) continue;
            if (key == null && field.equals("trace")) continue;
            if (field.equals("knowledgeKind") && value.equals(DEFAULT_KIND.getOrDefault(in.get("recordType"), "AUTHORITATIVE_FACT"))) continue;
            if (field.equals("proof") && "NOT_APPLICABLE".equals(value) && in.containsKey("recordType") && in.containsKey("citations")) continue;
            if (field.equals("applicability") && defaultApplicability(value)) continue;
            if (field.equals("governance") && value instanceof Map<?, ?> g && "APPROVED".equals(g.get("approval"))) continue;
            if ("sourceEvidence".equals(key) && (field.equals("sourceId") || field.equals("sourceHash")
                    || field.equals("notes") && "not-applicable".equals(value))) continue;
            if (field.equals("snippet") && in.get("summary") instanceof String && in.containsKey("citations")) continue;
            // An API hit's page follows from its symbol; get_record gives the full citation.
            if (field.equals("citations") && "hits".equals(key) && "API".equals(in.get("recordType")) && in.get("symbol") instanceof String sym && !sym.isEmpty()) continue;
            if (field.equals("kind") && "locator".equals(key) && "SOURCE".equals(value)) continue;
            if (field.equals("matchedBy") && "LEXICAL_AND_VECTOR".equals(value)) continue;
            if (field.equals("modifiers") && value instanceof List<?> mods && mods.equals(List.of("public", "abstract"))
                    && in.get("selectedRecordId") instanceof String selected && context.interfaceMembers().contains(selected)) continue;
            if (LEFT_OUT.contains(field) || field.equals("ordered") && Boolean.FALSE.equals(value)) continue;
            if (value instanceof String hex && FULL_ID.matcher(hex).matches()) {
                if (field.equals("sectionId") || field.equals("id") && "sections".equals(key)) { out.put(field, section(hex)); continue; }
                if (HASH_FIELDS.contains(field)) { out.put(field, hex.substring(0, SHORT_ID)); continue; }
            }
            if (link && field.equals("originalTarget")) { out.put(field, value); continue; }
            if (excerpt && htmlSection && field.equals("text") && value instanceof String html && HtmlText.hasTag(html)) {
                String plain = HtmlText.plain(html);
                out.put(field, plain.isEmpty() ? html : plain);
                continue;
            }
            if (field.equals("key") && value.equals(in.get("recordId"))) continue;
            if (field.equals("originalToken") && value.equals(in.get("targetId"))) continue;
            if (field.equals("locator") && key != null && key.equals("sections") && record != null && value.equals(firstLocator(record))) continue;
            Object compacted = value(value, field, record);
            if (compacted instanceof List<?> list && list.isEmpty() && !"data".equals(key)) continue;
            if (compacted instanceof Map<?, ?> m && m.isEmpty() && value instanceof Map<?, ?> was && !was.isEmpty()) continue;
            out.put(field, compacted);
        }
        return renamed(out);
    }

    /**
     * The section with the license comment taken off its first code block, when the block starts at line 1 of the file.
     * The section's locator is the one it holds or, when left out, its record's first citation locator.
     */
    private static Map<?, ?> withoutLicense(Map<?, ?> section, List<?> blocks, Map<?, ?> record) {
        Object locator = section.containsKey("locator") ? section.get("locator") : record == null ? null : firstLocator(record);
        if (!(locator instanceof Map<?, ?> l) || !(l.get("lines") instanceof Map<?, ?> lines) || !(lines.get("first") instanceof Number first) || first.intValue() != 1) return section;
        var out = new ArrayList<Object>(blocks.size());
        boolean changed = false;
        for (Object block : blocks) {
            if (!changed && block instanceof Map<?, ?> b && "CODE".equals(b.get("kind")) && b.get("text") instanceof String text) {
                int removed = licenseLines(text);
                if (removed > 0) {
                    var copy = new LinkedHashMap<Object, Object>(b);
                    copy.put("text", text.substring(licenseEnd(text)));
                    copy.put("firstLine", first.intValue() + removed);
                    out.add(copy);
                    changed = true;
                    continue;
                }
            }
            out.add(block);
        }
        if (!changed) return section;
        var copy = new LinkedHashMap<Object, Object>(section);
        copy.put("blocks", out);
        return copy;
    }

    /** Where the code after a leading license comment starts, or 0 when the text has no such comment or nothing after it. */
    private static int licenseEnd(String text) {
        if (!text.startsWith("/*")) return 0;
        int close = text.indexOf("*/");
        if (close < 0) return 0;
        String comment = text.substring(0, close + 2);
        if (!comment.contains("Copyright (c)") || !comment.contains("Luciad")) return 0;
        int end = close + 2, n = text.length();
        // The rest of the comment's last line goes with it when it is blank, then the blank lines after it.
        int p = end;
        while (p < n && (text.charAt(p) == ' ' || text.charAt(p) == '\t' || text.charAt(p) == '\r')) p++;
        if (p < n && text.charAt(p) == '\n') {
            end = p + 1;
            while (true) {
                int q = end;
                while (q < n && (text.charAt(q) == ' ' || text.charAt(q) == '\t' || text.charAt(q) == '\r')) q++;
                if (q < n && text.charAt(q) == '\n') end = q + 1; else break;
            }
        }
        return text.substring(end).isBlank() ? 0 : end;
    }

    /** The number of lines {@link #licenseEnd} removes; 0 when the comment stays. */
    private static int licenseLines(String text) {
        int end = licenseEnd(text);
        return end == 0 ? 0 : (int) text.substring(0, end).chars().filter(c -> c == '\n').count();
    }

    /** Four long key names are given as plain shorter words wherever they appear. */
    static final Map<String, String> RENAMES = Map.of("relativePath", "path", "recordType", "type", "selectedRecordId", "recordId", "linkedTruncated", "moreLinks");

    private static Map<String, Object> renamed(Map<String, Object> in) {
        if (in.keySet().stream().noneMatch(RENAMES::containsKey)) return in;
        var out = new LinkedHashMap<String, Object>();
        in.forEach((field, value) -> out.put(RENAMES.getOrDefault(field, field), value));
        return out;
    }

    private Object value(Object value, String field, Map<?, ?> record) {
        if (value instanceof Map<?, ?> m) return map(m, field, record);
        if (value instanceof List<?> list) {
            var out = new ArrayList<Object>(list.size());
            for (Object v : list) out.add(ID_LISTS.contains(field) && v instanceof String s ? id(s) : value(v, field, record));
            return out;
        }
        if (value instanceof String s) {
            if (ID_FIELDS.contains(field)) return id(s);
            if (field.equals("edgeId") && FULL_ID.matcher(s).matches()) return s.substring(0, SHORT_ID);
            if (field.equals("symbol") && s.startsWith("symbol:1:")) return readable(s);
        }
        return value;
    }

    private String id(String value) { return FULL_ID.matcher(value).matches() ? shortId.apply(value) : value; }

    private boolean defaultApplicability(Object value) {
        return value instanceof Map<?, ?> a && PRODUCT.equals(a.get("product")) && List.of(Objects.requireNonNullElse(sdkVersion, "")).equals(a.get("sdkVersions"))
                && (a.get("conditions") == null || a.get("conditions") instanceof List<?> c && c.isEmpty()) && "VERSION_SCOPED".equals(a.get("scope"));
    }

    /** An excerpt of a configuration or XML file keeps its text as stored: tags such as {@code <param>} are its content. */
    private static boolean htmlPage(Object locator) {
        if (!(locator instanceof Map<?, ?> l) || !((l.containsKey("relativePath") ? l.get("relativePath") : l.get("path")) instanceof String path)) return true;
        String lower = path.toLowerCase(java.util.Locale.ROOT);
        return lower.endsWith(".html") || lower.endsWith(".htm");
    }

    private static Object firstLocator(Map<?, ?> record) {
        return record.get("citations") instanceof List<?> c && !c.isEmpty() && c.getFirst() instanceof Map<?, ?> first ? first.get("locator") : null;
    }

    /** The name resolve_symbol and check_symbols accept; the coordinate itself when it cannot be read. */
    static String readable(String coordinate) {
        try {
            var s = SymbolCoordinate.parse(coordinate);
            if (s.member().isEmpty()) return s.owner();
            boolean callable = s.elementKind().equals("METHOD") || s.elementKind().equals("CONSTRUCTOR");
            return s.owner() + "#" + s.member() + (callable ? "(" + String.join(",", s.parameterTypes()) + ")" : "");
        } catch (IllegalArgumentException e) { return coordinate; }
    }
}
