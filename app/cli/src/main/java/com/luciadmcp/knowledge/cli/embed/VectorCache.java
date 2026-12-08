package com.luciadmcp.knowledge.cli.embed;

import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32C;

/**
 * Append-only vectors of one embedding space, keyed by the SHA-256 of the exact model input. Each
 * record is {@code hash(32) vector(4 x dimension, little endian) crc32c(4)}. A torn or damaged tail is
 * ignored on read and cut off before the next append, so an interrupted run resumes.
 */
public final class VectorCache implements AutoCloseable {
    private static final String DIRECTORY = ".vectors", FILE = "vectors.bin";
    private static final int HASH = 32;
    private final FileChannel channel;
    private final int dimension, record;
    private final Map<String, Long> positions = new HashMap<>();
    private long end;

    private VectorCache(Path file, int dimension, boolean write) {
        this.dimension = dimension;
        this.record = HASH + dimension * Float.BYTES + Integer.BYTES;
        try {
            if (write) Files.createDirectories(file.getParent());
            channel = write ? FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE)
                    : FileChannel.open(file, StandardOpenOption.READ);
            try { load(); if (write) channel.truncate(end); }
            catch (IOException | RuntimeException e) { channel.close(); throw e; }
        } catch (IOException e) { throw new UncheckedIOException("VECTOR_CACHE_UNAVAILABLE", e); }
    }

    /** Text vectors stay keyed by the text identity, so adding picture vectors never moves them. */
    static Path file(Path out, EmbeddingFingerprint fingerprint) { return out.resolve(DIRECTORY).resolve(fingerprint.textDigest()).resolve(FILE); }

    static Path picturesFile(Path out, EmbeddingFingerprint fingerprint) {
        return out.resolve(DIRECTORY).resolve(fingerprint.picturesDigest()).resolve(FILE);
    }

    /** Opens for appending; the caller holds the output writer lock. */
    public static VectorCache writer(Path out, EmbeddingFingerprint fingerprint) {
        return new VectorCache(file(out, fingerprint), fingerprint.model().dimension(), true);
    }

    /** Opens saved vectors for reading. */
    public static VectorCache reader(Path out, EmbeddingFingerprint fingerprint) {
        Path file = file(out, fingerprint);
        if (!Files.isRegularFile(file)) throw new IllegalStateException("no saved vectors for this embedding model");
        return new VectorCache(file, fingerprint.model().dimension(), false);
    }

    /** Opens the picture vectors of {@code fingerprint}'s picture model for appending. */
    public static VectorCache picturesWriter(Path out, EmbeddingFingerprint fingerprint) {
        return new VectorCache(picturesFile(out, fingerprint), fingerprint.model().dimension(), true);
    }

    /** Opens saved picture vectors for reading. */
    public static VectorCache picturesReader(Path out, EmbeddingFingerprint fingerprint) {
        Path file = picturesFile(out, fingerprint);
        if (!Files.isRegularFile(file)) throw new IllegalStateException("no saved picture vectors for this picture model");
        return new VectorCache(file, fingerprint.model().dimension(), false);
    }

    private void load() throws IOException {
        var buffer = ByteBuffer.allocate(record * 256).order(ByteOrder.LITTLE_ENDIAN);
        while (true) {
            buffer.clear();
            while (buffer.hasRemaining() && channel.read(buffer, end + buffer.position()) > 0) { }
            buffer.flip();
            if (buffer.remaining() < record) return;
            while (buffer.remaining() >= record) {
                byte[] bytes = new byte[record];
                buffer.get(bytes);
                if (checksum(bytes) != ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).getInt(record - Integer.BYTES)) return;
                positions.put(HexFormat.of().formatHex(bytes, 0, HASH), end);
                end += record;
            }
        }
    }

    private int checksum(byte[] bytes) {
        var crc = new CRC32C();
        crc.update(bytes, 0, record - Integer.BYTES);
        return (int) crc.getValue();
    }

    public static String key(String input) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    public boolean contains(String key) { return positions.containsKey(key); }
    public int size() { return positions.size(); }

    /** The saved vector; its checksum is verified again on every read. */
    public float[] get(String key) {
        Long position = positions.get(key);
        if (position == null) throw new IllegalStateException("VECTORS_MISSING");
        var buffer = ByteBuffer.allocate(record).order(ByteOrder.LITTLE_ENDIAN);
        try { while (buffer.hasRemaining() && channel.read(buffer, position + buffer.position()) > 0) { } }
        catch (IOException e) { throw new UncheckedIOException("VECTOR_CACHE_UNAVAILABLE", e); }
        byte[] bytes = buffer.array();
        if (buffer.hasRemaining() || checksum(bytes) != buffer.getInt(record - Integer.BYTES)
                || !HexFormat.of().formatHex(bytes, 0, HASH).equals(key)) throw new IllegalStateException("VECTOR_CACHE_CORRUPT");
        float[] vector = new float[dimension];
        buffer.position(HASH);
        buffer.asFloatBuffer().get(vector);
        return vector;
    }

    /** Appends one batch. */
    public synchronized void append(List<String> keys, List<float[]> vectors) {
        var buffer = ByteBuffer.allocate(record * keys.size()).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < keys.size(); i++) {
            float[] vector = vectors.get(i);
            if (vector.length != dimension) throw new IllegalArgumentException("INVALID_VECTOR");
            var one = ByteBuffer.allocate(record).order(ByteOrder.LITTLE_ENDIAN);
            one.put(HexFormat.of().parseHex(keys.get(i)));
            for (float value : vector) one.putFloat(value);
            one.putInt(checksum(one.array()));
            buffer.put(one.array());
        }
        buffer.flip();
        try { for (long at = end; buffer.hasRemaining(); ) at += channel.write(buffer, at); }
        catch (IOException e) { throw new UncheckedIOException("VECTOR_CACHE_WRITE_FAILED", e); }
        for (String key : keys) { positions.put(key, end); end += record; }
    }

    /** Where the next record goes; pass it to {@link #rollback} to undo later appends. */
    public synchronized long mark() { return end; }

    public synchronized void rollback(long mark) {
        try { channel.truncate(mark); } catch (IOException e) { throw new UncheckedIOException("VECTOR_CACHE_WRITE_FAILED", e); }
        positions.values().removeIf(position -> position >= mark);
        end = mark;
    }

    @Override public void close() {
        try { channel.close(); } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
