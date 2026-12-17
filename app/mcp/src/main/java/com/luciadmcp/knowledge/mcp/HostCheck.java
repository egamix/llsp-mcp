package com.luciadmcp.knowledge.mcp;

import io.micronaut.context.annotation.Value;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.RequestFilter;
import io.micronaut.http.annotation.ServerFilter;
import java.util.List;

/**
 * Against DNS rebinding and web pages in the user's browser: refuses MCP requests that name a host not in
 * {@code luciad.allowed-hosts} (421), or that come from a page whose origin is not in {@code luciad.allowed-origins}
 * (403). Requests without an {@code Origin} header (agents, command-line clients) pass the origin check.
 */
@ServerFilter(McpApplication.MCP_PATH)
final class HostCheck {
    private final List<String> allowedHosts;
    private final List<String> allowedOrigins;

    HostCheck(@Value("${luciad.allowed-hosts}") List<String> allowedHosts,
              @Value("${luciad.allowed-origins}") List<String> allowedOrigins) {
        this.allowedHosts=allowedHosts;
        this.allowedOrigins=allowedOrigins;
    }

    @RequestFilter
    @Nullable HttpResponse<?> check(HttpRequest<?> request) {
        String host=request.getHeaders().get("Host");
        if(host==null || !allowedHosts.contains(host))return HttpResponse.status(HttpStatus.MISDIRECTED_REQUEST);
        String origin=request.getHeaders().get("Origin");
        if(origin!=null && !allowedOrigins.contains(origin))return HttpResponse.status(HttpStatus.FORBIDDEN);
        return null;
    }
}
