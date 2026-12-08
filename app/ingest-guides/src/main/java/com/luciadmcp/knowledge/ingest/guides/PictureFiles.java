package com.luciadmcp.knowledge.ingest.guides;

import java.util.Optional;

/**
 * Story 3.13: reads the picture files a guide shows. Paths are {@code /}-separated and relative to the guides
 * root. Extraction stays a function of its inputs: the same files give the same records.
 */
@FunctionalInterface
public interface PictureFiles {
    /** A readable picture: the SHA-256 of its bytes, its media type and its size in pixels (0 when unknown). */
    record File(String sha256, String mediaType, int width, int height) {}

    /** The picture at {@code relativePath}, or empty when it is missing, outside the root or not a picture. */
    Optional<File> read(String relativePath);

    /** No files: every picture is unresolved and none is stored. */
    PictureFiles NONE = path -> Optional.empty();
}
