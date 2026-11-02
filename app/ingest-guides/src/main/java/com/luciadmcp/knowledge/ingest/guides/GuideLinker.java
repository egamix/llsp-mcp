package com.luciadmcp.knowledge.ingest.guides;

import com.luciadmcp.knowledge.domain.KnowledgeRecord;
import com.luciadmcp.knowledge.domain.ReferenceResolution;
import com.luciadmcp.knowledge.domain.RelationshipType;
import com.luciadmcp.knowledge.domain.StoredCatalogRecord;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Story 3.5: resolves the names a guide section mentions against the version-scoped catalog, never guessing.
 * A Javadoc link resolves by its page path (to the member when its anchor matches a catalog record, else to
 * the type of that page); a qualified name by the type's fully qualified name; a simple name only when exactly
 * one catalog type has it. Zero matches is {@code UNRESOLVED}, several is {@code AMBIGUOUS} with the
 * candidates. Every verdict is a {@code SEE_ALSO} {@link ReferenceResolution} from the guide record; an exact
 * one also carries the target key and the edge evidence.
 */
public final class GuideLinker {
    /** A verdict, and for an exact one the catalog key to link to and the edge evidence. */
    public record Link(ReferenceResolution resolution, Optional<String> targetKey, String evidence) {}

    private final String sdkVersion;
    private final Map<String, List<StoredCatalogRecord>> byPathAnchor = new HashMap<>();
    private final Map<String, List<StoredCatalogRecord>> typeByPath = new HashMap<>();
    private final Map<String, List<StoredCatalogRecord>> byFqn = new HashMap<>();
    private final Map<String, List<StoredCatalogRecord>> bySimple = new HashMap<>();
    private final Map<String, StoredCatalogRecord> byId = new HashMap<>();

    public GuideLinker(List<StoredCatalogRecord> catalog, String sdkVersion) {
        this.sdkVersion = sdkVersion;
        for (StoredCatalogRecord stored : catalog) {
            var r = stored.record();
            if (!r.sdkVersion().equals(sdkVersion)) continue;
            byId.put(stored.recordId(), stored);
            boolean type = "TYPE".equals(r.kind());
            if (type) {
                typeByPath.computeIfAbsent(r.relativePath(), k -> new ArrayList<>()).add(stored);
                byFqn.computeIfAbsent(r.typeFqn(), k -> new ArrayList<>()).add(stored);
                bySimple.computeIfAbsent(r.simpleName(), k -> new ArrayList<>()).add(stored);
            } else if (!r.anchor().isEmpty()) {
                byPathAnchor.computeIfAbsent(r.relativePath() + "#" + normalizeAnchor(r.anchor(), pageTypeName(r.relativePath())), k -> new ArrayList<>()).add(stored);
            }
        }
    }

    public List<Link> link(GuideSection section) {
        KnowledgeRecord record = section.record();
        var out = new ArrayList<Link>();
        for (NameMention m : section.mentions()) out.add(resolve(record, m));
        return out;
    }

