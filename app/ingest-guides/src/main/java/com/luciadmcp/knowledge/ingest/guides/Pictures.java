package com.luciadmcp.knowledge.ingest.guides;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jsoup.nodes.Element;

/**
 * Story 3.13: the pictures of one guide file. One general rule decides what is kept: a picture outside the
 * page content (site logo, navigation) is not stored; a file whose larger side is at most
 * {@value #ICON_MAX_SIDE} pixels is an icon and is not stored; a picture whose file cannot be read is
 * unresolved. Every other picture becomes a {@link DocumentationPayload.BlockKind#PICTURE} block where it
 * appears. Each walk over a section starts with {@link #walk()}, so a section built twice gets its pictures twice.
 */
final class Pictures {
    static final int ICON_MAX_SIDE = 64;
    static final String LABEL = "picture";

    enum Verdict { KEPT, ICON, UNRESOLVED }

    record Resolved(Verdict verdict, Optional<DocumentationPayload.Picture> picture) {}

    private final PictureFiles files;
    private final String directory;
    private final Set<Element> done;

    Pictures(PictureFiles files, String relativePath) {
        this(files, relativePath.contains("/") ? relativePath.substring(0, relativePath.lastIndexOf('/')) : "",
                Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private Pictures(PictureFiles files, String directory, Set<Element> done) {
        this.files = files;
        this.directory = directory;
        this.done = done;
    }

    /** The same files, with no picture taken yet. */
    Pictures walk() { return new Pictures(files, directory, Collections.newSetFromMap(new IdentityHashMap<>())); }

    Resolved resolve(Element img) { return resolve(img.attr("src"), img.attr("alt")); }

    /** The picture {@code src} names from this file's folder, with its alt text, by the general rule. */
    Resolved resolve(String src, String alt) {
        var path = path(directory, src);
        if (path.isEmpty()) return new Resolved(Verdict.UNRESOLVED, Optional.empty());
        var file = files.read(path.get());
        if (file.isEmpty()) return new Resolved(Verdict.UNRESOLVED, Optional.empty());
        var f = file.get();
        if (f.width() > 0 && f.height() > 0 && Math.max(f.width(), f.height()) <= ICON_MAX_SIDE)
            return new Resolved(Verdict.ICON, Optional.empty());
        return new Resolved(Verdict.KEPT, Optional.of(new DocumentationPayload.Picture(path.get(), f.sha256(), f.mediaType(),
                f.width(), f.height(), alt.strip())));
    }

    /**
     * A picture block for each {@code <img>} in {@code e} (or {@code e} itself) not taken yet, in source order.
     * The block text is {@code caption} when given, else the alt text.
     */
    void emit(Element e, String caption, List<DocumentationPayload.Block> out) {
        for (Element img : e.is("img") ? List.of(e) : e.select("img")) {
            if (!done.add(img)) continue;
            var picture = resolve(img).picture();
            if (picture.isEmpty()) continue;
            out.add(DocumentationPayload.Block.picture(LABEL, caption.isBlank() ? picture.get().alt() : caption, picture.get()));
        }
    }

    /** Counts every {@code <img>} in {@code all}: those not under {@code content} (when given) are outside the page content. */
    GuideSection.PictureCounts count(List<Element> all, Element content, List<String> warnings, String relativePath) {
        long outside = 0, icons = 0, unresolved = 0;
        for (Element img : all) {
            if (content != null && !within(img, content)) { outside++; continue; }
            switch (resolve(img).verdict()) {
                case ICON -> icons++;
                case UNRESOLVED -> { unresolved++; warnings.add(relativePath + ": picture not found: " + img.attr("src")); }
                case KEPT -> { }
            }
        }
        return new GuideSection.PictureCounts(all.size(), outside, icons, unresolved);
    }

    static boolean within(Element e, Element ancestor) {
        for (Element p = e; p != null; p = p.parent()) if (p == ancestor) return true;
        return false;
    }

    /**
     * The {@code /}-separated path under the root that {@code src} names from {@code directory}, or empty for an
     * absolute or external reference (scheme, {@code //}, leading {@code /}) or one that leaves the root.
     */
    static Optional<String> path(String directory, String src) {
        String s = src == null ? "" : src.strip();
        int cut = s.length();
        for (char c : new char[] {'?', '#'}) { int i = s.indexOf(c); if (i >= 0) cut = Math.min(cut, i); }
        s = s.substring(0, cut);
        if (s.isEmpty() || s.startsWith("/") || s.contains("\\") || s.matches("[A-Za-z][A-Za-z0-9+.-]*:.*")) return Optional.empty();
        try {
            s = decode(s);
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

    /** Percent-decodes a relative reference ({@code %20} to a space); {@code +} stays a plus. */
    private static String decode(String s) {
        return URI.create(s.replace(" ", "%20")).getPath();
    }
}
