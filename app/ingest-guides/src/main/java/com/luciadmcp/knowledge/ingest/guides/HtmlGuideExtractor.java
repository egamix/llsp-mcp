package com.luciadmcp.knowledge.ingest.guides;

import org.jsoup.select.Evaluator;
import org.jsoup.select.QueryParser;
import com.luciadmcp.knowledge.domain.PictureFiles;
import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.domain.DocumentationPayload;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * Story 3.5: one SDK guide article (Asciidoctor HTML under {@code docs/articles}) to {@code GUIDE} records.
 * The preamble (content before the first {@code sect1}) is one record titled by the {@code <h1>}; each
 * {@code sect1} is one record whose anchor is its {@code <h2>} id. A {@code sect1} over the payload limits is
 * split at its {@code sect2} headings. Site navigation, scripts, the table of contents, the footer and hidden
 * alerts are dropped. Pages without the Asciidoctor structure are split at their top-level {@code <h2>}s.
 */
public final class HtmlGuideExtractor {
    private static final Evaluator IMG = QueryParser.parse("img");
    private static final Evaluator CHROME = QueryParser.parse("script,style,noscript,nav,footer,link,meta,#toc,.toc,#toctitle,.subcategories,.breadcrumb,.alert.hidden,[hidden],a.anchor");
    private static final Evaluator MAIN = QueryParser.parse("[role=main]");
    private static final Evaluator SECT2 = QueryParser.parse("> .sectionbody > .sect2, > .sect2");
    private static final Evaluator HEADER_H1 = QueryParser.parse("#header h1");
    private static final Evaluator H1 = QueryParser.parse("h1");
    private static final Evaluator CHILD_SECT1 = QueryParser.parse("> .sect1");
    private static final Evaluator CHILD_H2 = QueryParser.parse("> h2");
    private static final Evaluator CHILD_H3 = QueryParser.parse("> h3");
    private static final Evaluator LINK = QueryParser.parse("a[href]");
    private static final Evaluator CHILD_LIST = QueryParser.parse("> ul, > ol");
    private static final Evaluator TABLE = QueryParser.parse("table");
    private static final Evaluator DL = QueryParser.parse("dl");
    private static final Evaluator CHILD_TITLE = QueryParser.parse("> .title");
    private static final Evaluator CHILD_P = QueryParser.parse("> p");
    private static final Evaluator PRE = QueryParser.parse("pre");
    private static final Evaluator LANG_CODE = QueryParser.parse("code[data-lang]");
    private static final Evaluator CONTENT_CELL = QueryParser.parse("td.content");
    private static final Evaluator CHILD_LI = QueryParser.parse("> li");
    private static final Evaluator CHILD_SUBLIST = QueryParser.parse("> ul, > ol, > div > ul, > div > ol");
    private static final Evaluator CHILD_CAPTION = QueryParser.parse("> caption");
    private static final Evaluator CHILD_ROW = QueryParser.parse("> thead > tr, > tbody > tr, > tfoot > tr, > tr");
    private static final Evaluator CHILD_CELL = QueryParser.parse("> th, > td");
    private static final String TITLE_SEPARATOR = " > ";

    /** One unit of the article: a heading (null for the preamble) and the elements under it. */
    private record Unit(Element heading, List<Element> contents, Element sect1) {}

    public GuideSection.Result extract(String sdk, String relativePath, String html, byte[] bytes) {
        return extract(sdk, relativePath, html, bytes, PictureFiles.NONE);
    }

