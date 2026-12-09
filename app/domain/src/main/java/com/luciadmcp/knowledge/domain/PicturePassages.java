package com.luciadmcp.knowledge.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Story 4.7: one vector passage per stored picture, in the section where the picture appears, so a search hit
 * on a picture returns that article section, sample, slide or Javadoc page. The model input names the picture
 * file by its hash; the same file on several pages is embedded once. Explanation records carry source excerpts
 * as citation sections, which are skipped as for text. Only raster pictures the picture model decodes get a
 * passage; others (SVG) keep their caption in the text passages only. A picture block without text gets no passage:
 * a search hit must cite text from the block, and an empty block has none.
 */
public final class PicturePassages {
    public static final String LABEL = PictureRule.LABEL;
    private static final String INPUT = "picture sha256:";
    /** Media types the picture model decodes. */
    public static final Set<String> EMBEDDABLE = Set.of("image/png", "image/jpeg", "image/gif");

    private PicturePassages() {}

    /** A picture passage and the picture it embeds. */
    public record Passage(EmbeddingPassage passage, DocumentationPayload.Picture picture) {}

    public static List<Passage> of(KnowledgeRecord record, List<DocumentationPayload.Section> sections) {
        var result = new ArrayList<Passage>();
        for (var section : sections) {
            if (record.recordType() == KnowledgeRecord.RecordType.EXPLANATION && !section.id().equals("explanation")) continue;
            for (var block : section.blocks()) {
                if (block.picture().isEmpty() || !EMBEDDABLE.contains(block.picture().get().mediaType()) || block.text().isBlank()) continue;
                var picture = block.picture().get();
                result.add(new Passage(new EmbeddingPassage(section.id(), LABEL, excerpt(block.text()), input(picture)), picture));
            }
        }
        return List.copyOf(result);
    }

    /** The model input for a picture: its file hash. The embedder sends the file's bytes instead. */
    public static String input(DocumentationPayload.Picture picture) { return INPUT + picture.sha256(); }

    /** The verbatim start of the block text, at most 512 characters, so the citation check finds it in the block. */
    static String excerpt(String text) {
        String t = text.strip();
        if (t.length() <= 512) return t;
        int end = Character.isHighSurrogate(t.charAt(511)) ? 511 : 512;
        return t.substring(0, end);
    }
}
