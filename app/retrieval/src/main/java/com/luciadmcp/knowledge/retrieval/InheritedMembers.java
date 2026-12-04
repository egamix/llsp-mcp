package com.luciadmcp.knowledge.retrieval;

import com.luciadmcp.knowledge.domain.*;
import java.util.*;

/**
 * Finds a member that a type inherits but does not declare, such as {@code TLspCreateController#appendController}
 * declared on {@code ALspController}. Javadoc lists only declared members, so exact resolution reports these as
 * unknown although Java code may call them. Lookup follows Java: the superclass chain first, then the interfaces,
 * nearest first. Constructors are never inherited.
 *
 * <p>Used by the MCP read tools only. Grounding checks keep exact resolution, so stored explanations do not change.
 */
public final class InheritedMembers {
    /** Most supertypes visited for one query; deep hierarchies in the SDK stay well below this. */
    public static final int MAX_TYPES = 64;
    private static final int MAX_EDGES = 2000;
    private static final Set<RelationshipType> SUPERCLASS = Set.of(RelationshipType.EXTENDS_CLASS);
    private static final Set<RelationshipType> INTERFACES = Set.of(RelationshipType.IMPLEMENTS, RelationshipType.EXTENDS_INTERFACE);

    /** {@code result} resolved on {@code declaringType}; {@code ownerType} is the type the query named. */
    public record Found(ExactSymbolResult result, String ownerType, String declaringType, int work) {}

    private final ExactSymbolResolver resolver;
    private final SymbolSource symbols;
    private final RelationshipStore relations;

    public InheritedMembers(SymbolSource symbols, RelationshipStore relations) {
        this.symbols = Objects.requireNonNull(symbols);
        this.relations = Objects.requireNonNull(relations);
        this.resolver = new ExactSymbolResolver(symbols);
    }

    /**
     * Resolves {@code query} on the supertypes of the type it names. Empty when the query names no member, its
     * owner is not exactly one type, or no supertype declares a matching member. A found result may be EXACT,
     * AMBIGUOUS (overloads) or INCOMPLETE_EVIDENCE (no parameter list), as on the declaring type itself.
     */
    public Optional<Found> resolve(ExactSymbolQuery query) {
        var parts = split(query.symbol());
        if (parts == null) return Optional.empty();
        int work = 0;
        var owner = resolver.resolve(with(query, parts[0]));
        work += owner.workCharged();
        if (owner.proof() != ExactSymbolResult.Proof.EXACT || owner.matches().size() != 1) return Optional.empty();
        var ownerRecord = symbols.byRecordId(owner.matches().getFirst().recordId());
        if (ownerRecord.isEmpty() || !ownerRecord.get().record().kind().equals("TYPE")) return Optional.empty();
        String ownerKey = ownerRecord.get().record().canonicalKey();
        String member = parts[1];
        String name = member.contains("(") ? member.substring(0, member.indexOf('(')) : member;
        if (name.equals("<init>") || name.equals(ownerRecord.get().record().simpleName())) return Optional.empty();

        var visited = new HashSet<String>();
        visited.add(ownerRecord.get().recordId());
        // Superclass chain, nearest first.
        var chain = new ArrayList<String>();
        chain.add(ownerRecord.get().recordId());
        for (String current = ownerRecord.get().recordId(); chain.size() < MAX_TYPES; ) {
            var next = supertypes(current, SUPERCLASS, visited);
            if (next.isEmpty()) break;
            current = next.getFirst();
            chain.add(current);
            var found = tryOn(query, current, member, ownerKey);
            work += found.work;
            if (found.result != null) return Optional.of(new Found(found.result.result(), ownerKey, found.result.declaringType(), work));
        }
        // Interfaces of the owner and its superclasses, breadth first.
        var level = new ArrayList<String>();
        for (String id : chain) level.addAll(supertypes(id, INTERFACES, visited));
        while (!level.isEmpty() && visited.size() <= MAX_TYPES) {
            level.sort(Comparator.comparing(this::key, Comparator.nullsLast(Comparator.naturalOrder())));
            for (String id : level) {
                var found = tryOn(query, id, member, ownerKey);
                work += found.work;
                if (found.result != null) return Optional.of(new Found(found.result.result(), ownerKey, found.result.declaringType(), work));
            }
            var next = new ArrayList<String>();
            for (String id : level) next.addAll(supertypes(id, INTERFACES, visited));
            level = next;
        }
        return Optional.empty();
    }

