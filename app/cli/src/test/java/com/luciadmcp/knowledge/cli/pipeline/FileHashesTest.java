package com.luciadmcp.knowledge.cli.pipeline;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.cli.IngestArguments;
import com.luciadmcp.knowledge.domain.ContentHashes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileHashesTest {
    private static final FileTime OLD = FileTime.from(Instant.parse("2026-01-01T00:00:00Z"));
    @TempDir Path temp;
    private Path out, root, file;

    @BeforeEach void files() throws Exception {
        out = Files.createDirectory(temp.resolve("out"));
        root = Files.createDirectory(temp.resolve("root"));
        file = write("a.html", "one", OLD);
    }

    private Path write(String name, String text, FileTime time) throws Exception {
        Path path = Files.writeString(root.resolve(name), text);
        return Files.setLastModifiedTime(path, time);
    }

    private String hash(boolean verify) {
        try (var hashes = new FileHashes(out, verify)) { return hashes.hash(file); }
    }

    private static String of(String text) { return ContentHashes.sourceHash(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)); }

    @Test void unchangedSizeAndTimesAreNotReadAgainUnlessVerifying() throws Exception {
        assertEquals(of("one"), hash(false));
        write("a.html", "two", OLD);
        assertEquals(of("one"), hash(false), "the file is not read");
        assertEquals(of("two"), hash(true));
        assertEquals(of("two"), hash(false), "verifying replaces the saved hash");
    }

    @Test void aChangedSizeOrTimeIsReadAgain() throws Exception {
        hash(false);
        write("a.html", "longer", OLD);
        assertEquals(of("longer"), hash(false));
        write("a.html", "LONGER", FileTime.from(OLD.toInstant().plusSeconds(1)));
        assertEquals(of("LONGER"), hash(false));
    }

    @Test void aFileWrittenJustNowIsNotTrusted() throws Exception {
        var now = FileTime.from(Instant.now());
        write("a.html", "one", now);
        hash(false);
        write("a.html", "two", now);
        assertEquals(of("two"), hash(false));
    }

    @Test void removedFilesAndUnreadableListsAreForgotten() throws Exception {
        hash(false);
        Path list = out.resolve(FileHashes.FILE);
        assertTrue(Files.readString(list).contains("a.html"));
        Path other = Files.createDirectory(temp.resolve("root2"));
        try (var hashes = new FileHashes(out, false)) { hashes.finished(other); }
        assertTrue(Files.readString(list).contains("a.html"), "another root's files stay");
        try (var hashes = new FileHashes(out, false)) { hashes.finished(root); }
        assertFalse(Files.readString(list).contains("a.html"));

        for (String damaged : new String[] {"", "null", "[]", "{\"" + file.toString().replace("\\", "\\\\") + "\":null}", "{not json"}) {
            Files.writeString(list, damaged);
            assertEquals(of("one"), hash(false), damaged);
        }
    }

    @Test void buildIdentityIsTheSameFromSavedHashes() throws Exception {
        for (Path dir : new Path[] {temp.resolve("samples"), temp.resolve("guides")}) Files.createDirectory(dir);
        var args = new IngestArguments(root, temp.resolve("samples"), temp.resolve("guides"), null, out, Optional.empty(), Optional.of("2024.0"));
        var fresh = new IngestArguments(root, temp.resolve("samples"), temp.resolve("guides"), null, temp.resolve("absent"), Optional.empty(), Optional.of("2024.0"));
        String first = BuildContext.forInputs(args).buildId();
        assertTrue(Files.isRegularFile(out.resolve(FileHashes.FILE)));
        assertEquals(first, BuildContext.forInputs(args).buildId());
        assertEquals(first, BuildContext.forInputs(fresh).buildId());
        write("b.html", "new", OLD);
        assertNotEquals(first, BuildContext.forInputs(args).buildId());
    }
}
