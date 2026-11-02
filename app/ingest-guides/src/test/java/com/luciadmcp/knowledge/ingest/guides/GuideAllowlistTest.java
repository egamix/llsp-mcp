package com.luciadmcp.knowledge.ingest.guides;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class GuideAllowlistTest {
    private static GuideAllowlist parse(String text) { return GuideAllowlist.parse(text.getBytes(StandardCharsets.UTF_8)); }

    @Test void globsAreRelativeToTheRootWithCommentsAndBlanksIgnored() {
        var allowlist = parse("""
                # selected from development tasks

                articles/faq/*.html
                articles/tutorial/**/add_*.html
                decks/{intro,advanced}.md
                ./articles/guide/x.html
                """);
        assertEquals(4, allowlist.patternCount());
        assertTrue(allowlist.matches("articles/faq/a.html"));
        assertFalse(allowlist.matches("articles/faq/sub/a.html"), "* stays inside one folder");
        assertTrue(allowlist.matches("articles/tutorial/add_x.html"), "**/ also matches no folder");
        assertTrue(allowlist.matches("articles/tutorial/firstapp/add_vector_data.html"));
        assertTrue(allowlist.matches("decks/intro.md"));
        assertTrue(allowlist.matches("articles/guide/x.html"));
        assertFalse(allowlist.matches("decks/other.md"));
        assertFalse(allowlist.matches("articles/howto/x.html"));
    }

    @Test void malformedLinesAreReportedAndIgnored() {
        var allowlist = parse("a/{b.html\nok.html\nc/[x.html\n");
        assertEquals(1, allowlist.patternCount());
        assertEquals(2, allowlist.problems().size());
        assertEquals(1, allowlist.problems().getFirst().line());
        assertTrue(allowlist.matches("ok.html"));
    }

    @Test void negatedSetsNeverMatchAFolderSeparator() {
        var allowlist = parse("docs[^x]intro.html\ndocs[!x]guide.html\n");
        assertFalse(allowlist.matches("docs/intro.html"));
        assertFalse(allowlist.matches("docs/guide.html"));
        assertTrue(allowlist.matches("docs_intro.html"));
        assertTrue(allowlist.matches("docs_guide.html"));
        assertFalse(allowlist.matches("docsxintro.html"));
    }

    @Test void onlyHtmlAndMarkdownAreGuideFiles() {
        assertTrue(GuideAllowlist.isGuideFile("a/b.html"));
        assertTrue(GuideAllowlist.isGuideFile("a/b.MD"));
        assertFalse(GuideAllowlist.isGuideFile("a/b.png"));
        assertFalse(GuideAllowlist.isGuideFile("a/b.pdf"));
    }
}
