package com.luciadmcp.knowledge.domain;

import java.util.List;

/**
 * Domain port for a cross-encoder that scores how well each passage answers a query (AD-1). Keeps retrieval free of
 * model runtime types. Implementations are safe for concurrent use.
 */
public interface Reranker extends AutoCloseable {

    /** Identity of the model files; continuation tokens of reranked searches are bound to it. */
    String modelHash();

    /** One score per passage, in the same order; a higher score means a better answer to the query. */
    float[] score(String query, List<String> passages);

    @Override void close();
}
