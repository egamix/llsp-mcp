package com.luciadmcp.knowledge.mcp;

import io.modelcontextprotocol.spec.McpSchema;
import java.util.Map;
import java.util.function.Function;

/** One read tool as a bean: its published definition and what runs a call. {@link ServerSetup} hands it to the transport. */
record ReadTool(McpSchema.Tool definition,Function<Map<String,Object>,McpSchema.CallToolResult> call) {}
