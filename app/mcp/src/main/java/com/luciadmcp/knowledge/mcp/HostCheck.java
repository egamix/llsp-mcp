package com.luciadmcp.knowledge.mcp;

import io.micronaut.context.annotation.Value;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.RequestFilter;
import io.micronaut.http.annotation.ServerFilter;
import java.util.List;

/** Refuses MCP requests that name a host not in {@code luciad.allowed-hosts} (421), against DNS rebinding. */
@ServerFilter(McpApplication.MCP_PATH)
final class HostCheck {
    private final List<String> allowedHosts;

    HostCheck(@Value("${luciad.allowed-hosts}") List<String> allowedHosts) { this.allowedHosts=allowedHosts; }

    @RequestFilter
    @Nullable HttpResponse<?> check(HttpRequest<?> request) {
        String host=request.getHeaders().get("Host");
        return host!=null && allowedHosts.contains(host)?null:HttpResponse.status(HttpStatus.MISDIRECTED_REQUEST);
    }
}
