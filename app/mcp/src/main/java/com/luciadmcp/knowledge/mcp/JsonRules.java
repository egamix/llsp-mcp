package com.luciadmcp.knowledge.mcp;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.core.order.Ordered;
import io.micronaut.http.HttpMethod;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.ServerHttpRequest;
import io.micronaut.http.annotation.RequestFilter;
import io.micronaut.http.annotation.ServerFilter;
import java.util.concurrent.CompletableFuture;

/**
 * Our JSON rules for MCP requests, which Micronaut's JSON reading does not apply: no repeated field names, nothing
 * after the JSON value, and a request ID short enough to echo (400 otherwise). Runs after {@link HostCheck}.
 */
@ServerFilter(McpApplication.MCP_PATH)
final class JsonRules implements Ordered {
    private static final int MAX_ID_BYTES=4096;

    @RequestFilter
    CompletableFuture<@Nullable HttpResponse<?>> check(HttpRequest<?> request) {
        if(request.getMethod()!=HttpMethod.POST || !(request instanceof ServerHttpRequest<?> server))return CompletableFuture.completedFuture(null);
        return server.byteBody().split().buffer().thenApply(body-> {
            try(body) { return acceptable(body.toByteArray())?null:HttpResponse.badRequest(); }
        });
    }

    private static boolean acceptable(byte[] body) {
        try {
            var id=Wire.parse(body).path("id");
            return id.isMissingNode() || Wire.bytes(id).length<=MAX_ID_BYTES;
        } catch(RuntimeException e) { return false; }
    }

    @Override public int getOrder() { return 1; }
}
