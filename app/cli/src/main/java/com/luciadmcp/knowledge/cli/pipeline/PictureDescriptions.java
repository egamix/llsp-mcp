package com.luciadmcp.knowledge.cli.pipeline;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Written picture descriptions ({@code --picture-descriptions}): every {@code *.jsonl} file in one folder, one JSON
 * object per line with {@code sha256}, {@code kind}, {@code summary}, {@code description} and {@code searchTerms}.
 * Each description is added to the picture's block on every page that shows the picture, so the page's text,
 * keyword and vector search find the picture by what it shows. Pictures are not records of their own.
 */
public final class PictureDescriptions {
    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");
    private static final ObjectMapper JSON = new ObjectMapper();

    private PictureDescriptions() {}

    /** File hash to block text, from the {@code *.jsonl} files directly in {@code folder}, in name order. */
    public static Map<String, String> load(Path folder) {
        var result = new TreeMap<String, String>();
        List<Path> files;
        try (Stream<Path> list = Files.list(folder)) {
            files = list.filter(f -> f.getFileName().toString().endsWith(".jsonl") && Files.isRegularFile(f)).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException("PICTURE_DESCRIPTIONS_UNREADABLE: " + folder, e);
        }
        for (Path file : files) {
            List<String> lines;
            try { lines = Files.readAllLines(file, StandardCharsets.UTF_8); }
            catch (IOException e) { throw new UncheckedIOException("PICTURE_DESCRIPTIONS_UNREADABLE: " + file, e); }
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).isBlank()) continue;
                String where = file.getFileName() + ":" + (i + 1);
                JsonNode node;
                try { node = JSON.readTree(lines.get(i)); }
                catch (IOException e) { throw invalid(where, "not JSON"); }
                String sha = text(node, "sha256");
                if (!SHA256.matcher(sha).matches()) throw invalid(where, "sha256 is not a lowercase SHA-256");
                String value = blockText(node);
                if (value.isEmpty()) throw invalid(where, "no summary or description");
                String previous = result.putIfAbsent(sha, value);
                if (previous != null && !previous.equals(value)) throw invalid(where, "a different description of " + sha + " came earlier");
            }
        }
        return result;
    }

    /** "Picture (kind): summary description Search terms: a, b." */
    static String blockText(JsonNode node) {
        JsonNode kind = node.path("kind"), summary = node.path("summary"), description = node.path("description"), terms = node.path("searchTerms");
        var parts = new ArrayList<String>();
        if (!summary.asText("").isBlank()) parts.add(summary.asText().strip());
        if (!description.asText("").isBlank()) parts.add(description.asText().strip());
        if (parts.isEmpty()) return "";
        var keywords = new ArrayList<String>();
        if (terms.isArray()) terms.forEach(t -> { if (!t.asText("").isBlank()) keywords.add(t.asText().strip()); });
        if (!keywords.isEmpty()) parts.add("Search terms: " + String.join(", ", keywords) + ".");
        String label = kind.asText("").isBlank() ? "Picture: " : "Picture (" + kind.asText().strip() + "): ";
        return label + String.join(" ", parts);
    }

    private static String text(JsonNode node, String field) { return node.path(field).asText(""); }

    private static IllegalArgumentException invalid(String where, String reason) {
        return new IllegalArgumentException("PICTURE_DESCRIPTIONS_INVALID: " + where + ": " + reason);
    }
}
