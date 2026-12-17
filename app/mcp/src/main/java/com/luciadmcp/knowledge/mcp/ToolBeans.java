package com.luciadmcp.knowledge.mcp;

import io.micronaut.context.annotation.Factory;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

/** The six read tools as beans, in the order clients list them. */
@Factory
final class ToolBeans {
    private final ToolCalls calls;

    ToolBeans(ToolCalls calls) { this.calls=calls; }

    @Singleton @Named("search_knowledge") ReadTool searchKnowledge() { return calls.tool("search_knowledge"); }
    @Singleton @Named("resolve_symbol") ReadTool resolveSymbol() { return calls.tool("resolve_symbol"); }
    @Singleton @Named("get_record") ReadTool getRecord() { return calls.tool("get_record"); }
    @Singleton @Named("get_relationships") ReadTool getRelationships() { return calls.tool("get_relationships"); }
    @Singleton @Named("check_symbols") ReadTool checkSymbols() { return calls.tool("check_symbols"); }
    @Singleton @Named("index_status") ReadTool indexStatus() { return calls.tool("index_status"); }
}
