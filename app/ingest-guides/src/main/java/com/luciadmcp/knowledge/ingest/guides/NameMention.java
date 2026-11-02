package com.luciadmcp.knowledge.ingest.guides;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One Luciad name a guide section mentions, as written. {@code token} is the name or link text,
 * {@code locator} the link target as written (empty for a name in prose or code). A Javadoc link also
 * carries the page path relative to the Javadoc root and its anchor (empty when the link has none).
 */
public record NameMention(Kind kind, String token, String locator, String javadocPath, String anchor) {
    public enum Kind { JAVADOC_LINK, QUALIFIED_NAME, SIMPLE_NAME }

    /** Longer tokens or link targets are not recorded; edge evidence and resolution rows stay bounded. */
    static final int MAX_LENGTH = 1024;

    /** A link into the shipped Javadoc tree, from any guide folder depth. */
    private static final Pattern JAVADOC = Pattern.compile("(?:^|/)reference/LuciadLightspeed/([^#?]+\\.html)(?:\\?[^#]*)?(?:#(.*))?$");
    /** {@code com.luciad} packages followed by at least one type segment; method or field suffixes are not part of it. */
    private static final Pattern QUALIFIED = Pattern.compile("(?<![A-Za-z0-9_$.])com\\.luciad(?:\\.[a-z_][A-Za-z0-9_]*)*(?:\\.[A-Z][A-Za-z0-9_]*)+");
    /** Luciad type names: TLcd, ILsp, ALcy, TLfn and the like. A name after a dot is part of a qualified name. */
    private static final Pattern SIMPLE = Pattern.compile("(?<![A-Za-z0-9_$.])[TIA]L[a-z]{2}[A-Z][A-Za-z0-9_]*");

    /** The Javadoc mention for {@code href}, or null when the link does not point into the Javadoc tree. */
    static NameMention javadocLink(String text, String href) {
        if (href == null || href.length() > MAX_LENGTH || text.length() > MAX_LENGTH) return null;
        Matcher m = JAVADOC.matcher(href.strip());
        if (!m.find()) return null;
        try {
            String path = URLDecoder.decode(m.group(1).replace("+", "%2B"), StandardCharsets.UTF_8);
            String anchor = m.group(2) == null ? "" : URLDecoder.decode(m.group(2).replace("+", "%2B"), StandardCharsets.UTF_8);
            if (path.contains("..") || path.startsWith("/")) return null;
            return new NameMention(Kind.JAVADOC_LINK, text.strip(), href.strip(), path, anchor);
        } catch (IllegalArgumentException e) {
            return null; // malformed escape: not a usable Javadoc locator
        }
    }

    /** Qualified and simple Luciad names in {@code text}, in order of first appearance. */
    static List<NameMention> names(String text) {
        var out = new ArrayList<NameMention>();
        var qualified = QUALIFIED.matcher(text);
        var spans = new ArrayList<int[]>();
        while (qualified.find()) {
            spans.add(new int[] {qualified.start(), qualified.end()});
            if (qualified.group().length() <= MAX_LENGTH) out.add(new NameMention(Kind.QUALIFIED_NAME, qualified.group(), "", "", ""));
        }
        var simple = SIMPLE.matcher(text);
        while (simple.find()) {
            int at = simple.start();
            if (spans.stream().anyMatch(s -> at >= s[0] && at < s[1])) continue;
            if (simple.group().length() <= MAX_LENGTH) out.add(new NameMention(Kind.SIMPLE_NAME, simple.group(), "", "", ""));
        }
        return out;
    }

    /** One mention per distinct (token, locator): the resolution evidence identity. First occurrence wins. */
    static List<NameMention> distinct(List<NameMention> mentions) {
        Map<String, NameMention> out = new LinkedHashMap<>();
        for (var m : mentions) if (!m.token().isBlank() || !m.locator().isBlank()) out.putIfAbsent(m.token() + "\u0000" + m.locator(), m);
        return List.copyOf(out.values());
    }
}
