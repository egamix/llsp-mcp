package com.luciadmcp.knowledge.cli.embed;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** The Ollama client is reachable only from the {@code embed} command (AD-9). */
class EmbedEgressTest {
    private static Set<String> classesMentioning(String... names) throws Exception {
        Path root = Path.of(EmbedService.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        var found = new TreeSet<String>();
        try (var files = Files.walk(root)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                String constants = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
                for (String name : names) if (constants.contains(name)) found.add(file.getFileName().toString().replaceAll("(\\$.*)?\\.class$", ""));
            }
        }
        return found;
    }

    @Test void onlyTheOllamaClientOpensConnections() throws Exception {
        assertEquals(Set.of("OllamaEmbedder"), classesMentioning("java/net/HttpURLConnection", "java/net/http/", "java/net/URL", "java/net/Socket", "java/nio/channels/SocketChannel"));
    }

    @Test void ingestAndServeNeverReachIt() throws Exception {
        assertEquals(Set.of("OllamaEmbedder", "EmbedService"), classesMentioning("cli/embed/OllamaEmbedder"));
        assertEquals(Set.of("EmbedService", "EmbedCommand"), classesMentioning("cli/embed/EmbedService"));
        assertEquals(Set.of("EmbedCommand", "CliMain"), classesMentioning("cli/EmbedCommand"));
    }
}
