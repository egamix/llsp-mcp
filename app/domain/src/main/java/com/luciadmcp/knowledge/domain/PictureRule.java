package com.luciadmcp.knowledge.domain;

import java.net.URI;
import java.util.ArrayDeque;
import java.util.Optional;

/**
 * The one rule for pictures in every source (guide articles, sample cards, converted decks, Javadoc): a
 * picture whose file cannot be read is unresolved; a file whose larger side is at most {@value #ICON_MAX_SIDE}
 * pixels is an icon; every other picture is kept as a {@link DocumentationPayload.BlockKind#PICTURE} block.
 * Pictures outside the page content (logos, navigation, buttons) are left out by each importer before this rule.
 */
public final class PictureRule {
    public static final int ICON_MAX_SIDE = 64;
    public static final String LABEL = "picture";

    public enum Verdict { KEPT, ICON, UNRESOLVED }

    public record Resolved(Verdict verdict, Optional<DocumentationPayload.Picture> picture) {}

    private final PictureFiles files;
    private final String directory;

    /** Pictures referenced from the page at {@code relativePath} ({@code /}-separated, under the root). */
    public PictureRule(PictureFiles files, String relativePath) {
        this.files = files;
        this.directory = relativePath.contains("/") ? relativePath.substring(0, relativePath.lastIndexOf('/')) : "";
    }

    /** The picture {@code src} names from the page's folder, with its alt text. */
    public Resolved resolve(String src, String alt) {
        var path = path(directory, src);
        if (path.isEmpty()) return new Resolved(Verdict.UNRESOLVED, Optional.empty());
        var file = files.read(path.get());
        if (file.isEmpty()) return new Resolved(Verdict.UNRESOLVED, Optional.empty());
        var f = file.get();
        if (f.width() > 0 && f.height() > 0 && Math.max(f.width(), f.height()) <= ICON_MAX_SIDE)
            return new Resolved(Verdict.ICON, Optional.empty());
        return new Resolved(Verdict.KEPT, Optional.of(new DocumentationPayload.Picture(path.get(), f.sha256(), f.mediaType(),
                f.width(), f.height(), alt == null ? "" : alt.strip())));
    }

    /**
     * The block text for {@code picture}: {@code caption}, followed by the picture's written description on a new
     * line when there is one.
     */
    public String text(String caption, DocumentationPayload.Picture picture) {
        String c = caption == null ? "" : caption.strip();
        return files.description(picture.sha256()).map(d -> c.isEmpty() ? d : c + "\n" + d).orElse(c);
    }

    /**
     * The {@code /}-separated path under the root that {@code src} names from {@code directory}, or empty for an
     * absolute or external reference (scheme, {@code //}, leading {@code /}) or one that leaves the root.
     */
    public static Optional<String> path(String directory, String src) {
        String s = src == null ? "" : src.strip();
        int cut = s.length();
        for (char c : new char[] {'?', '#'}) { int i = s.indexOf(c); if (i >= 0) cut = Math.min(cut, i); }
        s = s.substring(0, cut);
        if (s.isEmpty() || s.startsWith("/") || s.contains("\\") || s.matches("[A-Za-z][A-Za-z0-9+.-]*:.*")) return Optional.empty();
        try {
            s = URI.create(s.replace(" ", "%20")).getPath();
        } catch (IllegalArgumentException e) { return Optional.empty(); }
        if (s == null || s.contains("\\")) return Optional.empty();
        var parts = new ArrayDeque<String>();
        for (String part : ((directory.isEmpty() ? "" : directory + "/") + s).split("/")) {
            if (part.isEmpty() || part.equals(".")) continue;
            if (part.equals("..")) { if (parts.isEmpty()) return Optional.empty(); parts.removeLast(); continue; }
            parts.addLast(part);
        }
        return parts.isEmpty() ? Optional.empty() : Optional.of(String.join("/", parts));
    }
}
