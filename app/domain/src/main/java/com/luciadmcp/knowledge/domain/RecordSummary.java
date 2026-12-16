package com.luciadmcp.knowledge.domain;

import java.text.BreakIterator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One sentence that says what a record is, taken from the record's own first section by fixed rules (Work Item 5.9,
 * part A). Nothing is written by a model; the text is a normalised piece of the stored text.
 */
public final class RecordSummary {
    private RecordSummary() {}

    /** Longest summary in {@link String#length()} units, including the closing ellipsis of a cut sentence. */
    public static final int MAX_LENGTH = 240;
    private static final Pattern TAG = Pattern.compile("</?([A-Za-z][A-Za-z0-9]*)(\\s[^>]*)?/?>");
    private static final Pattern INLINE = Pattern.compile("\\{@(linkplain|link|code|literal)\\s+([^}]*)\\}");
    private static final Pattern ENTITY = Pattern.compile("&(lt|gt|amp|quot|nbsp|#39|apos);");
    private static final java.util.Set<String> BLOCK_TAGS = java.util.Set.of("p", "br", "div", "li", "ul", "ol", "dl", "dt", "dd", "tr", "td", "th",
            "table", "pre", "blockquote", "h1", "h2", "h3", "h4", "h5", "h6");
    private static final List<String> ABBREVIATIONS = List.of("e.g.", "i.e.", "etc.", "vs.", "fig.");
    private static final char LT = '', GT = '';

    /**
     * The summary of a record from its first section; empty when the section holds no usable text (the hit then keeps
     * its snippet).
     */
    public static Optional<String> of(KnowledgeRecord record, DocumentationPayload.Section first) {
        String text = switch (record.recordType()) {
            case API -> or(description(record, first), () -> block(first, "signature"));
            case GUIDE -> guide(first);
            case EXAMPLE -> example(record, first);
            case EXPLANATION -> block(first, "explanation");
            default -> firstParagraph(first);
        };
        if (text == null) return Optional.empty();
        return usable(sentence(text), record);
    }

    private static String example(KnowledgeRecord record, DocumentationPayload.Section first) {
        boolean java = record.locator().relativePath().endsWith(".java");
        if (java) {
            String summary = block(first, "summary");
            if (summary != null && sentence(summary) != null) return summary;
            String source = block(first, "source");
            return source == null ? null : firstCodeLine(source);
        }
        String comment = leadingComment(block(first, "source"));
        return comment != null ? comment : block(first, "summary");
    }

    /** The first line of code that is not blank and not a comment. */
    static String firstCodeLine(String source) {
        boolean inBlock = false;
        for (String line : source.split("\r?\n")) {
            String s = line.strip();
            if (inBlock) { if (s.contains("*/")) inBlock = false; continue; }
            if (s.isEmpty() || s.startsWith("//") || s.startsWith("*")) continue;
            if (s.startsWith("/*")) { if (!s.contains("*/")) inBlock = true; continue; }
            return s;
        }
        return null;
    }