    /** Story 3.13: as {@link #extract(String, String, String, byte[])}, keeping the pictures {@code files} can read. */
    public GuideSection.Result extract(String sdk, String relativePath, String html, byte[] bytes, PictureFiles files) {
        Document doc = Jsoup.parse(html);
        List<Element> images = List.copyOf(doc.select(IMG));
        var pictures = files == PictureFiles.NONE ? null : new Pictures(files, relativePath);
        doc.select(CHROME).remove();
        String title = title(doc, relativePath);
        Element root = Optional.ofNullable(doc.getElementById("content")).or(() -> Optional.ofNullable(doc.selectFirst(MAIN)))
                .orElse(doc.body());
        String sourceHash = ContentHashes.sourceHash(bytes);
        var sections = new ArrayList<GuideSection>();
        var failures = new ArrayList<String>();
        var warnings = new ArrayList<String>();
        var keys = new HashMap<String, Integer>();
        var pictureCounts = pictures == null ? GuideSection.PictureCounts.NONE : pictures.count(images, root, warnings, relativePath);
        var units = units(root);
        for (Unit unit : units) {
            if (unit.heading() == null) {
                var blocks = blocks(unit.contents(), pictures);
                if (blocks.isEmpty()) continue;
                emit(sdk, relativePath, "", title, Optional.empty(), title, blocks, unit.contents(), sourceHash, sections, failures);
                continue;
            }
            String heading = unit.heading().text().strip();
            String key = key(unit.heading(), heading, keys);
            Optional<String> anchor = id(unit.heading());
            var blocks = blocks(unit.contents(), pictures);
            if (blocks.isEmpty()) { warnings.add(relativePath + ": section '" + heading + "' has no content"); continue; }
            String sectionTitle = title + TITLE_SEPARATOR + heading;
            try {
                sections.add(build(sdk, relativePath, key, sectionTitle, anchor, heading, blocks, unit.contents(), sourceHash));
            } catch (IllegalArgumentException tooLarge) {
                if (unit.sect1() == null || unit.sect1().select(SECT2).isEmpty()) {
                    failures.add(relativePath + ": section '" + heading + "' not stored: " + tooLarge.getMessage());
                    continue;
                }
                // Oversized sect1: its introduction and each sect2 become their own records.
                for (Unit part : split(unit)) {
                    var partBlocks = blocks(part.contents(), pictures);
                    if (partBlocks.isEmpty()) continue;
                    if (part.heading() == unit.heading()) {
                        emit(sdk, relativePath, key, sectionTitle, anchor, heading, partBlocks, part.contents(), sourceHash, sections, failures);
                    } else {
                        String sub = part.heading().text().strip();
                        emit(sdk, relativePath, key(part.heading(), heading + TITLE_SEPARATOR + sub, keys), sectionTitle + TITLE_SEPARATOR + sub,
                                id(part.heading()), sub, partBlocks, part.contents(), sourceHash, sections, failures);
                    }
                }
            }
        }
        if (sections.isEmpty() && failures.isEmpty()) warnings.add(relativePath + ": no guide content found");
        return new GuideSection.Result(sections, failures, warnings, pictureCounts);
    }

    private static void emit(String sdk, String path, String key, String title, Optional<String> anchor, String heading,
            List<DocumentationPayload.Block> blocks, List<Element> contents, String sourceHash, List<GuideSection> out, List<String> failures) {
        try {
            out.add(build(sdk, path, key, title, anchor, heading, blocks, contents, sourceHash));
        } catch (IllegalArgumentException e) {
            failures.add(path + ": section '" + heading + "' not stored: " + e.getMessage());
        }
    }

    private static GuideSection build(String sdk, String path, String key, String title, Optional<String> anchor, String heading,
            List<DocumentationPayload.Block> blocks, List<Element> contents, String sourceHash) {
        return GuideSection.of(sdk, path, key, title, anchor, heading, Optional.empty(), sourceHash, blocks, mentions(contents));
    }

    static String title(Document doc, String relativePath) {
        Element h1 = Optional.ofNullable(doc.selectFirst(HEADER_H1)).orElse(doc.selectFirst(H1));
        if (h1 != null && !h1.text().isBlank()) return h1.text().strip();
        if (!doc.title().isBlank()) return doc.title().strip();
        String name = relativePath.substring(relativePath.lastIndexOf('/') + 1);
        return name.contains(".") ? name.substring(0, name.lastIndexOf('.')) : name;
    }

    private static Optional<String> id(Element heading) {
        String id = heading.id().strip();
        return id.isEmpty() ? Optional.empty() : Optional.of(id);
    }

    /** The heading id, or the heading text when it has none; repeated keys get {@code #2}, {@code #3}. */
    private static String key(Element heading, String fallback, Map<String, Integer> seen) {
        String base = heading.id().isBlank() ? "heading:" + fallback : heading.id().strip();
        int n = seen.merge(base, 1, Integer::sum);
        return n == 1 ? base : base + "#" + n;
    }

