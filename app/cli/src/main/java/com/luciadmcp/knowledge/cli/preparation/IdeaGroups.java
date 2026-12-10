package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.domain.PreparationContext;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * The 3.12 group each approved idea was written from: its guide sections and samples, and the records that show its
 * pictures ({@code idea-groups/1}). Grouping is machine-made, so these links carry the grouping reason, not a citation.
 * Compilation links each idea to them with {@code IDEA_MEMBER} and {@code IDEA_PICTURE}.
 *
 * <p>Story 3.14: {@code topics} put approved ideas, or narrower topics, under a broader topic claim, and
 * {@code relations} connect two of them through a relation claim. Topics and relations are claims of the same
 * approved batch, so the 3.9 check grounds their text; this file only says which claims they connect. Files without
 * either keep their bytes and digest.
 */
public record IdeaGroups(String version, List<Idea> ideas,
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY) List<Topic> topics,
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY) List<Relation> relations) {
    public static final String VERSION = "idea-groups/1";
    public static final String FILE = "idea-groups.json";
    private static final int MAX_EVIDENCE = 2048;

    public record Member(String record, String reason) {
        public Member { required(record, reason); }
    }

    public record Picture(String sha256, String record, String reason) {
        public Picture {
            required(record, reason);
            if (sha256 == null || !sha256.matches("[0-9a-f]{64}")) throw invalid("IDEA_GROUP_PICTURE_HASH");
        }
    }

    public record Idea(String claim, String group, List<Member> members, List<Picture> pictures) {
        public Idea {
            required(claim, group);
            members = List.copyOf(Objects.requireNonNull(members, "members"));
            pictures = List.copyOf(Objects.requireNonNull(pictures, "pictures"));
            for (var member : members) evidence(member);
            for (var picture : pictures) evidence(picture);
        }

        /** Link evidence for a member: the group and why the grouping put the member in it. */
        public String evidence(Member member) { return bounded(group + ": " + member.reason()); }

        /** Link evidence for a picture: the group, the picture file and why the grouping put it in the group. */
        public String evidence(Picture picture) { return bounded(group + " picture " + picture.sha256() + ": " + picture.reason()); }
    }

    /** A broader topic claim and the idea or topic claims directly under it. */
    public record Topic(String claim, List<String> children) {
        public Topic {
            required(claim);
            children = List.copyOf(Objects.requireNonNull(children, "children"));
            if (children.isEmpty()) throw invalid("IDEA_TOPIC_EMPTY");
            for (var child : children) required(child);
            if (new HashSet<>(children).size() != children.size() || children.contains(claim)) throw invalid("IDEA_TOPIC_CHILD_TWICE");
        }
    }

    /** How the {@code from} idea or topic relates to the {@code to} one. */
    public enum Kind { REQUIRES, USED_WITH, ALTERNATIVE_TO }

    /** A relation claim that states, with citations, how {@code from} relates to {@code to}. */
    public record Relation(String claim, String from, String to, Kind kind) {
        public Relation {
            required(claim, from, to);
            Objects.requireNonNull(kind, "kind");
            if (from.equals(to) || claim.equals(from) || claim.equals(to)) throw invalid("IDEA_RELATION_TO_ITSELF");
        }

        /** Link evidence: the kind and the claim that states it. */
        public String evidence() { return bounded(kind + ": " + claim); }
    }

    public IdeaGroups(String version, List<Idea> ideas) { this(version, ideas, List.of(), List.of()); }

    public IdeaGroups {
        if (!VERSION.equals(version)) throw invalid("UNSUPPORTED_IDEA_GROUPS_VERSION");
        ideas = List.copyOf(Objects.requireNonNull(ideas, "ideas"));
        topics = topics == null ? List.of() : List.copyOf(topics);
        relations = relations == null ? List.of() : List.copyOf(relations);
        var claims = new HashSet<String>();
        for (var idea : ideas) if (!claims.add(idea.claim())) throw invalid("IDEA_GROUP_CLAIM_TWICE");
        var parents = new java.util.HashMap<String, List<String>>();
        for (var topic : topics) if (parents.put(topic.claim(), topic.children()) != null) throw invalid("IDEA_TOPIC_TWICE");
        for (var topic : topics) if (reaches(parents, topic.children(), topic.claim(), new HashSet<>())) throw invalid("IDEA_TOPIC_CYCLE");
        var stated = new HashSet<String>();
        for (var relation : relations) {
            if (parents.containsKey(relation.claim())) throw invalid("IDEA_RELATION_IS_TOPIC");
            if (!stated.add(relation.claim())) throw invalid("IDEA_RELATION_TWICE");
        }
    }

    private static boolean reaches(java.util.Map<String, List<String>> parents, List<String> from, String target, java.util.Set<String> seen) {
        for (var child : from) {
            if (child.equals(target)) return true;
            if (seen.add(child) && reaches(parents, parents.getOrDefault(child, List.of()), target, seen)) return true;
        }
        return false;
    }

    /** Every claim the topics and relations name, which the approved batch must contain. */
    public java.util.Set<String> namedClaims() {
        var named = new HashSet<String>();
        for (var topic : topics) { named.add(topic.claim()); named.addAll(topic.children()); }
        for (var relation : relations) { named.add(relation.claim()); named.add(relation.from()); named.add(relation.to()); }
        return named;
    }

    public static IdeaGroups read(Path file) throws IOException {
        return ContextSnapshotStore.read(file, IdeaGroups.class, PreparationContext.MAX_BYTES);
    }

    /** Folded into the build identity, so other groups make another build. */
    public String digest() { return ContentHashes.digest(VERSION, List.of(ContentHashes.sourceHash(ContextSnapshotStore.bytes(this)))); }

    private static void required(String... values) {
        for (var value : values) if (value == null || value.isBlank()) throw invalid("IDEA_GROUP_FIELD_MISSING");
    }

    private static String bounded(String evidence) {
        if (evidence.length() > MAX_EVIDENCE) throw invalid("IDEA_GROUP_EVIDENCE_TOO_LONG");
        return evidence;
    }

    private static IllegalArgumentException invalid(String reason) { return new IllegalArgumentException(reason); }
}
