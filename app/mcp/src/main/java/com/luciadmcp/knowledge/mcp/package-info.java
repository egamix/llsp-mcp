/**
 * The MCP server: the six read tools, served by Micronaut over HTTP ({@code /mcp}, stateless) or stdio, with
 * {@code /health}. Started by {@link com.luciadmcp.knowledge.mcp.McpApplication}. Depends inward on {@code domain}
 * and {@code retrieval} only; never on {@code ingest.*} or engines directly (AD-1).
 */
package com.luciadmcp.knowledge.mcp;
