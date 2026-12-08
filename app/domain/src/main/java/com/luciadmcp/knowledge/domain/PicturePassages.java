package com.luciadmcp.knowledge.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Story 4.7: one vector passage per stored picture, in the section where the picture appears, so a search hit
 * on a picture returns that article section, sample, slide or Javadoc page. The model input names the picture
 * file by its hash; the same file on several pages is embedded once. Explanation records carry source excerpts
 * as citation sections, which are skipped as for text. Only raster pictures the picture model decodes get a
 * passage; others (SVG) keep their caption in the text passages only.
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
                if (block.picture().isEmpty() || !EMBEDDABLE.contains(block.picture().get().mediaType())) continue;
                var picture = block.picture().get();
                result.add(new Passage(new EmbeddingPassage(section.id(), LABEL, excerpt(block.text(), picture), input(picture)), picture));
            }
        }
        return List.copyOf(result);
    }

    /** The model input for a picture: its file hash. The embedder sends the file's bytes instead. */
    public static String input(DocumentationPayload.Picture picture) { return INPUT + picture.sha256(); }

    private static String excerpt(String caption, DocumentationPayload.Picture picture) {
        String text = caption.isBlank() ? picture.relativePath().substring(picture.relativePath().lastIndexOf('/') + 1) : caption.strip();
        return text.length() <= 512 ? text : text.substring(0, 511) + "…";
    }
}
