package com.luciadmcp.knowledge.cli.pipeline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.luciadmcp.knowledge.domain.PictureTally;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JavadocPicturesReportTest {

    @Test
    void countsAreWrittenAndReadBackForTheReport(@TempDir Path staging) throws Exception {
        String json = JavadocPicturesReport.toJson(new PictureTally.Counts(1726, 486, 93, 1100, 47));
        assertEquals("{\"found\":1726,\"stored\":486,\"outsideContent\":93,\"icons\":1100,\"unresolved\":47}", json);
        Files.writeString(staging.resolve(JavadocPicturesReport.FILE), json);
        assertEquals(Optional.of(json), JavadocPicturesReport.restore(staging));
    }

    @Test
    void missingOrUnexpectedContentIsLeftOut(@TempDir Path staging) throws Exception {
        assertTrue(JavadocPicturesReport.restore(staging).isEmpty());
        Files.writeString(staging.resolve(JavadocPicturesReport.FILE), "{\"found\":1,\"stored\":\"x\"}");
        assertTrue(JavadocPicturesReport.restore(staging).isEmpty());
    }
}
