package com.luciadmcp.knowledge.ingest.guides;

import org.jsoup.select.Evaluator;
import org.jsoup.select.QueryParser;
import com.luciadmcp.knowledge.domain.PictureFiles;
import static com.luciadmcp.knowledge.ingest.guides.GuideExtractor.SAMPLE_PAGE_PATH;

import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.domain.SourceLocator.LineRange;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.parser.Parser;

/**
 * Extracts one source-cited guide per card in the installed SDK's official sample catalogue. Story 3.13: a card's
 * thumbnail becomes a picture block; its file name must name the launcher's package or one above it.
 */
final class SamplePageExtractor {
    private static final Evaluator CARD_HEADING = QueryParser.parse(".media > .media-body > h4.media-heading:has(> small)");
    private static final Evaluator CHILD_SMALL = QueryParser.parse("> small");
    private static final Evaluator CARD_CHROME = QueryParser.parse("h4.media-heading, button, .btn, img");
    private static final Evaluator THUMBNAIL = QueryParser.parse("> .media-left img");
    private static final Evaluator IMG = QueryParser.parse("img");
    private static final Pattern CLASS_NAME = Pattern.compile("[A-Za-z_$][\\w$]*(?:\\.[A-Za-z_$][\\w$]*)+");

    static GuideSection.Result extract(String sdk, String html, byte[] bytes) { return extract(sdk, html, bytes, PictureFiles.NONE); }

    static GuideSection.Result extract(String sdk, String html, byte[] bytes, PictureFiles files) {
        var document = Jsoup.parse(html, "", Parser.htmlParser().setTrackPosition(true));
        var pictures = files == PictureFiles.NONE ? null : new Pictures(files, SAMPLE_PAGE_PATH);
        var cardImages = new java.util.ArrayList<org.jsoup.nodes.Element>();
        var warnings = new ArrayList<String>();
        var headings = document.select(CARD_HEADING);
        var sections = new ArrayList<GuideSection>();
        var failures = new ArrayList<String>();
        var seen = new HashSet<String>();
        String sourceHash = ContentHashes.sourceHash(bytes);
        if (headings.isEmpty()) failures.add(SAMPLE_PAGE_PATH + ": no official sample cards found");
        for (var heading : headings) {
            String launcher = heading.selectFirst(CHILD_SMALL).text();
            String title = heading.ownText();
            var body = heading.parent();
            var contents = body.clone();
            contents.select(CARD_CHROME).remove();
            var blocks = HtmlGuideExtractor.blocks(contents.children());
            int first = heading.sourceRange().start().lineNumber();
            int last = body.endSourceRange().end().lineNumber();
            if (!CLASS_NAME.matcher(launcher).matches() || !seen.add(launcher) || title.isBlank()
                    || blocks.isEmpty() || first < 1 || last < first) {
                failures.add(SAMPLE_PAGE_PATH + ": invalid or duplicate sample card at line " + first + " (" + launcher + ")");
                continue;
            }
            if (pictures != null) {
                var card = body.parent();
                for (var img : card == null ? List.<org.jsoup.nodes.Element>of() : card.select(THUMBNAIL)) {
                    cardImages.add(img);
                    String name = img.attr("src").replaceAll("^.*/", "").replaceAll("(-highlighted)?[.][A-Za-z0-9]+$", "");
                    if (!launcher.startsWith(name + "."))
                        warnings.add(SAMPLE_PAGE_PATH + ": thumbnail " + img.attr("src") + " does not name sample " + launcher);
                    pictures.walk().emit(img, "", blocks);
                }
            }
            blocks.add(GuideSection.paragraph("launcher", launcher));
            try {
                var guide = GuideSection.of(sdk, SAMPLE_PAGE_PATH, launcher, title, Optional.empty(), title,
                        Optional.of(new LineRange(first, last)), sourceHash, blocks, List.of());
                sections.add(new GuideSection(guide.record(), guide.payload(), guide.mentions(), Optional.of(launcher)));
            } catch (IllegalArgumentException e) {
                failures.add(SAMPLE_PAGE_PATH + ": sample card " + launcher + ": " + e.getMessage());
            }
        }
        var counts = GuideSection.PictureCounts.NONE;
        if (pictures != null) {
            var inCards = pictures.count(cardImages, null, warnings, SAMPLE_PAGE_PATH);
            long all = document.select(IMG).size();
            counts = new GuideSection.PictureCounts(all, all - cardImages.size(), inCards.icons(), inCards.unresolved());
        }
        return new GuideSection.Result(sections, failures, warnings, counts);
    }
}
