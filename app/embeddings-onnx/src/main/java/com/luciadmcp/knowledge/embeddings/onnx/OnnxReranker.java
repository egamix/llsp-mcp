package com.luciadmcp.knowledge.embeddings.onnx;

import ai.djl.huggingface.tokenizers.Encoding;
import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtProvider;
import ai.onnxruntime.OrtSession;
import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.domain.Reranker;
import java.io.IOException;
import java.nio.LongBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cross-encoder ({@code ms-marco-MiniLM-L6-v2}, fp32 or int8) in this process: scores (query, passage) pairs, one logit each.
 * No file or network access after construction. Safe for concurrent use. Runs on the CPU, or on the first CUDA GPU when
 * the GPU build of ONNX Runtime is on the classpath ({@code -PonnxGpu=true}).
 */
public final class OnnxReranker implements Reranker {
    static final int BATCH = 16;

    /** Where the model runs. */
    public enum Device {
        CPU, GPU;

        /** @param name {@code cpu} or {@code gpu}, as in {@code rerankDevice} */
        public static Device of(String name) { return valueOf(name.toUpperCase(java.util.Locale.ROOT)); }
    }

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
    private final Device device;

    /** @param threads threads used for one batch; callers may score concurrently */
    public OnnxReranker(RerankerFolder folder, int threads) { this(folder, threads, Device.CPU); }

    /**
     * @param threads threads used for one batch on the CPU; callers may score concurrently
     * @param device {@link Device#GPU} adds the CUDA execution provider; if it cannot load, construction fails with
     *     {@code RERANK_DEVICE_UNAVAILABLE} instead of running on the CPU
     */
    public OnnxReranker(RerankerFolder folder, int threads, Device device) {
        this.folder = folder;
        this.device = device;
        for (String name : List.of("DJL_OFFLINE", "ai.djl.offline")) {
            String value = System.getenv(name);
            if (value != null && !value.equalsIgnoreCase("true"))
                throw new IllegalStateException("RERANK_MODEL_UNAVAILABLE: " + name + " must stay true");
        }
        HuggingFaceTokenizer openedTokenizer = null;
        OrtSession openedSession = null;
        try (var options = new OrtSession.SessionOptions()) {
            environment = OrtEnvironment.getEnvironment();
            environment.setTelemetry(false);
            options.setIntraOpNumThreads(threads);
            if (device == Device.GPU) addCuda(options);
            openedTokenizer = HuggingFaceTokenizer.builder().optTokenizerPath(folder.root().resolve(RerankerFolder.TOKENIZER))
                    .optTruncateSecondOnly().optMaxLength(folder.maxTokens()).optPadding(false).build();
            openedSession = environment.createSession(folder.root().resolve(folder.graph()).toString(), options);
            if (!openedSession.getInputNames().containsAll(List.of("input_ids", "attention_mask")))
                throw new IllegalStateException("unexpected model inputs " + openedSession.getInputNames());
            tokenizer = openedTokenizer;
            session = openedSession;
            tokenTypes = session.getInputNames().contains("token_type_ids");
            score("ready", List.of("ready"));
        } catch (IOException | OrtException | RuntimeException | LinkageError e) {
            if (openedTokenizer != null) openedTokenizer.close();
            if (openedSession != null) try { openedSession.close(); } catch (OrtException ignored) { }
            if (e instanceof IllegalStateException d && d.getMessage() != null && d.getMessage().startsWith("RERANK_DEVICE_UNAVAILABLE: ")) throw d;
            throw new IllegalStateException("RERANK_MODEL_UNAVAILABLE: " + folder.root() + (device == Device.GPU ? " on gpu" : "")
                    + ": " + e.getMessage(), e);
        }
    }

    /** The CPU build of ONNX Runtime has no CUDA provider; the GPU build needs CUDA 12, cuDNN 9 and a visible GPU. */
    private static void addCuda(OrtSession.SessionOptions options) {
        if (!cudaBuild())
            throw new IllegalStateException("RERANK_DEVICE_UNAVAILABLE: this ONNX Runtime build has no CUDA provider; "
                    + "build the server with -PonnxGpu=true");
        // TF32 matrix products (on by default on Ampere and newer) move scores by about 0.002 with the batch;
        // keep the fp32 model in fp32.
        try (var cuda = new ai.onnxruntime.providers.OrtCUDAProviderOptions(0)) {
            cuda.add("use_tf32", "0");
            options.addCUDA(cuda);
        } catch (OrtException | RuntimeException | LinkageError e) {
            throw new IllegalStateException("RERANK_DEVICE_UNAVAILABLE: CUDA did not load: " + e.getMessage(), e);
        }
    }

    /** Whether the ONNX Runtime on the classpath is the GPU build. Says nothing about whether CUDA can load. */
    public static boolean cudaBuild() {
        try {
            return OrtEnvironment.getAvailableProviders().contains(OrtProvider.CUDA);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /**
     * The model folder's hash on the CPU. On the GPU the device is part of it, since GPU scores can differ from CPU
     * scores in the last digits and continuation tokens must not cross setups.
     */
    @Override public String modelHash() {
        return device == Device.CPU ? folder.modelHash()
                : ContentHashes.digest("rerank-device/1", List.of(folder.modelHash(), "device=gpu;provider=cuda;device-id=0;tf32=off"));
    }

    public Device device() { return device; }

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
            if (encodings[i].getIds().length > folder.maxTokens())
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
