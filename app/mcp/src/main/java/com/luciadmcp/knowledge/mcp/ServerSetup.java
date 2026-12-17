package com.luciadmcp.knowledge.mcp;

import io.micronaut.context.event.BeanCreatedEvent;
import io.micronaut.context.event.BeanCreatedEventListener;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpStatelessServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.inject.Singleton;
import java.util.Comparator;
import java.util.List;

/**
 * Hands the tool beans to the MCP server, with what the MCP module has no property for: agent instructions and our own
 * input checks (the tools check their requests themselves). HTTP runs the SDK's stateless server; stdio runs its
 * session server. There is no time limit on a tool call: the SDK's request timeout applies only to requests the
 * server sends to the client, which this server never does.
 */
final class ServerSetup {
    /** Set here because Micronaut decides capabilities before these listeners add the tools. */
    private static final McpSchema.ServerCapabilities CAPABILITIES=McpSchema.ServerCapabilities.builder().tools(false).build();

    private ServerSetup() {}

    /** Bean order is not defined; clients list the tools in the published order. */
    private static List<ReadTool> inPublishedOrder(List<ReadTool> tools) {
        return tools.stream().sorted(Comparator.comparingInt(tool->ReadTools.NAMES.indexOf(tool.definition().name()))).toList();
    }

    @Singleton
    static final class Http implements BeanCreatedEventListener<McpServer.StatelessSyncSpecification> {
        private final List<ReadTool> tools;

        Http(List<ReadTool> tools) { this.tools=inPublishedOrder(tools); }

        @Override public McpServer.StatelessSyncSpecification onCreated(BeanCreatedEvent<McpServer.StatelessSyncSpecification> event) {
            var specifications=tools.stream()
                .map(tool->new McpStatelessServerFeatures.SyncToolSpecification(tool.definition(),(context,request)->tool.call().apply(request.arguments())))
                .toList();
            return event.getBean()
                .capabilities(CAPABILITIES)
                .instructions(AgentGuidance.INSTRUCTIONS)
                .validateToolInputs(false)
                .tools(specifications);
        }
    }

    @Singleton
    static final class Stdio implements BeanCreatedEventListener<McpServer.SyncSpecification<?>> {
        private final List<ReadTool> tools;

        Stdio(List<ReadTool> tools) { this.tools=inPublishedOrder(tools); }

        @Override public McpServer.SyncSpecification<?> onCreated(BeanCreatedEvent<McpServer.SyncSpecification<?>> event) {
            var specifications=tools.stream()
                .map(tool->McpServerFeatures.SyncToolSpecification.builder()
                    .tool(tool.definition())
                    .callHandler((exchange,request)->tool.call().apply(request.arguments()))
                    .build())
                .toList();
            var specification=event.getBean();
            specification.capabilities(CAPABILITIES)
                .instructions(AgentGuidance.INSTRUCTIONS)
                .validateToolInputs(false)
                .tools(specifications);
            return specification;
        }
    }
}
