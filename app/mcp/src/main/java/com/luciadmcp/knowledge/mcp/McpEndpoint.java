package com.luciadmcp.knowledge.mcp;

import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.DefaultServerTransportSecurityValidator;
import io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema;
import org.eclipse.jetty.ee11.servlet.ServletContextHandler;
import org.eclipse.jetty.ee11.servlet.ServletHolder;
import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.server.RequestLog;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.util.NanoTime;
import org.eclipse.jetty.util.thread.QueuedThreadPool;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * The MCP server: the official MCP Java SDK on embedded Jetty, serving the read tools at {@code /mcp} and a probe
 * at {@code /health}, with an optional second copy of the tools on standard input and output.
 */
public final class McpEndpoint implements AutoCloseable {
    private static final String SERVER_NAME="luciad-javadoc";
    private static final String SERVER_VERSION="0.1.0";
    private static final String MCP_PATH="/mcp";
    private static final String HEALTH_PATH="/health";
    private static final int MAX_REQUEST_BYTES=8*1024*1024;
    private static final Duration REQUEST_TIMEOUT=Duration.ofSeconds(10);
    private static final int MAX_THREADS=32;
    private static final int MIN_THREADS=4;
    private static final int THREAD_IDLE_MILLIS=60_000;
    private static final int QUEUED_REQUESTS=64;
    private static final int CONNECTION_IDLE_MILLIS=15_000;

    private final Server http;
    private final List<McpSyncServer> servers=new ArrayList<>();
    private final ToolAdmission admission=new ToolAdmission();
    private final BiFunction<String,Map<String,Object>,Map<String,Object>> dispatcher;
    private final Consumer<String> log;

    public McpEndpoint(int port,boolean stdio,BiFunction<String,Map<String,Object>,Map<String,Object>> dispatcher) {
        this("127.0.0.1",port,stdio,dispatcher);
    }

    public McpEndpoint(String host,int port,boolean stdio,BiFunction<String,Map<String,Object>,Map<String,Object>> dispatcher) {
        this(host,port,stdio,dispatcher,()->true,System.err::println);
    }

    /**
     * @param host IP address to listen on. Whatever it is, requests to {@code /mcp} must still name
     *     {@code 127.0.0.1:<port>} or {@code localhost:<port>} as host, so a container publishes the same port on the
     *     machine's loopback. {@code /health} has no host check.
     * @param ready answers {@code GET /health}: true while tool calls can be served
     * @param log receives one line per tool call and per refused HTTP request; never standard output, which the
     *     stdio transport uses
     */
    public McpEndpoint(String host,int port,boolean stdio,BiFunction<String,Map<String,Object>,Map<String,Object>> dispatcher,
            BooleanSupplier ready,Consumer<String> log) {
        this.dispatcher=dispatcher;
        this.log=log;
        McpJsonMapper mapper=strictJsonMapper();

        var httpTransport=httpTransport(port,mapper);
        servers.add(mcpServer(McpServer.sync(httpTransport),mapper,"http"));
        http=jetty(host,port,httpTransport,ready);

        if(stdio) {
            var stdioTransport=new StdioServerTransportProvider(mapper,System.in,System.out,MAX_REQUEST_BYTES);
            servers.add(mcpServer(McpServer.sync(stdioTransport),mapper,"stdio"));
        }
    }

    public void start() {
        try { http.start(); }
        catch(Exception e) {
            close();
            throw new IllegalStateException("HTTP_START_FAILED");
        }
    }

