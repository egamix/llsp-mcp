package com.luciadmcp.knowledge.domain;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;

/**
 * Picture files under a source root on disk, read once each. A file must be a regular file
 * inside the root (no links), at most {@link SourceAdmission#MAX_FILE_BYTES}, with a picture extension. Width and
 * height come from the image header; SVG and unreadable headers give 0. Only the hash and size are kept.
 */
final class DiskPictureFiles implements PictureFiles {
    private static final Map<String, String> TYPES = Map.of("png", "image/png", "jpg", "image/jpeg", "jpeg", "image/jpeg",
            "gif", "image/gif", "svg", "image/svg+xml", "webp", "image/webp", "bmp", "image/bmp");
    private final Path root;
    private final Map<String, Optional<File>> cache = new ConcurrentHashMap<>();

    DiskPictureFiles(Path root) { this.root = root.toAbsolutePath().normalize(); }

    @Override public Optional<File> read(String relativePath) {
        return cache.computeIfAbsent(relativePath, this::load);
    }

    private Optional<File> load(String relativePath) {
        String name = relativePath.substring(relativePath.lastIndexOf('/') + 1);
        int dot = name.lastIndexOf('.');
        String type = dot < 0 ? null : TYPES.get(name.substring(dot + 1).toLowerCase(Locale.ROOT));
        if (type == null) return Optional.empty();
        Path file = root.resolve(relativePath).normalize();
        try {
            if (!file.startsWith(root) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
                    || !file.toRealPath().startsWith(root.toRealPath())) return Optional.empty();
            byte[] bytes = SourceAdmission.read(file);
            int width = 0, height = 0;
            if (!type.equals("image/svg+xml")) {
                try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                    var readers = in == null ? null : ImageIO.getImageReaders(in);
                    if (readers != null && readers.hasNext()) {
                        var reader = readers.next();
                        try { reader.setInput(in); width = reader.getWidth(0); height = reader.getHeight(0); }
                        finally { reader.dispose(); }
                    }
                } catch (IOException | RuntimeException unreadableHeader) { width = 0; height = 0; }
            }
            return Optional.of(new File(ContentHashes.sourceHash(bytes), type, width, height));
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }
}
