package com.luciadmcp.knowledge.embeddings.onnx;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.Embedder.Role;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Real-model check. Set LUCIAD_EMBEDDING_MODEL to the folder made by tools/embedding-model. */
@EnabledIfEnvironmentVariable(named = "LUCIAD_EMBEDDING_MODEL", matches = ".+")
class OnnxEmbedderTest {
    private static float dot(float[] a, float[] b) { float sum = 0; for (int i = 0; i < a.length; i++) sum += a[i] * b[i]; return sum; }

    @Test void relatedTextScoresAboveUnrelatedText() throws Exception {
        Path folder = Path.of(System.getenv("LUCIAD_EMBEDDING_MODEL"));
        assertTrue(Files.isDirectory(folder));
        try (var embedder = new OnnxEmbedder(ModelFolder.open(folder), 4)) {
            float[] query = embedder.embed("labelling data", Role.QUERY);
            float[] related = embedder.embedInput(EmbeddingText.document("Labeling", "Adding labels to domain objects on the map."));
            float[] unrelated = embedder.embedInput(EmbeddingText.document("TLcdDataModel", "Returns the data model."));
            assertEquals(768, query.length);
            assertEquals(1f, dot(query, query), 1e-4);
            assertTrue(dot(query, related) > dot(query, unrelated), dot(query, related) + " vs " + dot(query, unrelated));
            assertThrows(IllegalArgumentException.class, () -> embedder.embed("word ".repeat(9000), Role.QUERY));
            assertArrayEquals(query, embedder.embed(" labelling data ", Role.QUERY), 1e-6f);
        }
    }
}
