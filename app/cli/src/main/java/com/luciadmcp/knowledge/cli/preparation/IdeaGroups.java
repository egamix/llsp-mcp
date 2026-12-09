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
 */
public record IdeaGroups(String version, List<Idea> ideas) {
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

    public IdeaGroups {
        if (!VERSION.equals(version)) throw invalid("UNSUPPORTED_IDEA_GROUPS_VERSION");
        ideas = List.copyOf(Objects.requireNonNull(ideas, "ideas"));
        var claims = new HashSet<String>();
        for (var idea : ideas) if (!claims.add(idea.claim())) throw invalid("IDEA_GROUP_CLAIM_TWICE");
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