    public void join() {
        try { http.join(); }
        catch(InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    @Override public void close() {
        admission.close();
        for(var server:servers)server.closeGracefully();
        try { http.stop(); }
        catch(Exception e) { throw new IllegalStateException("HTTP_STOP_FAILED"); }
    }

    int waitingAdmissions() { return admission.waiting(); }

    /** Rejects duplicate keys and trailing data, and bounds request IDs (see {@link BoundedMcpMapper}). */
    private static McpJsonMapper strictJsonMapper() {
        var jackson=JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();
        return new BoundedMcpMapper(new JacksonMcpJsonMapper(jackson));
    }

    private static HttpServletStreamableServerTransportProvider httpTransport(int port,McpJsonMapper mapper) {
        var hostCheck=DefaultServerTransportSecurityValidator.builder()
            .allowedHosts(List.of("127.0.0.1:"+port,"localhost:"+port))
            .allowedOrigins(List.of("http://127.0.0.1:"+port,"http://localhost:"+port))
            .build();
        return HttpServletStreamableServerTransportProvider.builder()
            .jsonMapper(mapper)
            .mcpEndpoint(MCP_PATH)
            .maxRequestSize(MAX_REQUEST_BYTES)
            .securityValidator(hostCheck)
            .build();
    }

    private McpSyncServer mcpServer(McpServer.SyncSpecification<?> server,McpJsonMapper mapper,String transportName) {
        return server
            .jsonMapper(mapper)
            .serverInfo(SERVER_NAME,SERVER_VERSION)
            .instructions(AgentGuidance.INSTRUCTIONS)
            .capabilities(McpSchema.ServerCapabilities.builder().tools(false).build())
            .validateToolInputs(false)
            .requestTimeout(REQUEST_TIMEOUT)
            .tools(toolSpecifications(transportName))
            .build();
    }

    private Server jetty(String host,int port,HttpServletStreamableServerTransportProvider transport,BooleanSupplier ready) {
        var threads=new QueuedThreadPool(MAX_THREADS,MIN_THREADS,THREAD_IDLE_MILLIS,new ArrayBlockingQueue<>(QUEUED_REQUESTS));
        var server=new Server(threads);

        var connector=new ServerConnector(server);
        connector.setHost(host);
        connector.setPort(port);
        connector.setIdleTimeout(CONNECTION_IDLE_MILLIS);
        server.addConnector(connector);

        var mcp=new ServletHolder(transport);
        mcp.setAsyncSupported(true);
        var context=new ServletContextHandler();
        context.setContextPath("/");
        context.addServlet(mcp,MCP_PATH);
        context.addServlet(new ServletHolder(new HealthServlet(ready)),HEALTH_PATH);
        server.setHandler(context);

        server.setRequestLog(refusedRequestLog());
        return server;
    }

    /** Tool calls are logged by {@link #callTool}; this logs what never reaches a tool, such as a wrong host (421). */
    private RequestLog refusedRequestLog() {
        return (request,response)-> {
            int status=response.getStatus();
            String path=request.getHttpURI().getPath();
            if(status<400 || HEALTH_PATH.equals(path))return;
            String host=request.getHeaders().get(HttpHeader.HOST);
            long millis=NanoTime.millisSince(request.getBeginNanoTime());
            log.accept(RequestLogLines.refused(status,request.getMethod(),path,host,millis));
        };
    }

    @SuppressWarnings("deprecation") // the SDK's newer Tool and TextContent constructors take fields we do not use
    private List<SyncToolSpecification> toolSpecifications(String transportName) {
        var specifications=new ArrayList<SyncToolSpecification>();
        for(String name:ReadTools.NAMES) {
            var annotations=new McpSchema.ToolAnnotations(name,true,false,true,false,false);
            var tool=new McpSchema.Tool(name,name,AgentGuidance.description(name),
                Wire.schemaMap(name+".request"),Wire.advertisedSchemaMap(name+".response"),annotations,Map.of());
            specifications.add(new SyncToolSpecification(tool,(exchange,request)-> {
                long start=System.nanoTime();
                Map<String,Object> result=callTool(name,request.arguments());
                byte[] body=Wire.bytes(result);
                logToolCall(transportName,name,result,start,body.length);
                var text=new McpSchema.TextContent(new String(body,StandardCharsets.UTF_8));
                boolean failed=result.get("error")!=null;
                return new McpSchema.CallToolResult(List.of(text),failed,result,null);
            }));
        }
        return specifications;
    }

    /** Waits for a free slot, then runs the tool. A full queue or any exception becomes an error result. */
    private Map<String,Object> callTool(String name,Map<String,Object> arguments) {
        var outcome=admission.acquire();
        if(outcome!=ToolAdmission.Outcome.ADMITTED)return ReadTools.error(name,arguments,outcome.name());
        try { return dispatcher.apply(name,arguments); }
        catch(RuntimeException e) { return ReadTools.error(name,arguments,"INTERNAL_ERROR"); }
        finally { admission.release(); }
    }

    private void logToolCall(String transportName,String name,Map<String,Object> result,long start,int bytes) {
        try { log.accept(RequestLogLines.tool(transportName,name,result,start,bytes)); }
        catch(RuntimeException ignored) { } // logging must never fail a tool call
    }
}
