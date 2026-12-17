package com.luciadmcp.knowledge.mcp;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

class McpEndpointHealthAndLogTest {
    /** Probes name the pod address, so /health answers whatever host the request names, and it follows readiness. */
    @Test void healthFollowsReadinessForAnyHost() throws Exception {
        int port=freePort();var ready=new AtomicBoolean(true);var log=new ConcurrentLinkedQueue<String>();
        try(var endpoint=new McpEndpoint("127.0.0.1",port,false,(name,q)->ReadTools.error(name,q,"CANCELLED"),ready::get,log::add)) {
            endpoint.start();
            String up=get(port,"/health","10.128.4.17:"+port);
            assertTrue(up.startsWith("HTTP/1.1 200"),up);
            assertTrue(up.endsWith("{\"status\":\"UP\"}"),up);
            ready.set(false);
            String down=get(port,"/health","10.128.4.17:"+port);
            assertTrue(down.startsWith("HTTP/1.1 503"),down);
            assertTrue(down.endsWith("{\"status\":\"DOWN\"}"),down);
            assertTrue(log.isEmpty(),"health requests are not logged: "+log);
        }
    }

    @Test void failingReadinessCheckReportsDown() throws Exception {
        int port=freePort();
        try(var endpoint=new McpEndpoint("127.0.0.1",port,false,(name,q)->ReadTools.error(name,q,"CANCELLED"),
                ()-> { throw new IllegalStateException("SERVICE_CLOSED"); },line-> { })) {
            endpoint.start();
            assertTrue(get(port,"/health","localhost:"+port).startsWith("HTTP/1.1 503"));
        }
    }

    /** One line per tool call with outcome, time and size but no arguments; refused requests are logged too. */
    @Test void toolCallsAndRefusedRequestsAreLogged() throws Exception {
        int port=freePort();var log=new ConcurrentLinkedQueue<String>();
        try(var endpoint=new McpEndpoint("127.0.0.1",port,false,(name,q)->ReadTools.error(name,q,"CANCELLED"),()->true,log::add)) {
            endpoint.start();
            var transport=HttpClientStreamableHttpTransport.builder("http://127.0.0.1:"+port).endpoint("/mcp").build();
            try(var client=McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build()) {
                client.initialize();
                client.callTool(new McpSchema.CallToolRequest("resolve_symbol",Map.of("contractVersion","read-tools/5","symbol","SecretWidget")));
            }
            List<String> tools=log.stream().filter(l->l.contains(" mcp ")).toList();
            assertEquals(1,tools.size(),log.toString());
            String line=tools.get(0);
            assertTrue(line.matches("\\S+ mcp transport=http tool=resolve_symbol outcome=CANCELLED ms=\\d+ bytes=\\d+"),line);
            assertFalse(line.contains("SecretWidget"),line);

            assertTrue(get(port,"/mcp","evil.invalid").contains("421"));
            String refused=log.stream().filter(l->l.contains(" http ")).findFirst().orElseThrow(()->new AssertionError(log.toString()));
            assertTrue(refused.matches("\\S+ http status=421 method=GET path=/mcp host=evil\\.invalid ms=\\d+"),refused);
        }
    }

    @Test void requestTextIsKeptToOneLine() {
        assertEquals("a?b?c",RequestLogLines.clean("a b\nc"));
        assertEquals("-",RequestLogLines.clean(null));
        assertEquals("x".repeat(120)+"...",RequestLogLines.clean("x".repeat(500)));
    }

    private static int freePort() throws Exception { try(var socket=new ServerSocket(0)) { return socket.getLocalPort(); } }

    private static String get(int port,String path,String host) throws Exception {
        try(var socket=new Socket("127.0.0.1",port)) {
            socket.setSoTimeout(5000);
            socket.getOutputStream().write(("GET "+path+" HTTP/1.1\r\nHost: "+host+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
            return new String(socket.getInputStream().readAllBytes(),StandardCharsets.ISO_8859_1);
        }
    }
}
