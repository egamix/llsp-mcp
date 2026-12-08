package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.domain.PictureTally;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/**
 * Javadoc picture coverage for the ingestion report: every {@code <img>} on the type, package and overview pages
 * read, those kept as picture blocks, and those left out (outside the documented content, icons, missing files).
 * Written by {@link CatalogStage} into the build's staging folder and embedded verbatim as the report's
 * {@code javadocPictures} object. Not written when no picture was found, so such builds keep their report bytes.
 */
final class JavadocPicturesReport {
    static final String FILE = "javadoc-pictures.json";

    private JavadocPicturesReport() {}

    static String toJson(PictureTally.Counts c) {
        return "{\"found\":" + c.found() + ",\"stored\":" + c.kept() + ",\"outsideContent\":" + c.outsideContent()
                + ",\"icons\":" + c.icons() + ",\"unresolved\":" + c.unresolved() + "}";
    }

    static void write(BuildContext context, PictureTally.Counts counts) {
        try {
            Path target = context.stagingDir().resolve(FILE);
            if (counts.found() == 0) { Files.deleteIfExists(target); return; }
            Files.createDirectories(context.stagingDir());
            Path temp = Files.createTempFile(context.stagingDir(), "javadoc-pictures-", ".tmp");
            try {
                Files.writeString(temp, toJson(counts), StandardCharsets.UTF_8);
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temp); }
        } catch (IOException e) { throw new UncheckedIOException("JAVADOC_PICTURES_REPORT_WRITE_FAILED", e); }
    }

    /** The JSON written by the catalog stage of this build, or empty when there is none. */
    static Optional<String> restore(Path stagingDir) {
        Path file = stagingDir.resolve(FILE);
        try {
            if (!Files.isRegularFile(file) || Files.size(file) > 4096) return Optional.empty();
            String json = Files.readString(file, StandardCharsets.UTF_8);
            return json.matches("\\{\"found\":\\d+,\"stored\":\\d+,\"outsideContent\":\\d+,\"icons\":\\d+,\"unresolved\":\\d+}") ? Optional.of(json) : Optional.empty();
        } catch (IOException | RuntimeException e) { return Optional.empty(); }
    }
}
