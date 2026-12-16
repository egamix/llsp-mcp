package com.luciadmcp.knowledge.mcp;

import com.luciadmcp.knowledge.domain.*;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Pure logic behind three read-tools/4 additions, built only from catalog member records and stored Javadoc text:
 * the declared member list of a type ({@code get_record}), near names for an unknown member and the Javadoc rule
 * sentences of an exact name ({@code check_symbols}). Nothing here names a type, topic or query.
 */
final class MemberFacts {
    /** Most members listed for one type. */
    static final int MAX_MEMBERS = 200;
    /** Most near names suggested for one unknown member. */
    static final int MAX_NEAR = 5;
    /** Most rule sentences returned for one name. */
    static final int MAX_RULES = 8;
    /** Longest rule sentence returned, in code points. */
    static final int RULE_CAP = 1000;
    /** Most types (the declaring type and its nearest SDK supertypes) whose class descriptions give rules for one name. */
    static final int MAX_RULE_TYPES = 10;

    private MemberFacts() {}

    // --- Member list -----------------------------------------------------------------------------------------

    /** A declared member: catalog kind, the member part of its canonical key, and its record. */
    record Member(String kind, String signature, String recordId) {}

    /** Javadoc summary order: fields and constants, constructors, methods; other kinds are not members. */
    static int group(String kind) {
        return switch (kind) {
            case "FIELD", "ENUM_CONSTANT" -> 0;
            case "CONSTRUCTOR" -> 1;
            case "METHOD" -> 2;
            default -> -1;
        };
    }

    /** The member part of a canonical key: {@code addElement(Object,int)} of {@code p.ILcdModel#addElement(Object,int)}. */
    static String memberPart(String canonicalKey) {
        int hash = canonicalKey.indexOf('#');
        return hash < 0 ? canonicalKey : canonicalKey.substring(hash + 1);
    }

    /** The declared members of a type, grouped by kind and alphabetical (case-insensitive) within each group. */
    static List<Member> declared(List<StoredCatalogRecord> records) {
        var out = new ArrayList<Member>();
        for (var r : records) {
            if (group(r.record().kind()) < 0) continue;
            out.add(new Member(r.record().kind(), memberPart(r.record().canonicalKey()), r.recordId()));
        }
        out.sort(Comparator.comparingInt((Member m) -> group(m.kind()))
                .thenComparing(Member::signature, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Member::signature)
                .thenComparing(Member::recordId));
        return out;
    }

    // --- Near names ------------------------------------------------------------------------------------------

    /** The member name without its parameter list. */
    static String name(String member) {
        int open = member.indexOf('(');
        return (open < 0 ? member : member.substring(0, open)).strip();
    }

    /** Name parts, lowercase: split at {@code _}, {@code $}, digits boundaries and camel case ({@code getXMLValue} = get, xml, value). */
    static List<String> nameParts(String name) {
        var out = new ArrayList<String>();
        for (String chunk : name.split("[_$\\s]+")) {
            if (chunk.isEmpty()) continue;
            for (String part : chunk.split("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])"))
                if (!part.isEmpty()) out.add(part.toLowerCase(Locale.ROOT));
        }
        return out;
    }

