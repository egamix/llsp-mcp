package com.luciadmcp.knowledge.ingest.guides;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Story 3.5: the {@value #FILE} at the {@code --guides} root. One glob per line, relative to that root;
 * {@code #} comments and blank lines are ignored. {@code **} matches across folders, {@code *} and
 * {@code ?} stay inside one folder, {@code {a,b}} picks alternatives. Matching is the same on every OS:
 * paths are compared with {@code /} separators and case-sensitively. Only {@code .html} and {@code .md}
 * files are guides; any other matched file is skipped.
 */
public final class GuideAllowlist {
    public static final String FILE = "guides-allowlist.txt";

    /** One allowlist line that could not be read as a glob; the line is ignored. */
    public record Problem(int line, String pattern, String reason) {}

    private final List<Pattern> patterns;
    private final List<Problem> problems;

    private GuideAllowlist(List<Pattern> patterns, List<Problem> problems) {
        this.patterns = List.copyOf(patterns);
        this.problems = List.copyOf(problems);
    }

    public static GuideAllowlist parse(byte[] bytes) {
        var patterns = new ArrayList<Pattern>();
        var problems = new ArrayList<Problem>();
        String[] lines = new String(bytes, StandardCharsets.UTF_8).split("\r?\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].strip();
            if (i == 0 && line.startsWith("﻿")) line = line.substring(1).strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            try {
                patterns.add(Pattern.compile(regex(line.replace('\\', '/').replaceFirst("^(\\./)+", "").replaceFirst("^/+", ""))));
            } catch (IllegalArgumentException e) {
                problems.add(new Problem(i + 1, line, e.getMessage()));
            }
        }
        return new GuideAllowlist(patterns, problems);
    }

    public int patternCount() { return patterns.size(); }

    public List<Problem> problems() { return problems; }

    /** True when {@code relativePath} ({@code /}-separated, relative to the guides root) matches a glob. */
    public boolean matches(String relativePath) {
        for (Pattern p : patterns) if (p.matcher(relativePath).matches()) return true;
        return false;
    }

    /** True for the file kinds the guides ingester reads. */
    public static boolean isGuideFile(String relativePath) {
        String lower = relativePath.toLowerCase(Locale.ROOT);
        return lower.endsWith(".html") || lower.endsWith(".md");
    }

    static String regex(String glob) {
        if (glob.isEmpty()) throw new IllegalArgumentException("empty pattern");
        var out = new StringBuilder();
        int braces = 0;
        for (int i = 0; i < glob.length(); i++) {
            char c = glob.charAt(i);
            switch (c) {
                case '*' -> {
                    if (i + 1 < glob.length() && glob.charAt(i + 1) == '*') {
                        i++;
                        // "**/" also matches no folder at all, so "a/**/b" matches "a/b".
                        if (i + 1 < glob.length() && glob.charAt(i + 1) == '/') { i++; out.append("(?:.*/)?"); }
                        else out.append(".*");
                    } else out.append("[^/]*");
                }
                case '?' -> out.append("[^/]");
                case '{' -> { braces++; out.append("(?:"); }
                case '}' -> {
                    if (braces == 0) throw new IllegalArgumentException("unmatched '}'");
                    braces--; out.append(')');
                }
                case ',' -> out.append(braces > 0 ? "|" : ",");
                case '[' -> {
                    int end = glob.indexOf(']', i + 2);
                    if (end < 0) throw new IllegalArgumentException("unclosed '['");
                    String body = glob.substring(i + 1, end);
                    if (body.contains("/")) throw new IllegalArgumentException("'/' inside '[...]'");
                    // "[!...]" and "[^...]" both negate; a negated set never matches '/'.
                    boolean negated = body.startsWith("!") || body.startsWith("^");
                    String set = (negated ? body.substring(1) : body).replace("\\", "\\\\").replace("[", "\\[").replace("&&", "\\&\\&");
                    out.append(negated ? "[^/" : "[").append(set).append(']');
                    i = end;
                }
                default -> out.append(Pattern.quote(String.valueOf(c)));
            }
        }
        if (braces != 0) throw new IllegalArgumentException("unclosed '{'");
        return out.toString();
    }
}
