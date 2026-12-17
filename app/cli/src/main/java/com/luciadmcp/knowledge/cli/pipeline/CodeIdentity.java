package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.domain.ContentHashes;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.jar.JarFile;
import java.util.regex.Pattern;

/**
 * The code that runs a build, found on the class path, so a code change is a new build without a version bumped by
 * hand. The app's own modules (a jar or class folder holding {@code com/luciadmcp} classes) are hashed by the content
 * of every file in them, not by the jar bytes, which carry timestamps. Other jars count by file name, which carries
 * their version.
 */
final class CodeIdentity {
    /** Modules read only by {@link PipelineStage#EXAMPLES_WORKFLOWS}; every other module can change any stage. */
    static final Set<String> EXAMPLES_MODULES = Set.of("ingest-examples", "ingest-guides", "ingest-trainings");
    private static final String OWN = "com/luciadmcp/";
    private static final Pattern VERSION = Pattern.compile("-\\d[^/]*\\.jar$");
    private static Map<String, String> modules;

    private CodeIdentity() { }

    /** Digest of the modules every stage runs: all but {@link #EXAMPLES_MODULES}, plus the other jars. */
    static String javadocCode() { return digest(false); }

    /** Digest of {@link #EXAMPLES_MODULES}. */
    static String examplesCode() { return digest(true); }

    private static String digest(boolean examples) {
        var fields = new ArrayList<String>();
        modules().forEach((module, hash) -> {
            if (EXAMPLES_MODULES.contains(module) == examples) fields.add(module + "=" + hash);
        });
        return ContentHashes.digest("code/1", fields);
    }

    /** Module name to digest, read once per process; "libraries" is the sorted names of the other jars. */
    static synchronized Map<String, String> modules() {
        if (modules == null) modules = read(System.getProperty("java.class.path"));
        return modules;
    }

    static Map<String, String> read(String classPath) {
        var files = new TreeMap<String, TreeMap<String, String>>();
        var libraries = new ArrayList<String>();
        for (String entry : classPath.split(File.pathSeparator)) {
            if (entry.isBlank()) continue;
            Path path = Path.of(entry).toAbsolutePath().normalize();
            try {
                if (Files.isDirectory(path)) {
                    var hashes = folder(path);
                    if (hashes.keySet().stream().anyMatch(n -> n.startsWith(OWN))) files.computeIfAbsent(moduleOfFolder(path), m -> new TreeMap<>()).putAll(hashes);
                    else if (!hashes.isEmpty()) libraries.add(path.getFileName() + "@" + ContentHashes.digest("folder/1", List.copyOf(lines(hashes))));
                } else if (Files.isRegularFile(path) && entry.endsWith(".jar")) {
                    String name = path.getFileName().toString();
                    // Only the app's own jars are unpacked; the entry names tell which they are.
                    if (own(path)) files.computeIfAbsent(VERSION.matcher(name).replaceFirst(""), m -> new TreeMap<>()).putAll(jar(path));
                    else libraries.add(name);
                }
            } catch (IOException e) { throw new UncheckedIOException("CODE_IDENTITY_UNREADABLE: " + path, e); }
        }
        var result = new TreeMap<String, String>();
        files.forEach((module, hashes) -> result.put(module, ContentHashes.digest("module/1", lines(hashes))));
        libraries.sort(null);
        result.put("libraries", ContentHashes.digest("libraries/1", libraries));
        return result;
    }

    /** A module's name from its class folder: the folder before {@code build}, as in {@code app/ingest-guides/build/classes/java/main}. */
    private static String moduleOfFolder(Path folder) {
        for (Path p = folder; p.getParent() != null; p = p.getParent())
            if (p.getFileName() != null && p.getFileName().toString().equals("build") && p.getParent().getFileName() != null)
                return p.getParent().getFileName().toString();
        return folder.toString();
    }

    private static List<String> lines(TreeMap<String, String> hashes) {
        var lines = new ArrayList<String>(hashes.size());
        hashes.forEach((name, hash) -> lines.add(name + "=" + hash));
        return lines;
    }

    private static boolean own(Path jar) throws IOException {
        try (var file = new JarFile(jar.toFile(), false)) { return file.stream().anyMatch(e -> e.getName().startsWith(OWN)); }
    }

    private static TreeMap<String, String> jar(Path jar) throws IOException {
        var hashes = new TreeMap<String, String>();
        try (var file = new JarFile(jar.toFile())) {
            var entries = file.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (entry.isDirectory() || entry.getName().startsWith("META-INF/MANIFEST")) continue;
                try (var in = file.getInputStream(entry)) { hashes.put(entry.getName(), sha256(in)); }
            }
        }
        return hashes;
    }

    private static TreeMap<String, String> folder(Path root) throws IOException {
        var hashes = new TreeMap<String, String>();
        try (var paths = Files.walk(root)) {
            for (Path p : paths.filter(Files::isRegularFile).toList())
                try (var in = Files.newInputStream(p)) { hashes.put(root.relativize(p).toString().replace('\\', '/'), sha256(in)); }
        }
        return hashes;
    }

    private static String sha256(InputStream in) throws IOException {
        try {
            var md = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[65536];
            for (int n; (n = in.read(buffer)) > 0; ) md.update(buffer, 0, n);
            return HexFormat.of().formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
