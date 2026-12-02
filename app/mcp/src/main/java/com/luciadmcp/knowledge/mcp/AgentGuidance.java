package com.luciadmcp.knowledge.mcp;

/** Shared initialization guidance for both supported MCP transports. */
final class AgentGuidance {
    private AgentGuidance() { }

    static final String INSTRUCTIONS = """
        Before making Luciad SDK claims or generating Luciad API calls, retrieve source evidence: search_knowledge to find knowledge, resolve_symbol when signature discovery or disambiguation is needed, batch get_record for saved documentation, get_relationships for supertypes, implementations, parameter/return types and related APIs, batch check_symbols (up to 50 names) to verify every Luciad name in generated code, index_status for the served SDK/build. Use contractVersion "read-tools/3" to access approved explanations. Existing clients can use "read-tools/2" for source records and the SDK graph. Generate grounded answers/code; compile/test externally when available and repair from retrieved evidence.

        Preserve returned citations: record IDs, actual source SDK/build, relative paths and existing anchors; never invent anchors or claim a path is an accessible URL. Honor ambiguity, unresolved symbols, missing records, partial coverage, truncation and errors. Missing evidence is not proof an API does not exist. If tools/service are unavailable, report that limitation rather than inventing Luciad-specific API details from memory; ordinary general programming knowledge remains usable.

        sourceSdkVersion and buildId are explicit restrictive source filters. targetSdkVersion is optional context: a target/source mismatch never blocks retrieval or creates an automatic warning. Use actual-source evidence normally; only concrete cited target-relevant change evidence supports a specific compatibility notice. Source proof is not compilation or runtime verification. These instructions guide agent behavior; they do not mechanically guarantee obedience.
        """;

    static String description(String name) {
        return switch (name) {
            case "search_knowledge" -> "Find relevant documentation, samples and reviewed explanations by query, or browse with mode BROWSE and an empty query. Returns record IDs, snippets and actual-source citations for follow-up get_record. Include contractVersion read-tools/3; source SDK/build filters are restrictive, target SDK is context only.";
            case "resolve_symbol" -> "Resolve a Luciad type or member to exact source symbols and overload candidates before generating API calls. Preserve EXACT, AMBIGUOUS and unresolved evidence; fetch selected record IDs with get_record. Include contractVersion read-tools/3; target SDK does not restrict source evidence.";
            case "get_record" -> "Fetch saved documentation for returned recordIds, optionally bounded sections and includeContent, to ground Luciad answers/code. Preserve per-ID missing/size outcomes, source citations and partial coverage. Include contractVersion read-tools/3; this tool does not compile or execute code.";
            case "get_relationships" -> "Navigate the documented SDK graph from a seed type or member (canonical key, record ID or symbol name): supertypes, implementations, subclasses, parameter/return/throws types, overrides and see-also. To find sample code using an API, seed it with direction IN and types USES_TYPE, CONSTRUCTS or CALLS; source IDs are example record IDs for get_record. Each reached node comes with a summary (record ID, kind, signature, first sentence, citation locator) so you can choose what to fetch without resolve_symbol/get_record per node. Use family CONTEXTUAL with direction IN from an API to find approved explanations, or direction OUT from an explanation to see exact API links and cited sample records. DIRECT by default. Include contractVersion read-tools/3.";
            case "check_symbols" -> "Verify up to 50 Luciad type/member names at once, e.g. every API used in generated code. Returns per-name EXACT, AMBIGUOUS (with candidate record IDs) or UNKNOWN_IN_SCOPE in the actual source SDK. Unknown is not proof of absence in other versions. Include contractVersion read-tools/3.";
            case "index_status" -> "Report the served source SDK version, build ID, capabilities, ingestion coverage counts and contract versions. Call once to learn which Luciad version answers come from. Include contractVersion read-tools/3.";
            default -> throw new IllegalArgumentException("Unknown read tool: " + name);
        };
    }
}