    /** The leading comment lines ({@code #} or {@code //}) of a configuration file, unless they are a license. */
    static String leadingComment(String source) {
        if (source == null) return null;
        var lines = new java.util.ArrayList<String>();
        for (String line : source.split("\r?\n")) {
            String s = line.strip();
            if (s.isEmpty() && lines.isEmpty()) continue;
            if (s.startsWith("#") || s.startsWith("//")) { lines.add(s.replaceFirst("^(#+|//+)\\s*", "")); continue; }
            break;
        }
        String text = String.join(" ", lines).strip();
        if (text.isEmpty()) return null;
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("copyright") || lower.contains("license") || lower.contains("licence") || lower.contains("all rights reserved")) return null;
        return text;
    }

    private static String guide(DocumentationPayload.Section first) {
        for (var b : first.blocks()) {
            if (b.kind() == DocumentationPayload.BlockKind.LIST && !b.items().isEmpty() && !b.items().getFirst().text().isBlank()) return b.items().getFirst().text();
            if (b.label().equals("text") && !b.text().isBlank()) return b.text();
        }
        return null;
    }

    private static String firstParagraph(DocumentationPayload.Section first) {
        for (var b : first.blocks()) if (b.kind() == DocumentationPayload.BlockKind.PARAGRAPH && !b.text().isBlank()) return b.text();
        return null;
    }

    /**
     * The first description block of an API record that is not Javadoc's "Description copied from interface: X" note.
     * The note is found by its link, not its words: its only link goes to the same member (the same anchor) on another
     * page; the copied text follows it.
     */
    private static String description(KnowledgeRecord record, DocumentationPayload.Section first) {
        var own = record.locator().anchor();
        for (var b : first.blocks()) {
            if (!b.label().equals("description") || b.text().isBlank()) continue;
            if (own.isPresent() && copiedFromNote(b, own.get(), record.locator().relativePath())) continue;
            return b.text();
        }
        return null;
    }

    static boolean copiedFromNote(DocumentationPayload.Block block, String ownAnchor, String ownPath) {
        if (block.links().size() != 1) return false;
        var link = block.links().getFirst();
        String target = link.originalTarget();
        int hash = target.indexOf('#');
        String anchor = link.locator().anchor().orElse(hash < 0 ? null : target.substring(hash + 1));
        String path = link.locator().relativePath().isEmpty() ? (hash < 0 ? target : target.substring(0, hash)) : link.locator().relativePath();
        return ownAnchor.equals(anchor) && !path.isEmpty() && !path.equals(ownPath);
    }

    private static String block(DocumentationPayload.Section section, String label) {
        for (var b : section.blocks()) if (b.label().equals(label) && !b.text().isBlank()) return b.text();
        return null;
    }

    private static String or(String first, java.util.function.Supplier<String> second) { return first != null && sentence(first) != null ? first : second.get(); }

    private static Optional<String> usable(String sentence, KnowledgeRecord record) {
        if (sentence == null || sentence.length() < 3 || sentence.chars().noneMatch(Character::isLetter)) return Optional.empty();
        String path = record.locator().relativePath();
        String file = path.substring(path.lastIndexOf('/') + 1);
        if (sentence.equals(path) || sentence.equals(file) || record.symbol().map(s -> sentence.equals(s.serialize())).orElse(false)) return Optional.empty();
        return Optional.of(sentence);
    }

    /**
     * The normalised text of a stored text: HTML tags removed, {@code {@link X}}, {@code {@linkplain X label}},
     * {@code {@code X}} and {@code {@literal X}} replaced by their label or {@code X}, comment markers at the start of
     * a line removed and whitespace collapsed. Also used to check that a summary is a piece of the stored text.
     */
    public static String normalise(String text) {
        if (text == null) return "";
        var lines = new StringBuilder();
        for (String line : text.split("\r?\n", -1)) {
            String s = line.strip();
            s = s.replaceFirst("^(/\\*+|\\*+/|\\*+(?!\\*)|//+|#+)\\s?", "").replaceFirst("\\s*\\*+/$", "");
            lines.append(s).append(' ');
        }
        String s = inline(lines.toString());
        var out = new StringBuilder();
        Matcher m = TAG.matcher(s);
        int at = 0;
        while (m.find()) {
            out.append(s, at, m.start()).append(BLOCK_TAGS.contains(m.group(1).toLowerCase(Locale.ROOT)) ? " " : "");
            at = m.end();
        }
        out.append(s.substring(at));
        s = ENTITY.matcher(out).replaceAll(r -> switch (r.group(1)) {
            case "lt" -> String.valueOf(LT);
            case "gt" -> String.valueOf(GT);
            case "amp" -> "&";
            case "quot" -> "\"";
            case "nbsp" -> " ";
            default -> "'";
        });
        return s.replace(LT, '<').replace(GT, '>').replaceAll("\\s+", " ").strip();
    }

    private static String inline(String s) {
        Matcher m = INLINE.matcher(s);
        var out = new StringBuilder();
        int at = 0;
        while (m.find()) {
            out.append(s, at, m.start());
            String kind = m.group(1), body = m.group(2).strip();
            if (kind.startsWith("link")) body = label(body);
            out.append(body.replace('<', LT).replace('>', GT));
            at = m.end();
        }
        return out.append(s.substring(at)).toString();
    }

    /** The label of a link body {@code target label}, or the target; whitespace inside parentheses belongs to the target. */
    private static String label(String body) {
        int depth = 0;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') depth--;
            else if (depth == 0 && Character.isWhitespace(c)) return body.substring(i).strip();
        }
        return body;
    }

    /** The first sentence of the normalised text, cut to {@link #MAX_LENGTH}; null when there is none. */
    static String sentence(String raw) {
        String text = normalise(raw);
        if (text.isEmpty()) return null;
        var it = BreakIterator.getSentenceInstance(Locale.ENGLISH);
        it.setText(text);
        int end = it.next();
        while (end != BreakIterator.DONE && end < text.length() && abbreviation(text.substring(0, end).stripTrailing())) end = it.next();
        String first = (end == BreakIterator.DONE ? text : text.substring(0, end)).strip();
        if (first.length() <= MAX_LENGTH) return first;
        int limit = MAX_LENGTH - 1;
        if (Character.isHighSurrogate(first.charAt(limit - 1))) limit--;
        String cut = first.substring(0, limit);
        int space = cut.lastIndexOf(' ');
        if (space > 0) cut = cut.substring(0, space);
        return cut.stripTrailing() + "…";
    }

    /**
     * A summary of at most {@code max} characters: the summary itself when it fits, otherwise cut at a word boundary with
     * a closing ellipsis counted in the length (the part A rule for a shorter limit).
     */
    public static String cut(String summary, int max) {
        if (summary.length() <= max) return summary;
        String base = summary.endsWith("…") ? summary.substring(0, summary.length() - 1) : summary;
        int limit = max - 1;
        if (limit > 0 && Character.isHighSurrogate(base.charAt(limit - 1))) limit--;
        String cut = base.substring(0, Math.min(limit, base.length()));
        int space = cut.lastIndexOf(' ');
        if (space > 0) cut = cut.substring(0, space);
        return cut.stripTrailing() + "…";
    }

    private static boolean abbreviation(String sentence) {
        String lower = sentence.toLowerCase(Locale.ROOT);
        for (String a : ABBREVIATIONS)
            if (lower.endsWith(a) && (lower.length() == a.length() || !Character.isLetterOrDigit(lower.charAt(lower.length() - a.length() - 1)))) return true;
        return false;
    }
}
