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
 * {@code usageRulesTruncated} is left out when false; a usage rule leaves out {@code forImplementers} when false and
 * {@code recordId} when it equals the verdict's {@code selectedRecordId}.</li>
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

    private final String sdkVersion, buildId;
    private final UnaryOperator<String> shortId;

    private CompactResponse(String sdkVersion, String buildId, UnaryOperator<String> shortId) {
        this.sdkVersion = sdkVersion; this.buildId = buildId; this.shortId = shortId;
    }

    /** @param shortId gives the short form of a full record ID, or the full ID when the short one is not unique */
    static Map<String, Object> of(Map<String, Object> response, UnaryOperator<String> shortId) {
        var compact = new CompactResponse((String) response.get("sdkVersion"), (String) response.get("buildId"), shortId);
        var out = compact.map(response, null, null);
        if ("search_knowledge".equals(out.get("tool")) && out.get("data") instanceof Map<?, ?> data) linkedRecords((Map<String, Object>) data);
        if ("check_symbols".equals(out.get("tool")) && out.get("data") instanceof Map<?, ?> data) verdicts((Map<String, Object>) data);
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
            if (Boolean.FALSE.equals(verdict.get("usageRulesTruncated"))) verdict.remove("usageRulesTruncated");
            if (!(verdict.get("usageRules") instanceof List<?> rules)) continue;
            for (Object r : rules) {
                var rule = (Map<String, Object>) r;
                if (Boolean.FALSE.equals(rule.get("forImplementers"))) rule.remove("forImplementers");
                if (rule.containsKey("recordId") && rule.get("recordId").equals(verdict.get("selectedRecordId"))) rule.remove("recordId");
            }
        }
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
                if (!hitIds.contains(id)) records.putIfAbsent((String) id, details);
            }
        }
        if (!records.isEmpty()) data.put("linkedRecords", records);
    }

    private Map<String, Object> map(Map<?, ?> in, String key, Map<?, ?> record) {
        if (in.containsKey("recordId") && in.containsKey("citations")) record = in;
        else if (in.get("record") instanceof Map<?, ?> fetched && fetched.containsKey("citations")) record = fetched; // get_record: sections sit beside it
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
            if (field.equals("key") && value.equals(in.get("recordId"))) continue;
            if (field.equals("originalToken") && value.equals(in.get("targetId"))) continue;
            if (field.equals("locator") && key != null && key.equals("sections") && record != null && value.equals(firstLocator(record))) continue;
            Object compacted = value(value, field, record);
            if (compacted instanceof List<?> list && list.isEmpty() && !"data".equals(key)) continue;
            if (compacted instanceof Map<?, ?> m && m.isEmpty() && value instanceof Map<?, ?> was && !was.isEmpty()) continue;
            out.put(field, compacted);
        }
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
