package com.luciadmcp.knowledge.cli.embed;

import com.fasterxml.jackson.databind.JsonNode;
import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import com.luciadmcp.knowledge.embeddings.onnx.EmbeddingProbe;
import com.luciadmcp.knowledge.embeddings.onnx.OnnxEmbedder;
import com.luciadmcp.knowledge.mcp.Wire;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Local Ollama on a literal loopback address. The only network client in the app, and only for {@code embed}. */
final class OllamaEmbedder implements PassageEmbedder, PictureEmbeddingRun.PictureEmbedder {
    private static final Set<String> LOOPBACK = Set.of("127.0.0.1", "[::1]");
    private static final int MAX_RESPONSE = 64 * 1024 * 1024;
    private final URI base;
    private final String model;
    private final int dimension, workers;
    private final EmbeddingFingerprint.Producer producer;

    OllamaEmbedder(String url, String model, int dimension, int workers) {
        base = loopback(url);
        this.model = model;
        this.dimension = dimension;
        this.workers = workers;
        producer = identify();
    }

    /** Accepts {@code http://127.0.0.1:port} or {@code http://[::1]:port}; names could resolve elsewhere. */
    static URI loopback(String url) {
        URI uri = URI.create(url);
        if (!"http".equals(uri.getScheme()) || uri.getHost() == null || !LOOPBACK.contains(uri.getHost()) || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null || !Set.of("", "/").contains(uri.getPath()))
            throw new IllegalArgumentException("--ollama-url must be http://127.0.0.1:<port> or http://[::1]:<port>");
        return URI.create("http://" + uri.getAuthority());
    }

    private EmbeddingFingerprint.Producer identify() {
        String version = request("GET", "/api/version", null).path("version").asText();
        for (JsonNode entry : request("GET", "/api/tags", null).path("models")) if (entry.path("name").asText().equals(model)) {
            if (entry.hasNonNull("remote_model") || entry.hasNonNull("remote_host"))
                throw new IllegalStateException("EMBEDDING_FAILED: Ollama model " + model + " is not local");
            return new EmbeddingFingerprint.Producer(EmbeddingFingerprint.Runtime.OLLAMA, model,
                    entry.path("digest").asText().replace("sha256:", ""), version, EmbeddingProbe.DIGEST);
        }
        throw new IllegalStateException("EMBEDDING_FAILED: Ollama has no local model named " + model);
    }

    @Override public EmbeddingFingerprint.Producer producer() { return producer; }

    @Override public void verifyUnchanged() {
        if (!identify().equals(producer)) throw new IllegalStateException("EMBEDDING_FAILED: the Ollama model or version changed during the run");
    }

    @Override public List<float[]> embed(List<String> inputs) { return vectors(inputs, inputs.size()); }

    /** Story 4.7: unit vectors for picture files, in order, sent as {@code {"image": base64}} inputs. */
    @Override public List<float[]> embedPictures(List<byte[]> files) {
        var inputs = files.stream().map(bytes -> Map.of("image", java.util.Base64.getEncoder().encodeToString(bytes))).toList();
        return vectors(inputs, files.size());
    }

    private List<float[]> vectors(List<?> inputs, int count) {
        // truncate=false makes an input that does not fit an error instead of silently losing text.
        JsonNode response = request("POST", "/api/embed", Wire.bytes(Map.of("model", model, "input", inputs, "truncate", false, "keep_alive", "10m")));
        var vectors = new ArrayList<float[]>();
        for (JsonNode row : response.path("embeddings")) {
            float[] vector = new float[row.size()];
            for (int i = 0; i < vector.length; i++) vector[i] = row.get(i).floatValue();
            if (vector.length != dimension) throw new IllegalStateException("EMBEDDING_FAILED: Ollama returned " + vector.length + " dimensions");
            vectors.add(OnnxEmbedder.normalized(vector));
        }
        if (vectors.size() != count) throw new IllegalStateException("EMBEDDING_FAILED: Ollama returned " + vectors.size() + " vectors for " + count + " inputs");
        return vectors;
    }

    private JsonNode request(String method, String path, byte[] body) {
        try {
            var connection = (HttpURLConnection) base.resolve(path).toURL().openConnection(Proxy.NO_PROXY);
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(600_000);
            connection.setRequestMethod(method);
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json");
                try (var out = connection.getOutputStream()) { out.write(body); }
            }
            int status = connection.getResponseCode();
            try (var in = status == 200 ? connection.getInputStream() : connection.getErrorStream()) {
                byte[] bytes = in == null ? new byte[0] : in.readNBytes(MAX_RESPONSE);
                if (status != 200) throw new IllegalStateException("EMBEDDING_FAILED: Ollama answered " + status + " "
                        + new String(bytes, 0, Math.min(bytes.length, 300), java.nio.charset.StandardCharsets.UTF_8));
                return Wire.parse(bytes, MAX_RESPONSE);
            }
        } catch (IOException e) { throw new IllegalStateException("EMBEDDING_FAILED: Ollama unavailable: " + e.getMessage(), e); }
    }

    @Override public int workers() { return workers; }
    @Override public int batch() { return 64; }
    @Override public void close() { }
}
