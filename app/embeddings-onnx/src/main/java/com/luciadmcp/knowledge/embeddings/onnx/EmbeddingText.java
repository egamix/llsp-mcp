package com.luciadmcp.knowledge.embeddings.onnx;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.DocumentationText;
import com.luciadmcp.knowledge.domain.EmbeddingPassage;
import com.luciadmcp.knowledge.domain.KnowledgeRecord;
import com.luciadmcp.knowledge.domain.ParentText;
import com.luciadmcp.knowledge.domain.SymbolCoordinate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The only text preparation for embeddings (AD-21). Every runtime embeds the inputs made here, so
 * Ollama and the in-app model see identical text. A change here must change {@link #RECIPE}.
 */
public final class EmbeddingText implements EmbeddingPassage.Preparation {
    public static final int PASSAGE_CHARS = 2000;
    static final int EXCERPT_CHARS = 512;
    static final String QUERY_PREFIX = "task: search result | query: ";
    /** Hashed into the fingerprint with the model files. */
    public static final String RECIPE = "embedding-text/1;passage=" + PASSAGE_CHARS + ";query=" + QUERY_PREFIX
            + ";document=title: {title} | text: {text};parent-text/1";

    /** Links to other records, with no text of their own. */
    private static final Set<String> OMITTED = Set.of("specified by", "overrides", "see also", "context");
    /** Kept with a body, but not worth a passage alone. */
    private static final Set<String> NOT_BODY = Set.of("signature", "since", "luciad imports");

    private final ParentText.Source parents;

    public EmbeddingText() { this(ParentText.Source.NONE); }

    /** @param parents supertypes of type records; a type's description passage gets the parent text of {@link ParentText} */
    public EmbeddingText(ParentText.Source parents) { this.parents = java.util.Objects.requireNonNull(parents); }

    /** Exact model input for a query. */
    public static String query(String text) { return QUERY_PREFIX + text.strip(); }

    /** Exact model input for a document passage. */
    public static String document(String title, String text) {
        String name = title == null || title.isBlank() ? "none" : title.strip();
        return "title: " + name + " | text: " + text;
    }

    @Override public EmbeddingPassage.Prepared prepare(KnowledgeRecord record, List<DocumentationPayload.Section> sections) {
        var passages = new ArrayList<EmbeddingPassage>();
        boolean signature = false, navigation = false;
        for (var section : sections) {
            // Explanation records carry source excerpts as separate citation sections.
            if (record.recordType() == KnowledgeRecord.RecordType.EXPLANATION && !section.id().equals("explanation")) continue;
            var pieces = new ArrayList<Piece>();
            boolean body = false;
            for (var block : section.blocks()) {
                String text = DocumentationText.block(block), label = block.label().toLowerCase(Locale.ROOT);
                if (text.isBlank()) continue;
                if (navigation(record, label)) { navigation = true; continue; }
                if (NOT_BODY.contains(label)) signature = true; else body = true;
                pieces.add(new Piece(block.label(), prefix(record, block), text, !NOT_BODY.contains(label)));
            }
            if (body) split(section, title(record, section), pieces, passages);
        }
        addParentText(record, sections, passages);
        return new EmbeddingPassage.Prepared(passages, !passages.isEmpty() ? null
                : signature ? EmbeddingPassage.Skip.SIGNATURE_ONLY
                : navigation ? EmbeddingPassage.Skip.NAVIGATION : EmbeddingPassage.Skip.EMPTY);
    }

    /**
     * Appends the parent text of a type after its own text in the first passage that starts a description block of its
     * first section. The passage hash covers the input, so a changed parent sentence changes the vector; the excerpt
     * stays the type's own text. A type without a description passage gets nothing.
     */
    private void addParentText(KnowledgeRecord record, List<DocumentationPayload.Section> sections, List<EmbeddingPassage> passages) {
        if (sections.isEmpty() || passages.isEmpty()) return;
        var added = ParentText.of(record, sections.getFirst(), parents);
        if (added.isEmpty()) return;
        for (int i = 0; i < passages.size(); i++) {
            var passage = passages.get(i);
            if (!passage.sectionId().equals(sections.getFirst().id()) || !passage.label().equalsIgnoreCase("description")) continue;
            passages.set(i, new EmbeddingPassage(passage.sectionId(), passage.label(), passage.excerpt(), passage.input() + "\n" + added.get()));
            return;
        }
    }

    private static boolean navigation(KnowledgeRecord record, String label) {
        if (OMITTED.contains(label)) return !label.equals("context") || record.recordType() == KnowledgeRecord.RecordType.EXAMPLE;
        // Javadoc type lists: "all implemented interfaces", "direct known subclasses", "all known implementing classes".
        return record.recordType() == KnowledgeRecord.RecordType.API
                && (label.startsWith("all ") || label.startsWith("direct known ") || label.startsWith("enclosing "));
    }

    /** Parameter, return and exception labels carry meaning; generic layout labels do not. */
    private static String prefix(KnowledgeRecord record, DocumentationPayload.Block block) {
        if (record.recordType() != KnowledgeRecord.RecordType.API) return "";
        String label = block.label();
        boolean meaningful = label.equals("returns") || label.startsWith("parameter ") || label.startsWith("throws ")
                || label.toLowerCase(Locale.ROOT).startsWith("deprecated") || label.equals("since");
        return meaningful && label.length() <= 200 ? label + ": " : "";
    }

    private record Piece(String label, String prefix, String text, boolean body) { }

    /** Packs whole pieces into passages and splits a piece only when it exceeds one passage. */
    private static void split(DocumentationPayload.Section section, String title, List<Piece> pieces, List<EmbeddingPassage> out) {
        var packer = new Packer(section.id(), title, out);
        for (var piece : pieces) {
            String text = piece.text();
            int start = 0;
            boolean first = true;
            while (start < text.length()) {
                String prefix = first ? piece.prefix() : "";
                int end = text.length() - start <= PASSAGE_CHARS - prefix.length() ? text.length()
                        : boundary(text, start, start + PASSAGE_CHARS - prefix.length());
                packer.add(piece, prefix, text.substring(start, end));
                start = end;
                first = false;
            }
        }
        packer.flush();
    }

    private static final class Packer {
        private final String section, title;
        private final List<EmbeddingPassage> out;
        private final StringBuilder text = new StringBuilder();
        private String label, excerpt, fallbackLabel, fallbackExcerpt;

        Packer(String section, String title, List<EmbeddingPassage> out) { this.section = section; this.title = title; this.out = out; }

        void add(Piece piece, String prefix, String part) {
            if (part.isBlank()) return;
            int separator = text.isEmpty() ? 0 : 1;
            if (text.length() + separator + prefix.length() + part.length() > PASSAGE_CHARS) { flush(); separator = 0; }
            if (separator == 1) text.append('\n');
            text.append(prefix).append(part);
            if (piece.body() && excerpt == null) { label = piece.label(); excerpt = excerpt(part); }
            if (fallbackExcerpt == null) { fallbackLabel = piece.label(); fallbackExcerpt = excerpt(part); }
        }

        void flush() {
            if (!text.isEmpty()) out.add(new EmbeddingPassage(section, excerpt == null ? fallbackLabel : label,
                    excerpt == null ? fallbackExcerpt : excerpt, document(title, text.toString())));
            text.setLength(0);
            excerpt = fallbackExcerpt = null;
        }
    }

    /** Verbatim start of a part, so the citation check can find it in the stored block. */
    private static String excerpt(String part) {
        int start = 0;
        while (Character.isWhitespace(part.charAt(start))) start++;
        int end = Math.min(part.length(), start + EXCERPT_CHARS);
        if (end < part.length() && Character.isHighSurrogate(part.charAt(end - 1))) end--;
        return part.substring(start, end);
    }

    /** Best cut in the second half of the window: paragraph, line, sentence, word, then any character. */
    private static int boundary(String text, int start, int limit) {
        int floor = start + (limit - start) / 2;
        for (String mark : List.of("\n\n", "\n", ". ", " ")) {
            int at = text.lastIndexOf(mark, limit - mark.length());
            if (at >= floor) return at + mark.length();
        }
        return Character.isHighSurrogate(text.charAt(limit - 1)) ? limit - 1 : limit;
    }

    /** API and package sections have fixed titles, so name those from their identity. */
    static String title(KnowledgeRecord record, DocumentationPayload.Section section) {
        if (record.recordType() == KnowledgeRecord.RecordType.NARRATIVE)
            return "Package " + record.locator().relativePath().replaceFirst("/[^/]*$", "").replace('/', '.');
        return record.symbol().map(EmbeddingText::symbolTitle).orElse(section.title());
    }

    private static String symbolTitle(SymbolCoordinate symbol) {
        String owner = simple(symbol.owner());
        if (symbol.member().isEmpty()) return symbol.namespace().isEmpty() ? owner : owner + " (" + symbol.namespace() + ")";
        boolean callable = symbol.elementKind().equals("METHOD") || symbol.elementKind().equals("CONSTRUCTOR");
        return owner + "." + symbol.member()
                + (callable ? "(" + String.join(", ", symbol.parameterTypes().stream().map(EmbeddingText::simple).toList()) + ")" : "");
    }

    private static String simple(String name) { return name.substring(name.lastIndexOf('.') + 1); }
}
