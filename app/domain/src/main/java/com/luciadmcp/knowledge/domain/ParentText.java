package com.luciadmcp.knowledge.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Search-only text for a type whose first sentence names its direct supertype (Work Item 5.9, part C). A subclass doc
 * such as "Extension of ALspCreateControllerModel which has a currentLayer property." carries none of the task words
 * its parent carries; the parent's first sentence is added to the type's keyword document and to the passage that holds
 * its description. The text is never part of a response. One level only; the rule uses Java structure, no names.
 */
public final class ParentText {
    private ParentText() {}

    /** A direct supertype: its simple name and the first sentence of its own record, empty when it has none. */
    public record Parent(String simpleName, Optional<String> firstSentence) {
        public Parent { java.util.Objects.requireNonNull(simpleName); java.util.Objects.requireNonNull(firstSentence); }
    }

    /** The direct supertypes of a type record that are SDK records, in edge order; none for any other record. */
    public interface Source {
        List<Parent> parents(KnowledgeRecord record);
        /** No type has parent text. */
        Source NONE = record -> List.of();
    }

    /** Whether the rule applies to the record: an API record of a type (not a member). */
    public static boolean isType(KnowledgeRecord record) {
        return record.recordType() == KnowledgeRecord.RecordType.API
                && record.symbol().map(s -> s.elementKind().equals("TYPE") && s.member().isEmpty()).orElse(false);
    }

    /**
     * The text to add for a type: the first sentence of each direct supertype whose simple name is a whole word of the
     * type's own first sentence (case-sensitive), in the order given, joined by a space. Empty when none qualifies.
     * A supertype without a first sentence is skipped.
     */
    public static Optional<String> of(KnowledgeRecord type, Optional<String> ownSentence, List<Parent> parents) {
        if (!isType(type) || ownSentence.isEmpty()) return Optional.empty();
        var added = new ArrayList<String>();
        for (var parent : parents) {
            if (parent.firstSentence().isEmpty() || !names(ownSentence.get(), parent.simpleName())) continue;
            if (!added.contains(parent.firstSentence().get())) added.add(parent.firstSentence().get());
        }
        return added.isEmpty() ? Optional.empty() : Optional.of(String.join(" ", added));
    }

    /** As {@link #of(KnowledgeRecord, Optional, List)}, reading the own sentence from the record's first section. */
    public static Optional<String> of(KnowledgeRecord type, DocumentationPayload.Section first, Source source) {
        if (!isType(type)) return Optional.empty();
        var own = RecordSummary.of(type, first);
        return own.isEmpty() ? Optional.empty() : of(type, own, source.parents(type));
    }

    /** Whether {@code name} occurs in {@code sentence} as a whole word (not inside a longer identifier). */
    static boolean names(String sentence, String name) {
        if (name.isEmpty()) return false;
        return Pattern.compile("(?<![A-Za-z0-9_$])" + Pattern.quote(name) + "(?![A-Za-z0-9_$])").matcher(sentence).find();
    }

    /**
     * Supertypes read from a documentation source: the targets of its {@link DocumentationSource#directSupertypeIds}
     * that are API type records of the same SDK, not {@code java.*} or {@code javax.*} types, each with the first
     * sentence of its own first section. Sentences are remembered, so a popular parent is read once.
     */
    public static Source from(DocumentationSource documentation) {
        var sentences = new ConcurrentHashMap<String, Optional<String>>();
        return record -> {
            if (!isType(record)) return List.of();
            var parents = new ArrayList<Parent>();
            for (String id : documentation.directSupertypeIds(record.id())) {
                var parent = documentation.knowledgeRecord(id);
                if (parent.isEmpty() || !isType(parent.get()) || !parent.get().sdkVersion().equals(record.sdkVersion())) continue;
                String owner = parent.get().symbol().orElseThrow().owner();
                if (owner.startsWith("java.") || owner.startsWith("javax.")) continue;
                var sentence = sentences.computeIfAbsent(id, key -> {
                    var first = documentation.sections(key, 0, 1);
                    return first.isEmpty() ? Optional.<String>empty() : RecordSummary.of(parent.get(), first.getFirst());
                });
                parents.add(new Parent(owner.substring(owner.lastIndexOf('.') + 1), sentence));
            }
            return parents;
        };
    }
}