    private Link resolve(KnowledgeRecord source, NameMention m) {
        ReferenceResolution.Kind kind;
        ReferenceResolution.Reason missing;
        List<StoredCatalogRecord> matches;
        switch (m.kind()) {
            case JAVADOC_LINK -> {
                missing = ReferenceResolution.Reason.MISSING_LOCATOR;
                List<StoredCatalogRecord> members = m.anchor().isEmpty() ? List.of()
                        : byPathAnchor.getOrDefault(m.javadocPath() + "#" + normalizeAnchor(m.anchor(), pageTypeName(m.javadocPath())), List.of());
                if (!members.isEmpty()) { kind = ReferenceResolution.Kind.MEMBER_LOCATOR; matches = members; }
                else { kind = ReferenceResolution.Kind.LOCAL_LOCATOR; matches = typeByPath.getOrDefault(m.javadocPath(), List.of()); }
            }
            case QUALIFIED_NAME -> {
                kind = ReferenceResolution.Kind.QUALIFIED_NAME;
                missing = ReferenceResolution.Reason.MISSING_QUALIFIED_NAME;
                matches = byFqn.getOrDefault(m.token(), List.of());
            }
            default -> {
                kind = ReferenceResolution.Kind.SIMPLE_NAME;
                missing = ReferenceResolution.Reason.MISSING_NAME;
                matches = bySimple.getOrDefault(m.token(), List.of());
            }
        }
        List<String> ids = matches.stream().map(StoredCatalogRecord::recordId).distinct().sorted().toList();
        var status = ids.isEmpty() ? ReferenceResolution.Status.UNRESOLVED
                : ids.size() == 1 ? ReferenceResolution.Status.EXACT : ReferenceResolution.Status.AMBIGUOUS;
        var reason = switch (status) {
            case EXACT -> ReferenceResolution.Reason.MATCHED;
            case AMBIGUOUS -> ReferenceResolution.Reason.COMPETING_CANDIDATES;
            case UNRESOLVED -> missing;
        };
        String selected = status == ReferenceResolution.Status.EXACT ? ids.getFirst() : "";
        var resolution = new ReferenceResolution(sdkVersion, source.id(), source.locator().relativePath(), source.locator().anchor().orElse(""),
                RelationshipType.SEE_ALSO, m.token(), m.locator(), status, kind, reason, ids, selected);
        Optional<String> target = selected.isEmpty() ? Optional.empty() : Optional.of(byId.get(selected).record().canonicalKey());
        String evidence = m.kind() == NameMention.Kind.JAVADOC_LINK ? "link " + m.locator() : "name " + m.token();
        return new Link(resolution, target, evidence);
    }

    /**
     * One comparable form for catalog anchors ({@code name(java.lang.String)}, {@code <init>(int)}) and the
     * legacy Javadoc anchors guides link to ({@code name-java.lang.String-}, {@code getScale--}): parameter
     * types reduced to simple names, generics erased, arrays and varargs as {@code []}. A legacy anchor whose
     * name is the page's type name is a constructor. Field anchors pass through.
     */
    /** Simple type name of a Javadoc page: the file stem after its last '.' (nested types are {@code Outer.Inner.html}). */
    static String pageTypeName(String javadocPath) {
        String stem = javadocPath.substring(javadocPath.lastIndexOf('/') + 1).replaceFirst("\\.html$", "");
        return stem.substring(stem.lastIndexOf('.') + 1);
    }

    static String normalizeAnchor(String anchor, String typeName) {
        String a = anchor.strip();
        if (a.isEmpty()) return "";
        String name;
        List<String> params = new ArrayList<>();
        int open = a.indexOf('(');
        if (open >= 0) {
            name = a.substring(0, open);
            int close = a.lastIndexOf(')');
            String inner = eraseGenerics(close > open ? a.substring(open + 1, close) : a.substring(open + 1));
            for (String p : inner.split(",")) if (!p.isBlank()) params.add(p.strip());
        } else if (a.endsWith("-") && a.indexOf('-') < a.length() - 1) {
            int dash = a.indexOf('-');
            name = a.substring(0, dash);
            for (String p : a.substring(dash + 1, a.length() - 1).split("-")) if (!p.isBlank()) params.add(p.replace(":A", "[]"));
        } else {
            return a; // a field, enum constant or type anchor
        }
        if (!typeName.isEmpty() && name.equals(typeName)) name = "<init>";
        var simple = new ArrayList<String>();
        for (String p : params) {
            int dims = 0;
            while (p.endsWith("[]")) { dims++; p = p.substring(0, p.length() - 2).strip(); }
            if (p.endsWith("...")) { dims++; p = p.substring(0, p.length() - 3).strip(); }
            simple.add(p.substring(p.lastIndexOf('.') + 1) + "[]".repeat(dims));
        }
        return name + "(" + String.join(",", simple) + ")";
    }

    private static String eraseGenerics(String s) {
        var out = new StringBuilder();
        int depth = 0;
        for (char c : s.toCharArray()) {
            if (c == '<') depth++;
            else if (c == '>') depth = Math.max(0, depth - 1);
            else if (depth == 0) out.append(c);
        }
        return out.toString();
    }
}
