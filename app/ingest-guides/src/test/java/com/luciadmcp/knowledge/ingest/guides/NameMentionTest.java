package com.luciadmcp.knowledge.ingest.guides;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class NameMentionTest {
    @Test void overlongQualifiedNamesAreNotRecordedAndHideNoInnerNames() {
        String longName = "com.luciad." + "a".repeat(NameMention.MAX_LENGTH) + ".TLcdFoo";
        var mentions = NameMention.names("see " + longName + " and com.luciad.view.TLcdBar");
        assertEquals(1, mentions.size());
        assertEquals(NameMention.Kind.QUALIFIED_NAME, mentions.getFirst().kind());
        assertEquals("com.luciad.view.TLcdBar", mentions.getFirst().token());
    }
}
