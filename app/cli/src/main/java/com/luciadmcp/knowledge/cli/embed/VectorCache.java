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

    private static final String IDENTITY = "identity.json";

    /** Opens for appending; the caller holds the output writer lock. */
    public static VectorCache writer(Path out, EmbeddingFingerprint fingerprint) {
        identify(file(out, fingerprint), "text", fingerprint.producer());
        return new VectorCache(file(out, fingerprint), fingerprint.model().dimension(), true);
    }

    /**
     * Starts the text vectors of {@code fingerprint} from the vectors another folder saved for the same producer (runtime, name,
     * model files, and a version of the same release: equal, or differing only in its last number, as {@code 0.40.21} and
     * {@code 0.40.22}) when this identity has none yet. A folder of the exact version is preferred. Vectors are keyed by the
     * SHA-256 of the exact model input, so a change of the text recipe or of the producer's patch version, which moves the
     * identity, leaves every vector of an unchanged passage valid; only passages whose input changed are missing afterwards.
     * The embedding probe still compares the producer with the in-app model on every run. The copied folder's identity names the
     * new version. Returns whether a folder was copied. Picture vectors are never copied.
     */
    public static boolean seedFromSameProducer(Path out, EmbeddingFingerprint fingerprint) {
        return seed(out, file(out, fingerprint), "text", fingerprint.producer(), fingerprint.model().dimension());
    }

    /**
     * The same for picture vectors: starts them from the vectors another folder saved for the same picture producer (same
     * release, as for text) when this identity has none yet. Picture vectors are keyed by the exact picture input, so a change
     * of the text recipe or of the producer's patch version leaves them valid. The picture probe still runs on every run.
     */
    public static boolean seedPicturesFromSameProducer(Path out, EmbeddingFingerprint fingerprint) {
        return seed(out, picturesFile(out, fingerprint), "pictures", fingerprint.pictures().producer(), fingerprint.model().dimension());
    }

    private static boolean seed(Path out, Path target, String kind, EmbeddingFingerprint.Producer producer, int dimension) {
        if (Files.isRegularFile(target)) return false;
        Path root = out.resolve(DIRECTORY);
        if (!Files.isDirectory(root)) return false;
        long record = HASH + (long) dimension * Float.BYTES + Integer.BYTES;
        try (var folders = Files.list(root)) {
            Path exact = null, release = null;
            for (Path folder : folders.sorted().toList()) {
                Path vectors = folder.resolve(FILE), identity = folder.resolve(IDENTITY);
                if (folder.equals(target.getParent()) || !Files.isRegularFile(vectors) || !Files.isRegularFile(identity) || Files.size(vectors) == 0) continue;
                var node = com.luciadmcp.knowledge.mcp.Wire.parse(Files.readAllBytes(identity), 65536);
                String version = node.path("version").asText();
                if (!node.path("kind").asText().equals(kind) || !node.path("runtime").asText().equals(producer.runtime().name())
                        || !node.path("name").asText().equals(producer.name()) || !sameRelease(version, producer.version())
                        || !node.path("modelDigest").asText().equals(producer.modelDigest()) || Files.size(vectors) % record != 0) continue;
                if (version.equals(producer.version())) { if (exact == null) exact = folder; }
                else if (release == null) release = folder;
            }
            Path from = exact != null ? exact : release;
            if (from == null) return false;
            Files.createDirectories(target.getParent());
            Files.copy(from.resolve(FILE), target);
            identify(target, kind, producer);
            return true;
        } catch (IOException | RuntimeException e) { throw new IllegalStateException("VECTOR_CACHE_UNAVAILABLE: " + root, e); }
    }

    /** Equal versions, or dotted versions of at least three numbers that differ only in the last one ({@code 0.40.21}, {@code 0.40.22}). */
    static boolean sameRelease(String a, String b) {
        if (a.equals(b)) return true;
        var x = a.split("\\.", -1);
        var y = b.split("\\.", -1);
        if (x.length < 3 || x.length != y.length) return false;
        for (int i = 0; i < x.length; i++) {
            if (x[i].isEmpty() || y[i].isEmpty() || !x[i].chars().allMatch(Character::isDigit) || !y[i].chars().allMatch(Character::isDigit)) return false;
            if (i < x.length - 1 && !x[i].equals(y[i])) return false;
        }
        return true;
    }

    /** Whether text vectors of exactly this identity were ever saved here. */
    public static boolean exists(Path out, EmbeddingFingerprint fingerprint) { return Files.isRegularFile(file(out, fingerprint)); }

    /**
     * The other saved text vectors under {@code out}: the producer and vector count of each, or its folder for
     * vectors saved before folders named their producer. Picture vectors are left out.
     */
    public static java.util.List<String> otherText(Path out, EmbeddingFingerprint fingerprint) {
        var result = new java.util.ArrayList<String>();
        Path root = out.resolve(DIRECTORY);
        if (!Files.isDirectory(root)) return result;
        try (var folders = Files.list(root)) {
            for (Path folder : folders.sorted().toList()) {
                Path vectors = folder.resolve(FILE);
                if (folder.getFileName().toString().equals(fingerprint.textDigest()) || !Files.isRegularFile(vectors) || Files.size(vectors) == 0) continue;
                long count = Files.size(vectors) / (HASH + fingerprint.model().dimension() * Float.BYTES + Integer.BYTES);
                String described = "folder " + folder.getFileName();
                Path identity = folder.resolve(IDENTITY);
                if (Files.isRegularFile(identity)) {
                    var node = com.luciadmcp.knowledge.mcp.Wire.parse(Files.readAllBytes(identity), 65536);
                    if (node.path("kind").asText().equals("pictures")) continue;
                    described = node.path("name").asText() + " " + node.path("version").asText();
                }
                result.add(described + " (" + count + " vectors)");
            }
        } catch (IOException | RuntimeException e) { throw new IllegalStateException("VECTOR_CACHE_UNAVAILABLE: " + root, e); }
        return result;
    }

    /** Names the producer beside new vectors, so a later run can say what changed. */
    private static void identify(Path vectors, String kind, EmbeddingFingerprint.Producer producer) {
        Path identity = vectors.resolveSibling(IDENTITY);
        try {
            if (Files.exists(identity)) return;
            Files.createDirectories(identity.getParent());
            Files.write(identity, com.luciadmcp.knowledge.mcp.Wire.bytes(java.util.Map.of("kind", kind, "runtime", producer.runtime().name(),
                    "name", producer.name(), "version", producer.version(), "modelDigest", producer.modelDigest())));
        } catch (IOException e) { throw new UncheckedIOException("VECTOR_CACHE_WRITE_FAILED", e); }
    }

    /** Opens saved vectors for reading. */
    public static VectorCache reader(Path out, EmbeddingFingerprint fingerprint) {
        Path file = file(out, fingerprint);
        if (!Files.isRegularFile(file)) throw new IllegalStateException("no saved vectors for this embedding model");
        return new VectorCache(file, fingerprint.model().dimension(), false);
    }

    /** Opens the picture vectors of {@code fingerprint}'s picture model for appending. */
    public static VectorCache picturesWriter(Path out, EmbeddingFingerprint fingerprint) {
        identify(picturesFile(out, fingerprint), "pictures", fingerprint.pictures().producer());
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
