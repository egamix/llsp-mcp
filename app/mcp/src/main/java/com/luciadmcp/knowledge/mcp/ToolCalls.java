package com.luciadmcp.knowledge.mcp;

import io.micronaut.context.annotation.Value;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Singleton;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Builds a tool from its published schemas and runs its calls: a free slot first, then the dispatcher, then a log line. */
@Singleton
final class ToolCalls implements AutoCloseable {
    private static final Logger REQUESTS=LoggerFactory.getLogger("luciad.requests");
    private final ToolAdmission admission=new ToolAdmission();
    private final ToolDispatcher dispatcher;
    private final String transport;

    ToolCalls(ToolDispatcher dispatcher,@Value("${micronaut.mcp.server.transport:HTTP}") String transport) {
        this.dispatcher=dispatcher;
        this.transport=transport.toLowerCase(Locale.ROOT);
    }

    ReadTool tool(String name) {
        var definition=McpSchema.Tool.builder()
            .name(name)
            .title(name)
            .description(AgentGuidance.description(name))
            .inputSchema(Wire.schemaMap(name+".request"))
            .outputSchema(Wire.advertisedSchemaMap(name+".response"))
            .annotations(new McpSchema.ToolAnnotations(name,true,false,true,false,false))
            .build();
        return new ReadTool(definition,arguments->call(name,arguments));
    }

    int waitingAdmissions() { return admission.waiting(); }

    private McpSchema.CallToolResult call(String name,Map<String,Object> arguments) {
        long start=System.nanoTime();
        Map<String,Object> result=run(name,arguments);
        byte[] body=Wire.bytes(result);
        REQUESTS.info(RequestLogLines.tool(transport,name,result,start,body.length));
        return McpSchema.CallToolResult.builder()
            .addTextContent(new String(body,StandardCharsets.UTF_8))
            .structuredContent(result)
            .isError(result.get("error")!=null)
            .build();
    }

    /** A full queue or any exception becomes an error result. */
    private Map<String,Object> run(String name,Map<String,Object> arguments) {
        var outcome=admission.acquire();
        if(outcome!=ToolAdmission.Outcome.ADMITTED)return ReadTools.error(name,arguments,outcome.name());
        try { return dispatcher.call(name,arguments); }
        catch(RuntimeException e) { return ReadTools.error(name,arguments,"INTERNAL_ERROR"); }
        finally { admission.release(); }
    }

    @PreDestroy @Override public void close() { admission.close(); }
}
