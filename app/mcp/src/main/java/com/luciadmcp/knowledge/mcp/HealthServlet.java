package com.luciadmcp.knowledge.mcp;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.function.BooleanSupplier;

/**
 * {@code GET /health} for container probes: 200 while a validated build can serve tool calls, 503 when it cannot.
 * It has no host check, because probes name the pod address, and it tells nothing about the index or the requester.
 */
final class HealthServlet extends HttpServlet {
    private static final byte[] UP="{\"status\":\"UP\"}".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] DOWN="{\"status\":\"DOWN\"}".getBytes(StandardCharsets.US_ASCII);
    private final transient BooleanSupplier ready;

    HealthServlet(BooleanSupplier ready) { this.ready=ready; }

    @Override protected void doGet(HttpServletRequest request,HttpServletResponse response) throws IOException {
        boolean up;
        try { up=ready.getAsBoolean(); }
        catch(RuntimeException e) { up=false; }
        response.setStatus(up?HttpServletResponse.SC_OK:HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        response.setContentType("application/json");
        response.setHeader("Cache-Control","no-store");
        byte[] body=up?UP:DOWN;
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
    }
}
