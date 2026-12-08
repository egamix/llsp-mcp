package com.luciadmcp.knowledge.domain;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Stories 3.13, 9.4 and Javadoc pictures: reads the picture files a source page shows. Paths are
 * {@code /}-separated and relative to the source root. Extraction stays a function of its inputs: the same
 * files give the same records.
 */
@FunctionalInterface
public interface PictureFiles {
    /** A readable picture: the SHA-256 of its bytes, its media type and its size in pixels (0 when unknown). */
    record File(String sha256, String mediaType, int width, int height) {}

    /** The picture at {@code relativePath}, or empty when it is missing, outside the root or not a picture. */
    Optional<File> read(String relativePath);

    /** No files: pictures are not looked at and none is stored. */
    PictureFiles NONE = path -> Optional.empty();

    /** The picture files under {@code root} on disk, each read once. */
    static PictureFiles onDisk(Path root) { return new DiskPictureFiles(root); }
}
