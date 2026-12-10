package com.luciadmcp.knowledge.cli.pipeline;

import com.fasterxml.jackson.core.type.TypeReference;
import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.mcp.Wire;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;

/**
 * Hashes of input files, saved in the output folder so a later ingest reads only files whose size or times changed.
 * A file changed without changing any of those is missed; {@code --verify-hashes} reads every file.
 * {@link #hash} may be called from several threads.
 */
final class FileHashes implements AutoCloseable {
    static final String FILE = ".file-hashes.json";
    /** A file written this recently can change again without its times changing, so its hash is not saved. */
    private static final Duration SETTLED = Duration.ofSeconds(2);

    private record Entry(long size, long modified, long created, String hash) {
        boolean matches(BasicFileAttributes file) {
            return hash != null && hash.matches("[0-9a-f]{64}") && size == file.size() && modified == nanos(file.lastModifiedTime()) && created == nanos(file.creationTime());
        }
        private static long nanos(java.nio.file.attribute.FileTime time) { return time.to(TimeUnit.NANOSECONDS); }
    }

    private final Path out;
    private final Map<String, Entry> saved;
    /** Written by parallel {@link #hash} calls. */
    private final Map<String, Entry> current = new java.util.concurrent.ConcurrentSkipListMap<>();
    private final Set<String> finishedRoots = new HashSet<>();
    private final boolean verify;

    FileHashes(Path out, boolean verify) {
        this.out = out;
        this.verify = verify;
        this.saved = load(out.resolve(FILE));
    }

    private static Map<String, Entry> load(Path file) {
        if (!Files.isRegularFile(file)) return Map.of();
        try {
            Map<String, Entry> entries = Wire.JSON.readValue(file.toFile(), new TypeReference<>() { });
            return entries == null ? Map.of() : entries;
        } catch (IOException e) { return Map.of(); } // Only a saving; unreadable means every file is read.
    }

    String hash(Path file) {
        String key = file.toAbsolutePath().normalize().toString();
        try {
            var attributes = Files.readAttributes(file, BasicFileAttributes.class);
            Entry known = verify ? null : saved.get(key);
            if (known == null || !known.matches(attributes)) {
                // The attributes are from before the read, so a change during it shows next time.
                known = new Entry(attributes.size(), Entry.nanos(attributes.lastModifiedTime()), Entry.nanos(attributes.creationTime()),
                        ContentHashes.sourceFileHash(file));
                if (attributes.lastModifiedTime().toInstant().isAfter(Instant.now().minus(SETTLED))) return known.hash();
            }
            current.put(key, known);
            return known.hash();
        } catch (IOException e) { throw new UncheckedIOException("SOURCE_READ_FAILED", e); }
    }

    /** Files of a finished root that were not hashed this time are gone and are forgotten. */
    void finished(Path root) { finishedRoots.add(root.toAbsolutePath().normalize() + root.getFileSystem().getSeparator()); }

    /** Also saves what an interrupted reading got through. */
    @Override public void close() {
        if (!Files.isDirectory(out)) return;
        var entries = new TreeMap<>(saved);
        entries.keySet().removeIf(key -> finishedRoots.stream().anyMatch(key::startsWith));
        entries.putAll(current);
        if (entries.equals(saved)) return;
        try {
            Path temporary = Files.createTempFile(out, ".file-hashes-", ".tmp");
            try {
                Files.write(temporary, Wire.JSON.writeValueAsBytes(entries));
                Files.move(temporary, out.resolve(FILE), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temporary); }
        } catch (IOException e) { throw new UncheckedIOException("FILE_HASHES_NOT_SAVED", e); }
    }
}
