package com.luciadmcp.knowledge.mcp;

import io.micronaut.health.HealthStatus;
import io.micronaut.management.health.indicator.AbstractHealthIndicator;
import jakarta.inject.Singleton;

/** {@code GET /health} reports DOWN (503) when no validated build can serve tool calls. */
@Singleton
final class BuildHealth extends AbstractHealthIndicator<String> {
    private final ToolDispatcher dispatcher;

    BuildHealth(ToolDispatcher dispatcher) { this.dispatcher=dispatcher; }

    @Override protected String getName() { return "build"; }

    @Override protected String getHealthInformation() {
        boolean ready;
        try { ready=dispatcher.ready(); }
        catch(RuntimeException e) { ready=false; }
        healthStatus=ready?HealthStatus.UP:HealthStatus.DOWN;
        return null;
    }
}