    /** Levenshtein distance. */
    static int distance(String a, String b) {
        int[] previous = new int[b.length() + 1], current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) previous[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++)
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            var swap = previous; previous = current; current = swap;
        }
        return previous[b.length()];
    }

    /**
     * The {@code limit} candidates whose names are closest to {@code query}: most shared name parts first, then the
     * smallest case-insensitive edit distance, then the name. One candidate per name (the first given wins), and
     * never the query name itself. A candidate counts only if it shares a name part with the query or its edit
     * distance is at most a third of the longer name; with none, the result is empty.
     */
    static <T> List<T> nearest(String query, List<T> candidates, Function<T, String> nameOf, int limit) {
        String q = name(query);
        var parts = new HashSet<>(nameParts(q));
        String lower = q.toLowerCase(Locale.ROOT);
        record Scored<T>(T item, String name, int shared, int distance) {}
        var byName = new LinkedHashMap<String, Scored<T>>();
        for (T c : candidates) {
            String n = name(nameOf.apply(c));
            if (n.isEmpty() || n.equals(q) || byName.containsKey(n)) continue;
            int shared = 0;
            for (String p : new HashSet<>(nameParts(n))) if (parts.contains(p)) shared++;
            int distance = distance(lower, n.toLowerCase(Locale.ROOT));
            if (shared == 0 && 3 * distance > Math.max(q.length(), n.length())) continue;
            byName.put(n, new Scored<>(c, n, shared, distance));
        }
        return byName.values().stream()
                .sorted(Comparator.comparingInt((Scored<T> s) -> -s.shared()).thenComparingInt(Scored::distance).thenComparing(Scored::name))
                .limit(limit).map(Scored::item).toList();
    }

    // --- Usage rules -----------------------------------------------------------------------------------------

    /** A rule sentence of the Javadoc; {@code forImplementers} when it applies only to code implementing or overriding the API. */
    record Rule(String text, boolean forImplementers) {}

    /**
     * Wording of a rule, as measured on the 2026-12-11 build (usage-rules-measurement-2026-12-11.md), plus lock
     * method names such as {@code writeLock} and an imperative "do not" / "don't" (plan review 2026-12-14).
     */
    private static final Pattern RULE = Pattern.compile(
            "\\b(?:must|never|should always|only be called|ha(?:ve|s) to|not thread[- ]safe|event dispatch thread|(?:write|read)[- ]?lock(?:s|ed|ing)?)\\b",
            Pattern.CASE_INSENSITIVE);
    /** "Do not" / "don't" as a command: at the start of a sentence or a clause, not "elements do not implement". */
    private static final Pattern IMPERATIVE = Pattern.compile("(?:^|[,;:(]\\s*)(?:do not|don['\u2019]t)\\b", Pattern.CASE_INSENSITIVE);
    /** A note on what a parameter value may be: null, or a range, about a parameter. */
    private static final Pattern NULL = Pattern.compile("\\bnull\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern RANGE = Pattern.compile(
            "\\b(?:between|in the range|positive|negative|non-negative|nonnegative|greater than|less than|larger than|smaller than|at least|at most)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern VALUE_SUBJECT = Pattern.compile("\\b(?:parameter|argument|value|index|given|specified)s?\\b", Pattern.CASE_INSENSITIVE);
    /** Wording that addresses whoever implements or overrides the API rather than whoever calls it. */
    private static final Pattern IMPLEMENTER = Pattern.compile(
            "\\b(?:implementations?|implementors?|implementers?|implementing|sub-?class(?:es)?|overrid(?:e|es|den|ing)|extending)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Set<String> IMPLEMENTER_LABELS = Set.of("Implementation Requirements", "Implementation Note");

    /**
     * Rule sentences of one stored Javadoc section: prose of the description and of notes (API Note, Implementation
     * Requirements and Note, deprecated). Parameter, return, throws and other tag blocks are skipped, and so are
     * sentences about the value a parameter may take (null, a range).
     */
    static List<Rule> rules(List<DocumentationPayload.Block> blocks) {
        var parameters = parameterNames(TypeFacts.signature(blocks));
        var out = new ArrayList<Rule>();
        var seen = new HashSet<String>();
        for (var b : blocks) {
            boolean note = b.kind() == DocumentationPayload.BlockKind.NOTE;
            if (!note && !b.label().equals("description")) continue;
            var texts = new ArrayList<String>();
            switch (b.kind()) {
                case PARAGRAPH, NOTE -> texts.add(b.text());
                case LIST -> flatten(b.items(), texts);
                default -> { }
            }
            for (String text : texts)
                for (String sentence : sentences(text)) {
                    if (!(RULE.matcher(sentence).find() || IMPERATIVE.matcher(sentence).find()) || parameterValue(sentence, parameters) || !seen.add(sentence)) continue;
                    boolean implementer = IMPLEMENTER_LABELS.contains(b.label()) || IMPLEMENTER.matcher(sentence).find();
                    out.add(new Rule(ReadTools.cap(sentence, RULE_CAP), implementer));
                }
        }
        return out;
    }

    private static void flatten(List<DocumentationPayload.ListItem> items, List<String> out) {
        for (var i : items) { out.add(i.text()); flatten(i.children(), out); }
    }

    /** Whether the sentence names the member: its simple name as a whole identifier, case-sensitive. */
    static boolean names(String sentence, String member) {
        return Pattern.compile("(?<![\\p{L}\\p{N}_$])" + Pattern.quote(member) + "(?![\\p{L}\\p{N}_$])").matcher(sentence).find();
    }

    /**
     * A note on the value a parameter may take: it mentions null or a range together with a parameter name or a
     * value word. "Must never return null" is a rule, not a parameter note, and is kept.
     */
    static boolean parameterValue(String sentence, Collection<String> parameters) {
        if (!NULL.matcher(sentence).find() && !RANGE.matcher(sentence).find()) return false;
        if (VALUE_SUBJECT.matcher(sentence).find()) return true;
        for (String p : parameters) if (Pattern.compile("\\b" + Pattern.quote(p) + "\\b").matcher(sentence).find()) return true;
        return false;
    }

    /** Sentences of a text, whitespace collapsed; a sentence ends at {@code . ! ?} followed by whitespace. */
    static List<String> sentences(String text) {
        var out = new ArrayList<String>();
        if (text == null) return out;
        String t = text.strip().replaceAll("\\s+", " ");
        int start = 0;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if ((c == '.' || c == '!' || c == '?') && (i + 1 == t.length() || t.charAt(i + 1) == ' ') && !abbreviation(t, i)) {
                String s = t.substring(start, i + 1).strip();
                if (!s.isEmpty()) out.add(s);
                start = i + 1;
            }
        }
        String rest = t.substring(Math.min(start, t.length())).strip();
        if (!rest.isEmpty()) out.add(rest);
        return out;
    }

    private static boolean abbreviation(String t, int dot) {
        String word = t.substring(t.lastIndexOf(' ', dot) + 1, dot + 1).toLowerCase(Locale.ROOT);
        return word.equals("e.g.") || word.equals("i.e.");
    }

    /** Parameter names of a member signature such as {@code void addElement(Object aElement, int aEventMode)}. */
    static List<String> parameterNames(String signature) {
        var out = new ArrayList<String>();
        if (signature == null) return out;
        int open = signature.indexOf('('), close = signature.lastIndexOf(')');
        if (open < 0 || close < open) return out;
        var clean = new StringBuilder();
        int depth = 0;
        for (char ch : signature.substring(open + 1, close).toCharArray()) {
            if (ch == '<') depth++;
            else if (ch == '>') depth--;
            else if (depth == 0) clean.append(ch);
        }
        for (String p : clean.toString().split(",")) {
            var tokens = p.strip().split("\\s+");
            String last = tokens[tokens.length - 1];
            if (tokens.length > 1 && last.matches("[A-Za-z_$][A-Za-z0-9_$]*")) out.add(last);
        }
        return out;
    }
}
