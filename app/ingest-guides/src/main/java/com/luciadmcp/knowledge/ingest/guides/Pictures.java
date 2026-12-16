package com.luciadmcp.knowledge.ingest.guides;

import org.jsoup.select.Evaluator;
import org.jsoup.select.QueryParser;
import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.PictureFiles;
import com.luciadmcp.knowledge.domain.PictureRule;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jsoup.nodes.Element;

/**
 * Story 3.13: the pictures of one guide file, kept by {@link PictureRule}. A picture outside the page content
 * (site logo, navigation) is not stored. Every kept picture becomes a picture block where it appears. Each walk
 * over a section starts with {@link #walk()}, so a section built twice gets its pictures twice.
 */
final class Pictures {
    private static final Evaluator IMG = QueryParser.parse("img");
    static final String LABEL = PictureRule.LABEL;

    private final PictureRule rule;
    private final Set<Element> done;

    Pictures(PictureFiles files, String relativePath) {
        this(new PictureRule(files, relativePath), Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private Pictures(PictureRule rule, Set<Element> done) {
        this.rule = rule;
        this.done = done;
    }

    /** The same files, with no picture taken yet. */
    Pictures walk() { return new Pictures(rule, Collections.newSetFromMap(new IdentityHashMap<>())); }

    PictureRule.Resolved resolve(Element img) { return rule.resolve(img.attr("src"), img.attr("alt")); }

    PictureRule.Resolved resolve(String src, String alt) { return rule.resolve(src, alt); }

    /** The block text for {@code picture}: {@code caption} and its written description, if any. */
    String text(String caption, DocumentationPayload.Picture picture) { return rule.text(caption, picture); }

    /**
     * A picture block for each {@code <img>} in {@code e} (or {@code e} itself) not taken yet, in source order.
     * The block text is {@code caption} when given, else the alt text.
     */
    void emit(Element e, String caption, List<DocumentationPayload.Block> out) {
        for (Element img : e.is(IMG) ? List.of(e) : e.select(IMG)) {
            if (!done.add(img)) continue;
            var picture = resolve(img).picture();
            if (picture.isEmpty()) continue;
            out.add(DocumentationPayload.Block.picture(LABEL, text(caption.isBlank() ? picture.get().alt() : caption, picture.get()), picture.get()));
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

    static Optional<String> path(String directory, String src) { return PictureRule.path(directory, src); }
}
