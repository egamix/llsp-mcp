package com.luciadmcp.knowledge.mcp;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.MutableHttpResponse;
import io.micronaut.http.annotation.ResponseFilter;
import io.micronaut.http.annotation.ServerFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** One log line per HTTP request refused before it reached a tool (status 400 or higher); health checks are not logged. */
@ServerFilter(ServerFilter.MATCH_ALL_PATTERN)
final class RefusedRequestLog {
    private static final Logger REQUESTS=LoggerFactory.getLogger("luciad.requests");

    @ResponseFilter
    void log(HttpRequest<?> request,MutableHttpResponse<?> response) {
        int status=response.code();
        if(status<400 || request.getPath().equals(McpApplication.HEALTH_PATH))return;
        REQUESTS.info(RequestLogLines.refused(status,request.getMethodName(),request.getPath(),request.getHeaders().get("Host")));
    }
}