    private static List<Unit> units(Element root) {
        var units = new ArrayList<Unit>();
        var preamble = new ArrayList<Element>();
        units.add(new Unit(null, preamble, null));
        boolean asciidoc = !root.select(CHILD_SECT1).isEmpty();
        List<Element> current = preamble;
        for (Element child : root.children()) {
            if (asciidoc && child.hasClass("sect1")) {
                Element h2 = child.selectFirst(CHILD_H2);
                var contents = new ArrayList<Element>();
                for (Element c : child.children()) if (c != h2) contents.add(c);
                if (h2 == null) { current.addAll(contents); continue; }
                units.add(new Unit(h2, contents, child));
                current = contents;
            } else if (!asciidoc && child.tagName().equals("h2")) {
                var contents = new ArrayList<Element>();
                units.add(new Unit(child, contents, null));
                current = contents;
            } else if (!child.tagName().equals("h1")) {
                current.add(child);
            }
        }
        return units;
    }

    /** The introduction of an oversized sect1 (under its own heading), then one unit per sect2. */
    private static List<Unit> split(Unit unit) {
        var parts = new ArrayList<Unit>();
        var intro = new ArrayList<Element>();
        parts.add(new Unit(unit.heading(), intro, null));
        List<Element> current = intro;
        var flat = new ArrayList<Element>();
        for (Element c : unit.contents()) {
            if (c.hasClass("sectionbody")) flat.addAll(c.children()); else flat.add(c);
        }
        for (Element c : flat) {
            if (c.hasClass("sect2")) {
                Element h3 = c.selectFirst(CHILD_H3);
                var contents = new ArrayList<Element>();
                for (Element g : c.children()) if (g != h3) contents.add(g);
                if (h3 == null) { current.addAll(contents); continue; }
                parts.add(new Unit(h3, contents, null));
                current = contents;
            } else {
                current.add(c);
            }
        }
        return parts;
    }

    /** Names and Javadoc links in the elements; link text is not searched again for names. */
    private static List<NameMention> mentions(List<Element> contents) {
        var out = new ArrayList<NameMention>();
        for (Element e : contents) {
            Element copy = e.clone();
            for (Element a : copy.select(LINK)) {
                var link = NameMention.javadocLink(a.text(), a.attr("href"));
                if (link == null) continue;
                out.add(link);
                a.remove();
            }
            out.addAll(NameMention.names(copy.text()));
        }
        return NameMention.distinct(out);
    }

    /** Blocks without pictures. */
    static List<DocumentationPayload.Block> blocks(List<Element> contents) { return blocks(contents, null); }

    /** Blocks with the pictures {@code pictures} keeps, each where it appears; none when {@code pictures} is null. */
    static List<DocumentationPayload.Block> blocks(List<Element> contents, Pictures pictures) {
        var out = new ArrayList<DocumentationPayload.Block>();
        Pictures pics = pictures == null ? null : pictures.walk();
        for (Element e : contents) block(e, out, 0, pics);
        return out;
    }

    /** One element's blocks, then its pictures not yet placed by a nested element (inline pictures follow their text). */
    private static void block(Element e, List<DocumentationPayload.Block> out, int depth, Pictures pics) {
        dispatch(e, out, depth, pics);
        if (pics != null) pics.emit(e, "", out);
    }

