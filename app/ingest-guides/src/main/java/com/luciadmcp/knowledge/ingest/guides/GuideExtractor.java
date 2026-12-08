package com.luciadmcp.knowledge.ingest.guides;

import com.luciadmcp.knowledge.domain.PictureFiles;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Story 3.5: one allowlisted guide file to {@code GUIDE} sections. {@code .html} goes to
 * {@link HtmlGuideExtractor}, {@code .md} to {@link MarkdownGuideExtractor}. A file that is not valid UTF-8
 * is malformed: it yields no sections and one failure. Pure: same bytes, same records, IDs and hashes.
 */
public final class GuideExtractor {
    public static final String SAMPLE_PAGE_PATH = "docs/samples.html";
    private final HtmlGuideExtractor html = new HtmlGuideExtractor();
    private final MarkdownGuideExtractor markdown = new MarkdownGuideExtractor();

    public GuideSection.Result extract(String sdkVersion, String relativePath, byte[] bytes) {
        return extract(sdkVersion, relativePath, bytes, PictureFiles.NONE);
    }

    /** Story 3.13: as {@link #extract(String, String, byte[])}, keeping the pictures {@code pictures} can read. */
    public GuideSection.Result extract(String sdkVersion, String relativePath, byte[] bytes, PictureFiles pictures) {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new GuideSection.Result(List.of(), List.of(relativePath + ": malformed guide file: not valid UTF-8"), List.of());
        }
        if (text.startsWith("﻿")) text = text.substring(1);
        if (relativePath.equals(SAMPLE_PAGE_PATH)) return SamplePageExtractor.extract(sdkVersion, text, bytes, pictures);
        String lower = relativePath.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".md")) return markdown.extract(sdkVersion, relativePath, text, bytes, pictures);
        if (lower.endsWith(".html")) return html.extract(sdkVersion, relativePath, text, bytes, pictures);
        return new GuideSection.Result(List.of(), List.of(relativePath + ": not a guide file (.html or .md)"), List.of());
    }
}
