package com.luciadmcp.knowledge.retrieval;

import com.luciadmcp.knowledge.domain.KnowledgeRecord.RecordType;
import com.luciadmcp.knowledge.domain.RelationshipStore.Neighbor;
import com.luciadmcp.knowledge.domain.RelationshipType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

/** Chooses the few linked records returned with a search hit. The rule is the same for every record and topic. */
public final class LinkedRecords {
    private LinkedRecords() { }

    /** Most telling first. Types already visible in a signature (parameter, return, field, throws) are left out. */
    private static final List<RelationshipType> ORDER = List.of(
            RelationshipType.EXPLAINS_API, RelationshipType.DESCRIBES_SAMPLE, RelationshipType.APPLICATION_FILE, RelationshipType.RELATED_EXPLANATION,
            RelationshipType.IDEA_NARROWER, RelationshipType.IDEA_RELATED, RelationshipType.IDEA_MEMBER, RelationshipType.CITES_SAMPLE, RelationshipType.IDEA_PICTURE, RelationshipType.CONSTRUCTS, RelationshipType.CALLS, RelationshipType.USES_TYPE,
            RelationshipType.IMPLEMENTS, RelationshipType.EXTENDS_CLASS, RelationshipType.EXTENDS_INTERFACE,
            RelationshipType.IMPLEMENTED_BY, RelationshipType.DIRECT_SUBCLASS, RelationshipType.SPECIFIED_BY,
            RelationshipType.OVERRIDES, RelationshipType.SEE_ALSO, RelationshipType.WORKFLOW_REQUIRES);
    public static final Set<RelationshipType> TYPES = Set.copyOf(ORDER);
    private static final List<RecordType> KINDS = List.of(RecordType.EXPLANATION, RecordType.GUIDE, RecordType.EXAMPLE,
            RecordType.API, RecordType.RECIPE, RecordType.PRACTICE, RecordType.NARRATIVE);

    /**
     * One entry per record with its most telling edge, taking one record of each kind in turn so one kind cannot
     * crowd out the others. Within a kind, records from different files come first; record ID breaks ties.
     */
    public static List<Neighbor> ranked(List<Neighbor> neighbors) {
        var best = new LinkedHashMap<String, Neighbor>();
        for (var neighbor : neighbors)
            // A sample card's own files are listed in its application outline; only the card of a file is linked.
            if (TYPES.contains(neighbor.type()) && !(neighbor.type() == RelationshipType.APPLICATION_FILE && neighbor.outgoing())) best.merge(neighbor.recordId(), neighbor, (a, b) -> edge(a) <= edge(b) ? a : b);
        var queues = new ArrayList<ArrayDeque<Neighbor>>();
        for (var kind : KINDS) {
            var sorted = best.values().stream().filter(n -> n.recordType() == kind)
                    .sorted(Comparator.comparingInt(LinkedRecords::edge).thenComparing(Neighbor::recordId)).toList();
            var paths = new HashSet<String>();
            var first = new ArrayDeque<Neighbor>();
            var repeated = new ArrayList<Neighbor>();
            for (var neighbor : sorted) if (paths.add(neighbor.path())) first.add(neighbor); else repeated.add(neighbor);
            first.addAll(repeated);
            queues.add(first);
        }
        var ranked = new ArrayList<Neighbor>(best.size());
        while (ranked.size() < best.size())
            for (var queue : queues) if (!queue.isEmpty()) ranked.add(queue.remove());
        return ranked;
    }

    private static int edge(Neighbor neighbor) { return ORDER.indexOf(neighbor.type()) * 2 + (neighbor.outgoing() ? 0 : 1); }
}
