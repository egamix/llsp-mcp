package com.luciadmcp.knowledge.embeddings.onnx;

import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import com.luciadmcp.knowledge.domain.Embedder;
import com.luciadmcp.knowledge.domain.EmbeddingFingerprint;
import java.io.IOException;
import java.nio.FloatBuffer;
import java.nio.LongBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** EmbeddingGemma 2 (text only) in this process. No file or network access after construction. */
public final class OnnxEmbedder implements Embedder {
    private static final List<String> UNUSED_INPUTS = List.of("image_features", "video_features", "audio_features");
    private static final int FEATURE_SIZE = 512;

    static {
        // The tokenizer library otherwise reports usage and may download native code at class load.
        System.setProperty("ai.djl.offline", "true");
        System.setProperty("OPT_OUT_TRACKING", "true");
        System.setProperty("RUST_FLAVOR", "cpu");
    }

    private final ModelFolder folder;
    private final HuggingFaceTokenizer tokenizer;
    private final OrtEnvironment environment;
    private final OrtSession session;

    /** @param threads threads used for one embedding; callers may embed concurrently */
    public OnnxEmbedder(ModelFolder folder, int threads) {
        this.folder = folder;
        for (String name : List.of("DJL_OFFLINE", "ai.djl.offline")) {
            String value = System.getenv(name);
            if (value != null && !value.equalsIgnoreCase("true"))
                throw new IllegalStateException("EMBEDDING_MODEL_UNAVAILABLE: " + name + " must stay true");
        }
        HuggingFaceTokenizer openedTokenizer = null;
        OrtSession openedSession = null;
        try {
            openedTokenizer = HuggingFaceTokenizer.builder().optTokenizerPath(folder.root().resolve(ModelFolder.TOKENIZER))
                    .optTruncation(false).optPadding(false).build();
            environment = OrtEnvironment.getEnvironment();
            environment.setTelemetry(false);
            try (var options = new OrtSession.SessionOptions()) {
                options.setIntraOpNumThreads(threads);
                openedSession = environment.createSession(folder.root().resolve(ModelFolder.GRAPH).toString(), options);
            }
            if (!openedSession.getInputNames().containsAll(List.of("input_ids", "attention_mask")))
                throw new IllegalStateException("unexpected model inputs " + openedSession.getInputNames());
            tokenizer = openedTokenizer;
            session = openedSession;
            embedInput(EmbeddingText.query("ready"));
        } catch (IOException | OrtException | RuntimeException | LinkageError e) {
            if (openedTokenizer != null) openedTokenizer.close();
            if (openedSession != null) try { openedSession.close(); } catch (OrtException ignored) { }
            throw new IllegalStateException("EMBEDDING_MODEL_UNAVAILABLE: " + e.getMessage(), e);
        }
    }

    public static String runtimeVersion() { return "onnxruntime/" + OrtEnvironment.getEnvironment().getVersion(); }

    @Override public EmbeddingFingerprint.Model model() { return folder.model(); }

    @Override public float[] embed(String text, Role role) {
        return embedInput(role == Role.QUERY ? EmbeddingText.query(text) : EmbeddingText.document("", text));
    }

    /** Embeds text already prepared by {@link EmbeddingText}. */
    public float[] embedInput(String input) {
        var encoding = tokenizer.encode(input);
        long[] ids = encoding.getIds(), mask = encoding.getAttentionMask();
        if (ids.length > ModelFolder.MAX_TOKENS) throw new IllegalArgumentException("EMBEDDING_INPUT_TOO_LONG: " + ids.length + " tokens");
        long[] shape = {1, ids.length};
        Map<String, OnnxTensor> inputs = new HashMap<>();
        try {
            inputs.put("input_ids", OnnxTensor.createTensor(environment, LongBuffer.wrap(ids), shape));
            inputs.put("attention_mask", OnnxTensor.createTensor(environment, LongBuffer.wrap(mask), shape));
            for (String name : UNUSED_INPUTS) if (session.getInputNames().contains(name))
                inputs.put(name, OnnxTensor.createTensor(environment, FloatBuffer.allocate(0), new long[] {0, FEATURE_SIZE}));
            try (var result = session.run(inputs)) {
                var output = (OnnxTensor) result.get("sentence_embedding").orElseGet(() -> result.get(0));
                return normalized(pooled(output, mask));
            }
        } catch (OrtException e) {
            throw new IllegalStateException("EMBEDDING_FAILED: " + e.getMessage(), e);
        } finally {
            inputs.values().forEach(OnnxTensor::close);
        }
    }

    /** Uses the model's pooled output, or averages the last hidden state over real tokens. */
    private static float[] pooled(OnnxTensor output, long[] mask) {
        long[] shape = output.getInfo().getShape();
        if (shape[shape.length - 1] != ModelFolder.DIMENSION) throw new IllegalStateException("EMBEDDING_FAILED: unexpected dimension");
        var values = output.getFloatBuffer();
        float[] vector = new float[ModelFolder.DIMENSION];
        if (shape.length == 2) { values.get(vector); return vector; }
        int tokens = 0;
        for (int position = 0; position < mask.length; position++) if (mask[position] == 1) {
            tokens++;
            for (int i = 0; i < vector.length; i++) vector[i] += values.get(position * vector.length + i);
        }
        for (int i = 0; i < vector.length; i++) vector[i] /= tokens;
        return vector;
    }

    /** Scales to unit length; rejects vectors that cannot be compared. */
    public static float[] normalized(float[] vector) {
        double sum = 0;
        for (float v : vector) sum += (double) v * v;
        if (!(sum > 0) || Double.isInfinite(sum)) throw new IllegalStateException("EMBEDDING_FAILED: invalid vector");
        float scale = (float) (1 / Math.sqrt(sum));
        for (int i = 0; i < vector.length; i++) vector[i] *= scale;
        return vector;
    }

    @Override public void close() {
        tokenizer.close();
        try { session.close(); } catch (OrtException e) { throw new IllegalStateException(e); }
    }
}
