package com.luciadmcp.knowledge.cli.embed;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.luciadmcp.knowledge.mcp.Wire;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OllamaEmbedderTest {
    private HttpServer server;
    private final AtomicReference<JsonNode> lastRequest = new AtomicReference<>();
    private volatile String version = "0.40.16", answer = "{\"embeddings\":[[3,0],[0,4]]}", remote = "";
    private volatile int status = 200;

    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String body = switch (path) {
                case "/api/version" -> "{\"version\":\"" + version + "\"}";
                case "/api/tags" -> "{\"models\":[{\"name\":\"m:q8\",\"digest\":\"" + "c".repeat(64) + "\"" + remote + "}]}";
                default -> { lastRequest.set(Wire.parse(exchange.getRequestBody().readAllBytes())); yield answer; }
            };
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Location", "http://127.0.0.1:1/");
            exchange.sendResponseHeaders(path.equals("/api/embed") ? status : 200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach void stop() { server.stop(0); }

    private OllamaEmbedder open() { return new OllamaEmbedder("http://127.0.0.1:" + server.getAddress().getPort(), "m:q8", 2, 1); }

    @Test void recordsModelAndVersionAndNeverLetsOllamaTruncate() {
        var embedder = open();
        assertEquals("0.40.16", embedder.producer().version());
        assertEquals("c".repeat(64), embedder.producer().modelDigest());
        var vectors = embedder.embed(List.of("a", "b"));
        assertArrayEquals(new float[] {1, 0}, vectors.get(0), 1e-6f);
        assertArrayEquals(new float[] {0, 1}, vectors.get(1), 1e-6f);
        assertTrue(lastRequest.get().path("truncate").isBoolean() && !lastRequest.get().path("truncate").asBoolean());
    }

    @Test void refusesWrongAnswersRedirectsAndChangedRuntime() {
        var embedder = open();
        for (String wrong : List.of("{\"embeddings\":[[1,0]]}", "{\"embeddings\":[[1,0,0],[1,0,0]]}", "{\"embeddings\":[[0,0],[1,0]]}", "{}")) {
            answer = wrong;
            assertThrows(IllegalStateException.class, () -> embedder.embed(List.of("a", "b")), wrong);
        }
        status = 302;
        assertTrue(assertThrows(IllegalStateException.class, () -> embedder.embed(List.of("a"))).getMessage().contains("302"));
        embedder.verifyUnchanged();
        version = "0.41.0";
        assertThrows(IllegalStateException.class, embedder::verifyUnchanged);
        remote = ",\"remote_model\":\"m\"";
        assertThrows(IllegalStateException.class, this::open);
    }

    @Test void onlyLiteralLoopbackAddresses() {
        for (String url : List.of("http://127.0.0.1:11434", "http://[::1]:11434/")) assertNotNull(OllamaEmbedder.loopback(url));
        for (String url : List.of("http://localhost:11434", "https://127.0.0.1:11434", "http://192.168.1.5:11434", "http://127.0.0.1.example.com",
                "http://user@127.0.0.1:11434", "http://127.0.0.1:11434/proxy", "http://127.0.0.1:11434/?x=1", "file:///c:/x"))
            assertThrows(IllegalArgumentException.class, () -> OllamaEmbedder.loopback(url), url);
    }
}
