package com.luciadmcp.knowledge.retrieval;

/**
 * Rewrites constructor names into the catalog's stored form {@code Owner#Owner(args)}. Javadoc and bytecode
 * write constructors as {@code Owner#<init>(args)} or {@code Owner.<init>(args)}, and Java source as
 * {@code new Owner(args)}; exact resolution only knows the stored form.
 */
public final class ConstructorForm {
    private ConstructorForm() {}

    /** {@code text} in stored constructor form, or unchanged when it names no constructor in one of the forms above. */
    public static String of(String text) {
        String t = text.strip();
        boolean created = t.startsWith("new ");
        if (created) t = t.substring(4).strip();
        String owner, rest;
        int init = t.indexOf("#<init>");
        if (init < 0) init = t.lastIndexOf(".<init>");
        if (init >= 0) { owner = t.substring(0, init); rest = t.substring(init + 7); }
        else if (created && t.indexOf('(') > 0) { owner = t.substring(0, t.indexOf('(')); rest = t.substring(t.indexOf('(')); }
        else return created ? t : text;
        String erased = erase(owner);
        if (erased == null || erased.isEmpty()) return text;
        String simple = erased.substring(Math.max(erased.lastIndexOf('.'), erased.lastIndexOf('$')) + 1);
        return erased + "#" + simple + rest.strip();
    }

    private static String erase(String value) {
        var out = new StringBuilder();
        int depth = 0;
        for (char c : value.toCharArray()) {
            if (c == '<') depth++;
            else if (c == '>') { if (--depth < 0) return null; }
            else if (depth == 0 && !Character.isWhitespace(c)) out.append(c);
        }
        return depth == 0 ? out.toString() : null;
    }
}
