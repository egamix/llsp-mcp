package com.luciadmcp.knowledge.search.lucene;

import org.apache.lucene.analysis.core.KeywordAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StringField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.LogByteSizeMergePolicy;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AddOrderTest {
    @Test
    void mergesKeepTheOrderDocumentsWereAdded() throws Exception {
        try (var directory = new ByteBuffersDirectory()) {
            // Two documents per segment force many flushes and merges.
            var config = AddOrder.keep(new IndexWriterConfig(new KeywordAnalyzer()).setMaxBufferedDocs(2));
            assertInstanceOf(LogByteSizeMergePolicy.class, config.getMergePolicy());
            int count = 5_000;
            try (var writer = new IndexWriter(directory, config)) {
                for (int i = 0; i < count; i++) {
                    var d = new Document();
                    d.add(new StringField("id", String.format("%06d", i), Field.Store.YES));
                    writer.addDocument(d);
                }
                writer.commit();
                assertInOrder(directory, count);
                writer.forceMerge(1);
                writer.commit();
            }
            assertInOrder(directory, count);
        }
    }

    private static void assertInOrder(ByteBuffersDirectory directory, int count) throws Exception {
        try (var reader = DirectoryReader.open(directory)) {
            assertEquals(count, reader.maxDoc());
            var stored = reader.storedFields();
            for (int i = 0; i < count; i++) assertEquals(String.format("%06d", i), stored.document(i).get("id"));
            assertTrue(reader.leaves().size() >= 1);
        }
    }
}