    private static void dispatch(Element e, List<DocumentationPayload.Block> out, int depth, Pictures pics) {
        if (depth > 64) { text(e, out); return; }
        String tag = e.tagName();
        if (e.hasClass("paragraph")) { paragraphs(e, out); return; }
        if (e.hasClass("ulist") || e.hasClass("olist") || e.hasClass("colist")) {
            caption(e, out);
            Element list = e.selectFirst(CHILD_LIST);
            if (list != null) list(list, out, depth, pics); else if (e.selectFirst(TABLE) != null) table(e.selectFirst(TABLE), out); else text(e, out);
            return;
        }
        if (e.hasClass("dlist") || tag.equals("dl")) { caption(e, out); definitions(tag.equals("dl") ? e : e.selectFirst(DL), e, out, depth, pics); return; }
        if (e.hasClass("listingblock") || e.hasClass("literalblock") || tag.equals("pre")) { listing(e, out); return; }
        if (e.className().startsWith("admonitionblock")) { admonition(e, out, depth, pics); return; }
        if (e.hasClass("tableblock") && tag.equals("table") || tag.equals("table")) { table(e, out); return; }
        if (e.hasClass("imageblock")) {
            int before = out.size();
            Element title = e.selectFirst(CHILD_TITLE);
            if (pics != null) pics.emit(e, title == null ? "" : title.text().strip(), out);
            if (out.size() == before) caption(e, out); // no stored picture: keep the caption text as before
            return;
        }
        if (tag.matches("h[1-6]")) { if (!e.text().isBlank()) out.add(GuideSection.paragraph("heading", e.text().strip())); return; }
        if (tag.equals("ul") || tag.equals("ol")) { list(e, out, depth, pics); return; }
        if (tag.equals("p")) { if (!e.text().isBlank()) out.add(GuideSection.paragraph("text", e.text().strip())); return; }
        if (e.hasClass("title") && tag.equals("div")) { if (!e.text().isBlank()) out.add(GuideSection.paragraph("caption", e.text().strip())); return; }
        if (e.children().isEmpty()) { text(e, out); return; }
        // Containers (sectionbody, sect2-5, openblock, exampleblock, quoteblock, sidebarblock, wrappers): their
        // children in order, plus any loose text directly inside them.
        if (!e.ownText().isBlank()) out.add(GuideSection.paragraph("text", e.ownText().strip()));
        for (Element child : e.children()) block(child, out, depth + 1, pics);
    }

    private static void text(Element e, List<DocumentationPayload.Block> out) {
        if (!e.text().isBlank()) out.add(GuideSection.paragraph("text", e.text().strip()));
    }

    private static void paragraphs(Element e, List<DocumentationPayload.Block> out) {
        caption(e, out);
        var ps = e.select(CHILD_P);
        if (ps.isEmpty()) { text(e, out); return; }
        for (Element p : ps) if (!p.text().isBlank()) out.add(GuideSection.paragraph("text", p.text().strip()));
    }

    private static void caption(Element e, List<DocumentationPayload.Block> out) {
        Element title = e.selectFirst(CHILD_TITLE);
        if (title != null && !title.text().isBlank()) out.add(GuideSection.paragraph("caption", title.text().strip()));
    }

    private static void listing(Element e, List<DocumentationPayload.Block> out) {
        caption(e, out);
        Element pre = e.tagName().equals("pre") ? e : e.selectFirst(PRE);
        if (pre == null) return; // a title-only listing wrapper: the caption is all there is
        String text = pre.wholeText().replace("\r\n", "\n").stripTrailing();
        while (text.startsWith("\n")) text = text.substring(1);
        if (text.isBlank()) return;
        Element code = pre.selectFirst(LANG_CODE);
        String lang = code != null ? code.attr("data-lang").strip().toLowerCase(Locale.ROOT) : "";
        out.add(GuideSection.code(lang.isEmpty() ? "code" : "code " + lang, text));
    }

    /** Block content that keeps its own block when it sits inside a note. */
    private static final String NOTE_SELECTOR = ".listingblock, .literalblock, pre, table, .admonitionblock";
    private static final Evaluator NOTE_BLOCKS = QueryParser.parse(NOTE_SELECTOR);
    /** Block content that keeps its own block when it sits inside a list item or definition. */
    private static final Evaluator ITEM_BLOCKS = QueryParser.parse(NOTE_SELECTOR + ", .dlist, dl, ul, ol");

    private static void admonition(Element e, List<DocumentationPayload.Block> out, int depth, Pictures pics) {
        String kind = "note";
        for (String c : e.classNames()) if (!c.equals("admonitionblock")) { kind = c.toLowerCase(Locale.ROOT); break; }
        Element content = Optional.ofNullable(e.selectFirst(CONTENT_CELL)).orElse(e);
        String text = prose(content, NOTE_BLOCKS);
        if (!text.isEmpty()) out.add(GuideSection.note(kind, text));
        nested(content, NOTE_BLOCKS, Set.of(), null, out, 0, depth, pics);
    }

