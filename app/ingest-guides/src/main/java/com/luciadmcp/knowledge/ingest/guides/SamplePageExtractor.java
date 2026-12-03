package com.luciadmcp.knowledge.ingest.guides;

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

/** Extracts one source-cited guide per card in the installed SDK's official sample catalogue. */
final class SamplePageExtractor {
    private static final Pattern CLASS_NAME = Pattern.compile("[A-Za-z_$][\\w$]*(?:\\.[A-Za-z_$][\\w$]*)+");

    static GuideSection.Result extract(String sdk, String html, byte[] bytes) {
        var document = Jsoup.parse(html, "", Parser.htmlParser().setTrackPosition(true));
        var headings = document.select(".media > .media-body > h4.media-heading:has(> small)");
        var sections = new ArrayList<GuideSection>();
        var failures = new ArrayList<String>();
        var seen = new HashSet<String>();
        String sourceHash = ContentHashes.sourceHash(bytes);
        if (headings.isEmpty()) failures.add(SAMPLE_PAGE_PATH + ": no official sample cards found");
        for (var heading : headings) {
            String launcher = heading.selectFirst("> small").text();
            String title = heading.ownText();
            var body = heading.parent();
            var contents = body.clone();
            contents.select("h4.media-heading, button, .btn, img").remove();
            var blocks = HtmlGuideExtractor.blocks(contents.children());
            int first = heading.sourceRange().start().lineNumber();
            int last = body.endSourceRange().end().lineNumber();
            if (!CLASS_NAME.matcher(launcher).matches() || !seen.add(launcher) || title.isBlank()
                    || blocks.isEmpty() || first < 1 || last < first) {
                failures.add(SAMPLE_PAGE_PATH + ": invalid or duplicate sample card at line " + first + " (" + launcher + ")");
                continue;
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
        return new GuideSection.Result(sections, failures, List.of());
    }
}
