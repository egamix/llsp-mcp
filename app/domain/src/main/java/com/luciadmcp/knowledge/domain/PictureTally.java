package com.luciadmcp.knowledge.domain;

/**
 * Counts the pictures of a source tree as an importer walks it: every {@code <img>} on the pages read, and
 * for those inside the page content, how {@link PictureRule} decided. The rest were outside the content
 * (navigation, buttons, other members' sections). Not thread-safe: an importer that reads pages in parallel keeps
 * one tally per page and {@link #add adds} them up.
 */
public final class PictureTally {
    /** Pictures by outcome; {@code outsideContent} is {@code found} minus those the rule looked at. */
    public record Counts(long found, long kept, long outsideContent, long icons, long unresolved) {}

    private long found, looked, kept, icons, unresolved;

    /** Adds everything {@code other} counted. */
    public void add(PictureTally other) {
        found += other.found; looked += other.looked; kept += other.kept; icons += other.icons; unresolved += other.unresolved;
    }

    /** {@code n} more {@code <img>} elements on a page that is read. */
    public void found(long n) { found += n; }

    /** One picture inside the page content, decided by the rule. */
    public void decided(PictureRule.Verdict verdict) {
        looked++;
        switch (verdict) {
            case KEPT -> kept++;
            case ICON -> icons++;
            case UNRESOLVED -> unresolved++;
        }
    }

    public Counts counts() { return new Counts(found, kept, Math.max(0, found - looked), icons, unresolved); }
}
