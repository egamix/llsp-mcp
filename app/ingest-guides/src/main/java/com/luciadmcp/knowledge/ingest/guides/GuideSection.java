package com.luciadmcp.knowledge.ingest.guides;

import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.KnowledgeRecord;
import com.luciadmcp.knowledge.domain.SourceLocator;
import java.util.List;
import java.util.Optional;

/**
 * One stored guide section: its {@code GUIDE} record, the single-section payload whose locator equals the
 * record locator, and the Luciad names the section mentions (raw evidence; resolution happens later).
 */
public record GuideSection(KnowledgeRecord record, DocumentationPayload payload, List<NameMention> mentions,
        Optional<String> sampleLauncher) {
    public GuideSection(KnowledgeRecord record, DocumentationPayload payload, List<NameMention> mentions) {
        this(record, payload, mentions, Optional.empty());
    }

    public GuideSection { mentions = List.copyOf(mentions); }

    /** Payload section id; there is exactly one section per guide record. */
    public static final String SECTION_ID = "guide";

    /**
     * Everything one guide file produced: stored-ready sections, failures (sections lost), warnings and the
     * pictures the file shows that were not stored (Story 3.13).
     */
    public record Result(List<GuideSection> sections, List<String> failures, List<String> warnings, PictureCounts pictures) {
        public Result(List<GuideSection> sections, List<String> failures, List<String> warnings) { this(sections, failures, warnings, PictureCounts.NONE); }
        public Result { sections = List.copyOf(sections); failures = List.copyOf(failures); warnings = List.copyOf(warnings); }

        /** Picture blocks in the stored-ready sections. */
        public long picturesStored() {
            return sections.stream().flatMap(s -> s.payload().sections().stream()).flatMap(s -> s.blocks().stream())
                    .filter(b -> b.picture().isPresent()).count();
        }
    }

    /**
     * Pictures in one file: all {@code <img>} found, those outside the page content (logos, navigation, the
     * samples page's featured cards), icons by size, and those whose file could not be read.
     */
    public record PictureCounts(long found, long outsideContent, long icons, long unresolved) {
        public static final PictureCounts NONE = new PictureCounts(0, 0, 0, 0);
    }

    /**
     * Builds the record and payload. Governance and scope follow the example records: an approved authoritative
     * fact scoped to this SDK version. Throws {@link IllegalArgumentException} {@code PAYLOAD_TOO_LARGE} when the
     * section exceeds the payload limits.
     */
    static GuideSection of(String sdk, String relativePath, String sectionKey, String title, Optional<String> anchor,
            String heading, Optional<SourceLocator.LineRange> lines, String sourceHash, List<DocumentationPayload.Block> blocks,
            List<NameMention> mentions) {
        return of(sdk,relativePath,sectionKey,title,anchor,heading,lines,sourceHash,blocks,mentions,Optional.empty());
    }
    static GuideSection of(String sdk,String relativePath,String sectionKey,String title,Optional<String> anchor,
            String heading,Optional<SourceLocator.LineRange> lines,String sourceHash,List<DocumentationPayload.Block> blocks,
            List<NameMention> mentions,Optional<SourceLocator.OriginalDocument> original) {
        String id = KnowledgeRecord.guideId(sdk, relativePath, sectionKey);
        var locator = new SourceLocator(SourceLocator.Kind.SOURCE, relativePath, anchor, "", lines,
                heading.isBlank() ? Optional.empty() : Optional.of(heading),original);
        var record = new KnowledgeRecord(id, sdk, KnowledgeRecord.RecordType.GUIDE, KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT,
                Optional.empty(), locator,
                new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED, "guides", "local SDK guide source", "allowlisted in " + GuideAllowlist.FILE),
                new KnowledgeRecord.Applicability("LuciadLightspeed", List.of(sdk), List.of()));
        var sections = List.of(new DocumentationPayload.Section(SECTION_ID, title, locator, blocks));
        var payload = new DocumentationPayload(id, sourceHash, sections, ContentHashes.contentHash(DocumentationPayload.canonicalFields(sections)));
        return new GuideSection(record, payload, mentions);
    }

    static DocumentationPayload.Block paragraph(String label, String text) {
        return new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, label, text, List.of());
    }

    static DocumentationPayload.Block code(String label, String text) {
        return new DocumentationPayload.Block(DocumentationPayload.BlockKind.CODE, label, text, List.of());
    }

    static DocumentationPayload.Block note(String label, String text) {
        return new DocumentationPayload.Block(DocumentationPayload.BlockKind.NOTE, label, text, List.of());
    }

    static DocumentationPayload.Block list(List<DocumentationPayload.ListItem> items, boolean ordered) {
        return new DocumentationPayload.Block(DocumentationPayload.BlockKind.LIST, "list", "", List.of(), Optional.empty(), items, ordered);
    }

    /** A table; rows are padded with empty cells to one width so spans and missing headers stay representable. */
    static DocumentationPayload.Block table(List<String> headers, List<List<String>> rows) {
        int width = Math.max(headers.size(), rows.stream().mapToInt(List::size).max().orElse(0));
        var padded = rows.stream().map(r -> pad(r, width)).toList();
        return new DocumentationPayload.Block(DocumentationPayload.BlockKind.TABLE, "table", "", List.of(),
                Optional.of(new DocumentationPayload.Table(pad(headers, width), padded)), List.of(), false);
    }

    private static List<String> pad(List<String> cells, int width) {
        var out = new java.util.ArrayList<>(cells);
        while (out.size() < width) out.add("");
        return out;
    }

    static String firstLine(String text) {
        int end = text.indexOf('\n');
        return end < 0 ? text : text.substring(0, end);
    }
}
