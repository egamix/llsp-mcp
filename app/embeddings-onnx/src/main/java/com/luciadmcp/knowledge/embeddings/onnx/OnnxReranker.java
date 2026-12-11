package com.luciadmcp.knowledge.embeddings.onnx;

import ai.djl.huggingface.tokenizers.Encoding;
import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import com.luciadmcp.knowledge.domain.Reranker;
import java.io.IOException;
import java.nio.LongBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cross-encoder ({@code ms-marco-MiniLM-L6-v2}) in this process: scores (query, passage) pairs, one logit each.
 * No file or network access after construction. Safe for concurrent use.
 */
public final class OnnxReranker implements Reranker {
    static final int BATCH = 16;

    static {
        // The tokenizer library otherwise reports usage and may download native code at class load.
        System.setProperty("ai.djl.offline", "true");
        System.setProperty("OPT_OUT_TRACKING", "true");
        System.setProperty("RUST_FLAVOR", "cpu");
    }

    private final RerankerFolder folder;
    private final HuggingFaceTokenizer tokenizer;
    private final OrtEnvironment environment;
    private final OrtSession session;
    private final boolean tokenTypes;

    /** @param threads threads used for one batch; callers may score concurrently */
    public OnnxReranker(RerankerFolder folder, int threads) {
        this.folder = folder;
        for (String name : List.of("DJL_OFFLINE", "ai.djl.offline")) {
            String value = System.getenv(name);
            if (value != null && !value.equalsIgnoreCase("true"))
                throw new IllegalStateException("RERANK_MODEL_UNAVAILABLE: " + name + " must stay true");
        }
        HuggingFaceTokenizer openedTokenizer = null;
        OrtSession openedSession = null;
        try {
            openedTokenizer = HuggingFaceTokenizer.builder().optTokenizerPath(folder.root().resolve(RerankerFolder.TOKENIZER))
                    .optTruncateSecondOnly().optMaxLength(RerankerFolder.MAX_TOKENS).optPadding(false).build();
            environment = OrtEnvironment.getEnvironment();
            environment.setTelemetry(false);
            try (var options = new OrtSession.SessionOptions()) {
                options.setIntraOpNumThreads(threads);
                openedSession = environment.createSession(folder.root().resolve(RerankerFolder.GRAPH).toString(), options);
            }
            if (!openedSession.getInputNames().containsAll(List.of("input_ids", "attention_mask")))
                throw new IllegalStateException("unexpected model inputs " + openedSession.getInputNames());
            tokenizer = openedTokenizer;
            session = openedSession;
            tokenTypes = session.getInputNames().contains("token_type_ids");
            score("ready", List.of("ready"));
        } catch (IOException | OrtException | RuntimeException | LinkageError e) {
            if (openedTokenizer != null) openedTokenizer.close();
            if (openedSession != null) try { openedSession.close(); } catch (OrtException ignored) { }
            throw new IllegalStateException("RERANK_MODEL_UNAVAILABLE: " + folder.root() + ": " + e.getMessage(), e);
        }
    }

    @Override public String modelHash() { return folder.modelHash(); }

    @Override public float[] score(String query, List<String> passages) {
        float[] scores = new float[passages.size()];
        for (int start = 0; start < passages.size(); start += BATCH) {
            var batch = passages.subList(start, Math.min(passages.size(), start + BATCH));
            System.arraycopy(scoreBatch(query, batch), 0, scores, start, batch.size());
        }
        return scores;
    }

    /** Pads the pairs of one batch to the longest pair; padded positions are masked out. */
    private float[] scoreBatch(String query, List<String> passages) {
        var encodings = new Encoding[passages.size()];
        int width = 0;
        for (int i = 0; i < encodings.length; i++) {
            encodings[i] = tokenizer.encode(query, passages.get(i));
            if (encodings[i].getIds().length > RerankerFolder.MAX_TOKENS)
                throw new IllegalArgumentException("RERANK_INPUT_TOO_LONG: " + encodings[i].getIds().length + " tokens");
            width = Math.max(width, encodings[i].getIds().length);
        }
        long[] ids = new long[encodings.length * width], mask = new long[ids.length], types = new long[ids.length];
        for (int i = 0; i < encodings.length; i++) {
            System.arraycopy(encodings[i].getIds(), 0, ids, i * width, encodings[i].getIds().length);
            System.arraycopy(encodings[i].getAttentionMask(), 0, mask, i * width, encodings[i].getAttentionMask().length);
            System.arraycopy(encodings[i].getTypeIds(), 0, types, i * width, encodings[i].getTypeIds().length);
        }
        long[] shape = {encodings.length, width};
        Map<String, OnnxTensor> inputs = new HashMap<>();
        try {
            inputs.put("input_ids", OnnxTensor.createTensor(environment, LongBuffer.wrap(ids), shape));
            inputs.put("attention_mask", OnnxTensor.createTensor(environment, LongBuffer.wrap(mask), shape));
            if (tokenTypes) inputs.put("token_type_ids", OnnxTensor.createTensor(environment, LongBuffer.wrap(types), shape));
            try (var result = session.run(inputs)) {
                var output = (OnnxTensor) result.get("logits").orElseGet(() -> result.get(0));
                long[] outShape = output.getInfo().getShape();
                if (outShape.length != 2 || outShape[0] != encodings.length || outShape[1] != 1)
                    throw new IllegalStateException("RERANK_FAILED: unexpected output shape " + java.util.Arrays.toString(outShape));
                float[] scores = new float[encodings.length];
                output.getFloatBuffer().get(scores);
                for (float s : scores) if (!Float.isFinite(s)) throw new IllegalStateException("RERANK_FAILED: invalid score");
                return scores;
            }
        } catch (OrtException e) {
            throw new IllegalStateException("RERANK_FAILED: " + e.getMessage(), e);
        } finally {
            inputs.values().forEach(OnnxTensor::close);
        }
    }

    @Override public void close() {
        tokenizer.close();
        try { session.close(); } catch (OrtException e) { throw new IllegalStateException(e); }
    }
}
