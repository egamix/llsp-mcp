package com.luciadmcp.knowledge.mcp;

import io.micronaut.context.ApplicationContext;
import io.micronaut.runtime.server.EmbeddedServer;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

/**
 * Starts the MCP server on Micronaut: the read tools at {@code /mcp} over HTTP (or over stdio) and {@code GET /health}.
 * The beans in this package do the work; this class only turns the operator's settings into Micronaut properties.
 */
public final class McpApplication implements AutoCloseable {
    static final String MCP_PATH="/mcp";
    static final String HEALTH_PATH="/health";

    /**
     * @param host IP address to listen on. Whatever it is, requests to {@code /mcp} must still name
     *     {@code 127.0.0.1:<port>} or {@code localhost:<port>} as host, so a container publishes the same port on the
     *     machine's loopback. {@code /health} has no host check.
     * @param stdio serve the tools over standard input and output instead of HTTP; {@code /health} stays on HTTP
     */
    public record Settings(String host,int port,boolean stdio) {
        public static Settings loopback(int port) { return new Settings("127.0.0.1",port,false); }
    }

    private final ApplicationContext context;
    private final CountDownLatch stopped=new CountDownLatch(1);

    private McpApplication(ApplicationContext context) { this.context=context; }

    /** Fails, rather than waits, when the port is taken or a bean cannot be built. */
    public static McpApplication start(Settings settings,ToolDispatcher dispatcher) {
        var context=ApplicationContext.builder()
            .properties(properties(settings))
            .singletons(dispatcher)
            .start();
        try { context.getBean(EmbeddedServer.class).start(); }
        catch(RuntimeException e) {
            context.close();
            throw e;
        }
        return new McpApplication(context);
    }

    private static Map<String,Object> properties(Settings settings) {
        return Map.ofEntries(
            Map.entry("micronaut.application.name","luciad-mcp"),
            Map.entry("micronaut.server.host",settings.host()),
            Map.entry("micronaut.server.port",settings.port()),
            Map.entry("micronaut.server.max-request-size","8MB"),
            Map.entry("micronaut.server.idle-timeout","15s"),
            Map.entry("micronaut.mcp.server.transport",settings.stdio()?"STDIO":"HTTP"),
            Map.entry("micronaut.mcp.server.endpoint",MCP_PATH),
            Map.entry("micronaut.mcp.server.info.name","luciad-javadoc"),
            Map.entry("micronaut.mcp.server.info.version","0.1.0"),
            // Only /health; no other management endpoint, and no disk-space check that could report DOWN.
            Map.entry("endpoints.all.enabled",false),
            Map.entry("endpoints.health.enabled",true),
            Map.entry("endpoints.health.disk-space.enabled",false),
            Map.entry("luciad.allowed-hosts",List.of("127.0.0.1:"+settings.port(),"localhost:"+settings.port())),
            Map.entry("luciad.allowed-origins",List.of("http://127.0.0.1:"+settings.port(),"http://localhost:"+settings.port())));
    }

    public int port() { return context.getBean(EmbeddedServer.class).getPort(); }

    /** Waits until {@link #close()}. */
    public void join() {
        try { stopped.await(); }
        catch(InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    @Override public void close() {
        try { if(context.isRunning())context.close(); }
        finally { stopped.countDown(); }
    }

    int waitingAdmissions() { return context.getBean(ToolCalls.class).waitingAdmissions(); }
}
