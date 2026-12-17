package com.luciadmcp.knowledge.mcp;

import java.util.Map;

/** Runs one read tool against the served build. The serving command provides it when it starts the server. */
@FunctionalInterface
public interface ToolDispatcher {
    Map<String,Object> call(String tool,Map<String,Object> arguments);

    /** True while a validated build can serve tool calls; answers {@code GET /health}. */
    default boolean ready() { return true; }
}
