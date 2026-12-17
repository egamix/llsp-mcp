package com.luciadmcp.knowledge.mcp;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class McpApplicationTest {
    private static final Map<String,Object> QUERY=Map.of("contractVersion","read-tools/5","symbol","SecretWidget");
    private final ListAppender<ILoggingEvent> log=new ListAppender<>();

    @BeforeEach void captureLog() {
        log.start();
        ((Logger)LoggerFactory.getLogger("luciad.requests")).addAppender(log);
    }

    @AfterEach void releaseLog() { ((Logger)LoggerFactory.getLogger("luciad.requests")).detachAppender(log); }

    @Test void clientsSeeTheSixToolsWithOurSchemasAndInstructions() throws Exception {
        var threads=new AtomicReference<String>();
        int port=freePort();
        try(var server=McpApplication.start(McpApplication.Settings.loopback(port),(name,q)-> {
                threads.set(Thread.currentThread().getName());
                return ReadTools.error(name,q,"CANCELLED");
            });
            var client=client(port)) {
            assertEquals(AgentGuidance.INSTRUCTIONS,client.initialize().instructions());
            var tools=client.listTools().tools();
            assertEquals(ReadTools.NAMES,tools.stream().map(McpSchema.Tool::name).toList());
            for(var tool:tools) {
                assertEquals(AgentGuidance.description(tool.name()),tool.description());
                assertEquals(Wire.schemaMap(tool.name()+".request"),Wire.JSON.convertValue(tool.inputSchema(),Map.class));
            }
            var result=client.callTool(new McpSchema.CallToolRequest("resolve_symbol",QUERY));
            assertTrue(result.isError());
            assertEquals("CANCELLED",code(result));
            assertFalse(threads.get().toLowerCase().contains("eventloop"),"tool ran on a Netty event loop: "+threads.get());
        }
    }

    /** Four calls run, two wait, the next is refused at once; a failing tool frees its slot. */
    @Test void concurrentCallsAreBounded() throws Exception {
        var entered=new CountDownLatch(4);
        var release=new CountDownLatch(1);
        int port=freePort();
        try(var server=McpApplication.start(McpApplication.Settings.loopback(port),(name,q)-> {
                entered.countDown();
                try { release.await(10,TimeUnit.SECONDS); }catch(InterruptedException e) { Thread.currentThread().interrupt(); }
                return ReadTools.error(name,q,"CANCELLED");
            });
            var client=client(port);
            var workers=Executors.newVirtualThreadPerTaskExecutor()) {
            client.initialize();
            var calls=new ArrayList<Future<?>>();
            try {
                for(int i=0;i<4;i++)calls.add(workers.submit(()->client.callTool(new McpSchema.CallToolRequest("resolve_symbol",QUERY))));
                assertTrue(entered.await(5,TimeUnit.SECONDS));
                for(int i=0;i<2;i++)calls.add(workers.submit(()->client.callTool(new McpSchema.CallToolRequest("resolve_symbol",QUERY))));
                long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
                while(server.waitingAdmissions()!=2 && System.nanoTime()<end)Thread.onSpinWait();
                assertEquals(2,server.waitingAdmissions());
                assertEquals("WORK_LIMIT",code(client.callTool(new McpSchema.CallToolRequest("resolve_symbol",QUERY))));
            } finally { release.countDown(); }
            for(var call:calls)call.get(10,TimeUnit.SECONDS);
        }
    }

    @Test void failingToolReturnsInternalErrorAndFreesItsSlot() throws Exception {
        var calls=new AtomicInteger();
        int port=freePort();
        try(var server=McpApplication.start(McpApplication.Settings.loopback(port),(name,q)-> {
                calls.incrementAndGet();
                throw new IllegalStateException("test");
            });
            var client=client(port)) {
            client.initialize();
            for(int i=0;i<8;i++)assertEquals("INTERNAL_ERROR",code(client.callTool(new McpSchema.CallToolRequest("resolve_symbol",QUERY))));
            assertEquals(8,calls.get());
        }
    }

    /** Listening on every address still refuses a request that names another host. */
    @Test void wrongHostIsRefusedOnAnyAddress() throws Exception {
        int port=freePort();
        try(var server=McpApplication.start(new McpApplication.Settings("0.0.0.0",port,false),(name,q)->ReadTools.error(name,q,"CANCELLED"));
            var client=client(port)) {
            client.initialize();
            assertEquals(421,status(port,"GET","/mcp","evil.invalid",""));
        }
    }

    @Test void foreignOriginIsRefused() throws Exception {
        int port=freePort();
        String list="{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}";
        try(var server=McpApplication.start(McpApplication.Settings.loopback(port),(name,q)->ReadTools.error(name,q,"CANCELLED"))) {
            String host="127.0.0.1:"+port;
            assertEquals(403,status(port,"POST","/mcp",host,list,"http://evil.invalid"));
            assertEquals(403,status(port,"POST","/mcp",host,list,"http://127.0.0.1:"+(port+1)));
            assertEquals(200,status(port,"POST","/mcp",host,list,"http://localhost:"+port));
            assertEquals(200,status(port,"POST","/mcp",host,list,null));
        }
    }

    @Test void malformedRequestsAreRefused() throws Exception {
        int port=freePort();
        String host="127.0.0.1:"+port;
        String init="\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2025-06-18\",\"capabilities\":{},\"clientInfo\":{\"name\":\"t\",\"version\":\"1\"}}";
        try(var server=McpApplication.start(McpApplication.Settings.loopback(port),(name,q)->ReadTools.error(name,q,"CANCELLED"))) {
            assertEquals(200,status(port,"POST","/mcp",host,"{"+init+"}"));
            assertEquals(400,status(port,"POST","/mcp",host,"{"+init+"} {}"),"trailing data");
            assertEquals(400,status(port,"POST","/mcp",host,"{\"method\":\"tools/list\","+init+"}"),"repeated field name");
            assertEquals(400,status(port,"POST","/mcp",host,"{\"jsonrpc\":\"2.0\",\"id\":\""+"x".repeat(5000)+"\",\"method\":\"initialize\",\"params\":{}}"),"long request ID");
            assertEquals(413,statusForDeclaredLength(port,host,8*1024*1024+1),"oversized body");
        }
    }

    /** Probes name the pod address, so /health answers any host; it follows readiness and is not logged. */
    @Test void healthFollowsReadiness() throws Exception {
        var ready=new AtomicBoolean(true);
        int port=freePort();
        String podHost="10.128.4.17:"+port;
        try(var server=McpApplication.start(McpApplication.Settings.loopback(port),readiness(ready::get))) {
            assertEquals(200,status(port,"GET","/health",podHost,""));
            ready.set(false);
            assertEquals(503,status(port,"GET","/health",podHost,""));
        }
        int other=freePort();
        try(var server=McpApplication.start(McpApplication.Settings.loopback(other),readiness(()-> { throw new IllegalStateException("SERVICE_CLOSED"); }))) {
            assertEquals(503,status(other,"GET","/health","10.128.4.17:"+other,""));
        }
        assertTrue(lines().isEmpty(),"health checks are not logged: "+lines());
    }

    /** One line per tool call with outcome, time and size but never the arguments; refused requests get a line too. */
    @Test void toolCallsAndRefusedRequestsAreLogged() throws Exception {
        int port=freePort();
        try(var server=McpApplication.start(McpApplication.Settings.loopback(port),(name,q)->ReadTools.error(name,q,"CANCELLED"));
            var client=client(port)) {
            client.initialize();
            client.callTool(new McpSchema.CallToolRequest("resolve_symbol",QUERY));
            assertEquals(421,status(port,"GET","/mcp","evil.invalid",""));
        }
        var tool=lines().stream().filter(l->l.contains(" mcp ")).toList();
        assertEquals(1,tool.size(),lines().toString());
        assertTrue(tool.getFirst().matches("\\S+ mcp transport=http tool=resolve_symbol outcome=CANCELLED ms=\\d+ bytes=\\d+"),tool.getFirst());
        assertFalse(tool.getFirst().contains("SecretWidget"));
        assertTrue(lines().stream().anyMatch(l->l.matches("\\S+ http status=421 method=GET path=/mcp host=evil\\.invalid")),lines().toString());
    }

    @Test void takenPortFailsInsteadOfWaiting() throws Exception {
        try(var taken=new ServerSocket(0,1,java.net.InetAddress.getLoopbackAddress())) {
            assertThrows(RuntimeException.class,()->McpApplication.start(McpApplication.Settings.loopback(taken.getLocalPort()),(name,q)->ReadTools.error(name,q,"CANCELLED")));
        }
    }

    @Test void requestTextIsKeptToOneLine() {
        assertEquals("a?b?c",RequestLogLines.clean("a b\nc"));
        assertEquals("-",RequestLogLines.clean(null));
        assertEquals("x".repeat(120)+"...",RequestLogLines.clean("x".repeat(500)));
    }

    private List<String> lines() { return log.list.stream().map(ILoggingEvent::getFormattedMessage).toList(); }

    private static ToolDispatcher readiness(java.util.function.BooleanSupplier ready) {
        return new ToolDispatcher() {
            @Override public Map<String,Object> call(String tool,Map<String,Object> arguments) { return ReadTools.error(tool,arguments,"CANCELLED"); }
            @Override public boolean ready() { return ready.getAsBoolean(); }
        };
    }

    private static McpSyncClient client(int port) {
        var transport=HttpClientStreamableHttpTransport.builder("http://127.0.0.1:"+port).endpoint("/mcp").build();
        return McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build();
    }

    private static String code(McpSchema.CallToolResult result) {
        return Wire.JSON.valueToTree(result.structuredContent()).path("error").path("code").asText();
    }

    private static int freePort() throws Exception { try(var socket=new ServerSocket(0)) { return socket.getLocalPort(); } }

    /** Java's HTTP client reads an answer the server sends before it has read the whole body. */
    private static int statusForDeclaredLength(int port,String host,int length) throws Exception {
        var request=java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://"+host+"/mcp"))
            .header("Content-Type","application/json")
            .POST(java.net.http.HttpRequest.BodyPublishers.ofByteArray(new byte[length]))
            .build();
        return java.net.http.HttpClient.newHttpClient().send(request,java.net.http.HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    /** Raw HTTP, because java.net.http does not let a caller set the Host header. */
    private static int status(int port,String method,String path,String host,String body) throws Exception {
        return status(port,method,path,host,body,null);
    }

    private static int status(int port,String method,String path,String host,String body,String origin) throws Exception {
        byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
        try(var socket=new Socket("127.0.0.1",port)) {
            socket.setSoTimeout(10_000);
            String head=method+" "+path+" HTTP/1.1\r\nHost: "+host+"\r\n"+(origin==null?"":"Origin: "+origin+"\r\n")+"Content-Type: application/json\r\n"
                +"Accept: application/json, text/event-stream\r\nContent-Length: "+bytes.length+"\r\nConnection: close\r\n\r\n";
            var out=socket.getOutputStream();
            out.write(head.getBytes(StandardCharsets.ISO_8859_1));
            out.write(bytes);
            String response=new String(socket.getInputStream().readNBytes(64),StandardCharsets.ISO_8859_1);
            return Integer.parseInt(response.substring(9,12));
        }
    }
}
