package com.luciadmcp.knowledge.embeddings.onnx;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModelFolderTest {
    @TempDir Path root;

    @Test void emptyFolderIsNotAModelAndPartialFolderFails() throws Exception {
        assertTrue(ModelFolder.find(root).isEmpty());
        Files.writeString(root.resolve("tokenizer.json"), "{}");
        assertThrows(IllegalStateException.class, () -> ModelFolder.find(root));
    }

    @Test void fingerprintFollowsEveryFile() throws Exception {
        Files.createDirectories(root.resolve("onnx"));
        for (String name : new String[] {"tokenizer.json", "onnx/model_quantized.onnx", "onnx/model_quantized.onnx_data"})
            Files.writeString(root.resolve(name), name);
        String before = ModelFolder.open(root).model().digest();
        for (String name : new String[] {"tokenizer.json", "onnx/model_quantized.onnx", "onnx/model_quantized.onnx_data"}) {
            Files.writeString(root.resolve(name), "changed");
            assertNotEquals(before, ModelFolder.open(root).model().digest());
            Files.writeString(root.resolve(name), name);
        }
        assertEquals(before, ModelFolder.open(root).model().digest());
    }

    @Test void corruptModelFailsNamingTheModel() throws Exception {
        Files.createDirectories(root.resolve("onnx"));
        for (String name : new String[] {"tokenizer.json", "onnx/model_quantized.onnx", "onnx/model_quantized.onnx_data"})
            Files.writeString(root.resolve(name), "not a model");
        var failure = assertThrows(IllegalStateException.class, () -> new OnnxEmbedder(ModelFolder.open(root), 1));
        assertTrue(failure.getMessage().startsWith("EMBEDDING_MODEL_UNAVAILABLE"), failure.getMessage());
    }
}
