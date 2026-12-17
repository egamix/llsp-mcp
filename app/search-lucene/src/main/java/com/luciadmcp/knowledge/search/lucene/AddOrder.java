package com.luciadmcp.knowledge.search.lucene;

import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.LogByteSizeMergePolicy;

/** Index writer settings that keep documents in the order they were added. */
final class AddOrder {
    private AddOrder() { }

    /**
     * Lucene's default merge policy may merge segments that are not next to each other, at times that depend on the
     * machine, so two builds of the same records could store them in a different order (seen 2026-12-17: one of two
     * full builds had 5 breaks in record-ID order). Merging neighbours only keeps the order of {@code addDocument}.
     */
    static IndexWriterConfig keep(IndexWriterConfig config) {
        return config.setMergePolicy(new LogByteSizeMergePolicy());
    }
}
