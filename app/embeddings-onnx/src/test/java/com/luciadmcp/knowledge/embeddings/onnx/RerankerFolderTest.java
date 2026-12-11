package com.luciadmcp.knowledge.embeddings.onnx;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Folder rules with placeholder files; no model is loaded. */
class RerankerFolderTest {
    @TempDir Path temp;

    private static void write(Path root, String name, String text) throws Exception {
        Files.createDirectories(root.resolve(name).getParent());
        Files.writeString(root.resolve(name), text);
    }

    @Test void exactlyOneModelFileAndItsTokenLimitMakeTheIdentity() throws Exception {
        Path fp32 = temp.resolve("fp32"), int8 = temp.resolve("int8");
        write(fp32, "tokenizer.json", "t");
        write(fp32, "onnx/model.onnx", "m");
        write(int8, "tokenizer.json", "t");
        write(int8, "onnx/model_quint8_avx2.onnx", "m");
        var a = RerankerFolder.open(fp32);
        assertEquals("onnx/model.onnx", a.graph());
        assertEquals(512, a.maxTokens());
        assertEquals(a, RerankerFolder.open(fp32, 512));
        var b = RerankerFolder.open(int8, 256);
        assertEquals("onnx/model_quint8_avx2.onnx", b.graph());
        assertEquals(256, b.maxTokens());
        // Same bytes, other file name, other limit: other identities, so cursors never cross setups.
        assertNotEquals(a.modelHash(), RerankerFolder.open(int8, 512).modelHash());
        assertNotEquals(a.modelHash(), RerankerFolder.open(fp32, 256).modelHash());
        for (int limit : new int[] {127, 513, 0})
            assertThrows(IllegalArgumentException.class, () -> RerankerFolder.open(fp32, limit));
        assertEquals(128, RerankerFolder.open(fp32, 128).maxTokens());
    }

    @Test void bothOrNoModelFilesOrNoTokenizerAreRefusedByName() throws Exception {
        Path root = temp.resolve("m");
        write(root, "tokenizer.json", "t");
        String none = assertThrows(IllegalStateException.class, () -> RerankerFolder.open(root)).getMessage();
        assertTrue(none.contains("missing onnx/model.onnx or onnx/model_quint8_avx2.onnx"), none);
        write(root, "onnx/model.onnx", "m");
        write(root, "onnx/model_quint8_avx2.onnx", "m");
        String both = assertThrows(IllegalStateException.class, () -> RerankerFolder.open(root)).getMessage();
        assertTrue(both.contains("both onnx/model.onnx and onnx/model_quint8_avx2.onnx"), both);
        Files.delete(root.resolve("onnx/model.onnx"));
        Files.delete(root.resolve("tokenizer.json"));
        String tokenizer = assertThrows(IllegalStateException.class, () -> RerankerFolder.open(root)).getMessage();
        assertTrue(tokenizer.contains("missing tokenizer.json"), tokenizer);
    }
}
