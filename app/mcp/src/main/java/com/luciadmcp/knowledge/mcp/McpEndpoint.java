package com.luciadmcp.knowledge.mcp;

import io.modelcontextprotocol.server.*;
import io.modelcontextprotocol.server.transport.*;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import org.eclipse.jetty.server.*;
import org.eclipse.jetty.ee11.servlet.*;
import java.util.*;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.time.Duration;

/** Official SDK protocol implementation hosted in the standard Jakarta EE11 servlet container. */
public final class McpEndpoint implements AutoCloseable {
    private final Server http;
    private final List<McpSyncServer> servers=new ArrayList<>();
    private final ToolAdmission admission=new ToolAdmission();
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
        var mapper=new BoundedMcpMapper(new JacksonMcpJsonMapper(tools.jackson.databind.json.JsonMapper.builder()
            .enable(tools.jackson.core.StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(tools.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build()));
        var security=DefaultServerTransportSecurityValidator.builder()
            .allowedHosts(List.of("127.0.0.1:"+port,"localhost:"+port))
            .allowedOrigins(List.of("http://127.0.0.1:"+port,"http://localhost:"+port)).build();
        var transport=HttpServletStreamableServerTransportProvider.builder().jsonMapper(mapper).mcpEndpoint("/mcp")
            .maxRequestSize(8*1024*1024).securityValidator(security).build();
        servers.add(McpServer.sync(transport).jsonMapper(mapper).serverInfo("luciad-javadoc","0.1.0").instructions(AgentGuidance.INSTRUCTIONS)
            .capabilities(McpSchema.ServerCapabilities.builder().tools(false).build()).validateToolInputs(false)
            .requestTimeout(Duration.ofSeconds(10)).tools(toolSpecs("http",dispatcher,log)).build());
        http=new Server(new org.eclipse.jetty.util.thread.QueuedThreadPool(32,4,60000,new java.util.concurrent.ArrayBlockingQueue<>(64)));var connector=new ServerConnector(http);connector.setHost(host);connector.setPort(port);connector.setIdleTimeout(15000);http.addConnector(connector);
        var context=new ServletContextHandler();context.setContextPath("/");var holder=new ServletHolder(transport);holder.setAsyncSupported(true);context.addServlet(holder,"/mcp");
        context.addServlet(new ServletHolder(new HealthServlet(ready)),"/health");http.setHandler(context);
        // Tool calls are logged by the tool handler; this adds what never reaches a tool, such as a wrong host (421).
        http.setRequestLog((request,response)-> {
            int status=response.getStatus();String path=request.getHttpURI().getPath();
            if(status>=400 && !"/health".equals(path))log.accept(RequestLogLines.refused(status,request.getMethod(),path,
                request.getHeaders().get(org.eclipse.jetty.http.HttpHeader.HOST),org.eclipse.jetty.util.NanoTime.millisSince(request.getBeginNanoTime())));
        });
        if(stdio) {
            var standard=new StdioServerTransportProvider(mapper,System.in,System.out,8*1024*1024);
            servers.add(McpServer.sync(standard).jsonMapper(mapper).serverInfo("luciad-javadoc","0.1.0").instructions(AgentGuidance.INSTRUCTIONS)
                .capabilities(McpSchema.ServerCapabilities.builder().tools(false).build()).validateToolInputs(false).requestTimeout(Duration.ofSeconds(10)).tools(toolSpecs("stdio",dispatcher,log)).build());
        }
    }
    private List<McpServerFeatures.SyncToolSpecification> toolSpecs(String transport,
            BiFunction<String,Map<String,Object>,Map<String,Object>> dispatcher,Consumer<String> log) {
        var specs=new ArrayList<McpServerFeatures.SyncToolSpecification>();
        for(String name:ReadTools.NAMES) {
            var tool=new McpSchema.Tool(name,name,AgentGuidance.description(name),
                Wire.schemaMap(name+".request"),Wire.advertisedSchemaMap(name+".response"),new McpSchema.ToolAnnotations(name,true,false,true,false,false),Map.of());
            specs.add(new McpServerFeatures.SyncToolSpecification(tool,(exchange,request)-> {
                long start=System.nanoTime();
                Map<String,Object> result;
                var outcome=admission.acquire();
                if(outcome!=ToolAdmission.Outcome.ADMITTED)result=ReadTools.error(name,request.arguments(),outcome.name());
                else try { result=dispatcher.apply(name,request.arguments()); }
                catch(RuntimeException e) { result=ReadTools.error(name,request.arguments(),"INTERNAL_ERROR"); }
                finally { admission.release(); }
                byte[] body=Wire.bytes(result);
                try { log.accept(RequestLogLines.tool(transport,name,result,start,body.length)); }catch(RuntimeException ignored) { }
                return new McpSchema.CallToolResult(List.of(new McpSchema.TextContent(new String(body,java.nio.charset.StandardCharsets.UTF_8))),result.get("error")!=null,result,null);
            }));
        }
        return specs;
    }
    public void start() { try { http.start(); }catch(Exception e) { close();throw new IllegalStateException("HTTP_START_FAILED"); } }
    int waitingAdmissions() { return admission.waiting(); }
    public void join() { try { http.join(); }catch(InterruptedException e) { Thread.currentThread().interrupt(); } }
    public void close() { admission.close();for(var server:servers)server.closeGracefully();try { http.stop(); }catch(Exception e) { throw new IllegalStateException("HTTP_STOP_FAILED"); } }
}