    /**
     * The type {@code typeRecordId} and its supertypes in lookup order: itself, the superclass chain, then the
     * interfaces breadth first, at most {@link #MAX_TYPES}.
     */
    public List<String> lineage(String typeRecordId) {
        var visited = new HashSet<String>();
        visited.add(typeRecordId);
        var out = new ArrayList<String>();
        out.add(typeRecordId);
        for (String current = typeRecordId; out.size() < MAX_TYPES; ) {
            var next = supertypes(current, SUPERCLASS, visited);
            if (next.isEmpty()) break;
            current = next.getFirst();
            out.add(current);
        }
        var level = new ArrayList<String>();
        for (String id : List.copyOf(out)) level.addAll(supertypes(id, INTERFACES, visited));
        while (!level.isEmpty()) {
            level.sort(Comparator.comparing(this::key, Comparator.nullsLast(Comparator.naturalOrder())));
            out.addAll(level);
            var next = new ArrayList<String>();
            for (String id : level) next.addAll(supertypes(id, INTERFACES, visited));
            level = next;
        }
        return out;
    }

    private record Attempt(Found result, int work) {}

    private Attempt tryOn(ExactSymbolQuery query, String typeId, String member, String ownerKey) {
        String declaring = key(typeId);
        if (declaring == null) return new Attempt(null, 0);
        var result = resolver.resolve(with(query, declaring + "#" + member));
        if (result.proof() == ExactSymbolResult.Proof.UNKNOWN_IN_SCOPE || constructors(result)) return new Attempt(null, result.workCharged());
        return new Attempt(new Found(result, ownerKey, declaring, 0), result.workCharged());
    }

    /** A supertype's constructor is not a member of the subtype. */
    private boolean constructors(ExactSymbolResult result) {
        return !result.matches().isEmpty() && result.matches().stream().allMatch(m ->
                symbols.byRecordId(m.recordId()).map(r -> r.record().kind().equals("CONSTRUCTOR")).orElse(false));
    }

    private List<String> supertypes(String typeId, Set<RelationshipType> types, Set<String> visited) {
        var out = new ArrayList<String>();
        for (var n : relations.neighbors(typeId, types, MAX_EDGES).items())
            if (n.outgoing() && visited.size() < MAX_TYPES && visited.add(n.recordId())) out.add(n.recordId());
        return out;
    }

    private String key(String recordId) {
        return symbols.byRecordId(recordId).map(s -> s.record().canonicalKey()).orElse(null);
    }

    private static ExactSymbolQuery with(ExactSymbolQuery q, String symbol) {
        return new ExactSymbolQuery(symbol, q.includeAliases(), q.pageSize(), q.candidateLimit(), q.workLimit(),
                q.sourceSdkVersion(), q.buildId(), q.targetSdkVersion());
    }

    /** Owner and member of {@code Owner#member(...)} or {@code Owner.member(...)}; null when no member is named. */
    public static String[] split(String text) {
        String t = text.strip();
        int paren = t.indexOf('(');
        String head = paren < 0 ? t : t.substring(0, paren);
        int hash = head.lastIndexOf('#');
        int cut = hash >= 0 ? hash : head.lastIndexOf('.');
        if (cut <= 0 || cut == head.length() - 1) return null;
        return new String[] {t.substring(0, cut), t.substring(cut + 1)};
    }
}