    /**
     * A list in source order: each item keeps its own prose and its structural sub-lists as children. Code,
     * tables, notes and deeper lists inside an item become their own blocks right after the list part that
     * ends with that item, so a numbered step's code listing stays a code block.
     */
    private static void list(Element list, List<DocumentationPayload.Block> out, int depth, Pictures pics) {
        boolean ordered = list.tagName().equals("ol");
        var items = new ArrayList<DocumentationPayload.ListItem>();
        for (Element li : list.select(CHILD_LI)) {
            var pending = new ArrayList<DocumentationPayload.Block>();
            items.add(item(li, 0, pending, depth, pics));
            if (!pending.isEmpty()) {
                out.add(GuideSection.list(items, ordered));
                items = new ArrayList<>();
                out.addAll(pending);
            }
        }
        if (!items.isEmpty()) out.add(GuideSection.list(items, ordered));
    }

    private static DocumentationPayload.ListItem item(Element li, int level, List<DocumentationPayload.Block> pending, int depth, Pictures pics) {
        Set<Element> structural = Collections.newSetFromMap(new IdentityHashMap<>());
        structural.addAll(li.select(CHILD_SUBLIST));
        var children = new ArrayList<DocumentationPayload.ListItem>();
        nested(li, ITEM_BLOCKS, structural, children, pending, level, depth, pics);
        return new DocumentationPayload.ListItem(prose(li, ITEM_BLOCKS), children);
    }

    /**
     * Walks {@code node}'s descendants in source order: structural sub-lists become child items, the outermost
     * elements matching {@code blocks} go through {@link #block}; the rest is prose, taken by {@link #prose}.
     */
    private static void nested(Element node, Evaluator blocks, Set<Element> structural, List<DocumentationPayload.ListItem> children,
            List<DocumentationPayload.Block> out, int level, int depth, Pictures pics) {
        for (Element c : node.children()) {
            if (structural.contains(c)) {
                if (level < 30) for (Element li : c.select(CHILD_LI)) children.add(item(li, level + 1, out, depth, pics));
            } else if (c.is(blocks)) {
                block(c, out, depth + 1, pics);
            } else {
                nested(c, blocks, structural, children, out, level, depth, pics);
            }
        }
    }

    /** Text of {@code e} without the block content that is emitted on its own. */
    private static String prose(Element e, Evaluator blocks) {
        Element copy = e.clone();
        copy.select(blocks).remove();
        return copy.text().strip();
    }

    private static void definitions(Element dl, Element wrapper, List<DocumentationPayload.Block> out, int depth, Pictures pics) {
        if (dl == null) { text(wrapper, out); return; }
        var items = new ArrayList<DocumentationPayload.ListItem>();
        var pending = new ArrayList<DocumentationPayload.Block>();
        String term = null;
        for (Element c : dl.children()) {
            if (c.tagName().equals("dt")) {
                if (term != null) items.add(new DocumentationPayload.ListItem(term, List.of()));
                term = c.text().strip();
            } else if (c.tagName().equals("dd")) {
                String d = prose(c, ITEM_BLOCKS);
                items.add(new DocumentationPayload.ListItem(term == null ? d : d.isEmpty() ? term : term + ": " + d, List.of()));
                term = null;
                nested(c, ITEM_BLOCKS, Set.of(), null, pending, 0, depth, pics);
                if (!pending.isEmpty()) {
                    out.add(GuideSection.list(items, false));
                    items = new ArrayList<>();
                    out.addAll(pending);
                    pending.clear();
                }
            }
        }
        if (term != null) items.add(new DocumentationPayload.ListItem(term, List.of()));
        if (!items.isEmpty()) out.add(GuideSection.list(items, false));
    }

    private static void table(Element table, List<DocumentationPayload.Block> out) {
        Element caption = table.selectFirst(CHILD_CAPTION);
        if (caption != null && !caption.text().isBlank()) out.add(GuideSection.paragraph("caption", caption.text().strip()));
        var headers = new ArrayList<String>();
        var rows = new ArrayList<List<String>>();
        for (Element tr : table.select(CHILD_ROW)) {
            var cells = new ArrayList<String>();
            for (Element cell : tr.select(CHILD_CELL)) cells.add(cell.text().strip());
            if (cells.isEmpty()) continue;
            if (tr.parent() != null && tr.parent().tagName().equals("thead") && headers.isEmpty()) headers.addAll(cells);
            else rows.add(cells);
        }
        if (headers.isEmpty() && rows.isEmpty()) return;
        out.add(GuideSection.table(headers, rows));
    }
}
