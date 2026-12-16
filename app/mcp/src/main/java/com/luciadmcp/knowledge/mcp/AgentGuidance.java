package com.luciadmcp.knowledge.mcp;

/** Shared initialization guidance for both supported MCP transports. */
final class AgentGuidance {
    private AgentGuidance() { }

    static final String INSTRUCTIONS = """
        Use contractVersion "read-tools/5" (or leave it out): short record IDs, readable symbol names, no repeated or default fields. Retrieve Luciad evidence with search_knowledge, resolve_symbol for exact APIs, get_record for documents and sample code, get_relationships for graph links, check_symbols to verify API names, and index_status for the served SDK/build. Verify generated code with the SDK when available.

        Preserve returned citations: record IDs, actual source SDK/build, relative paths and existing anchors; never invent anchors or claim a path is an accessible URL. Honor ambiguity, unresolved symbols, missing records, partial coverage, truncation and errors. Missing evidence is not proof an API does not exist. If tools/service are unavailable, report that limitation rather than inventing Luciad-specific API details from memory; ordinary general programming knowledge remains usable.

        sourceSdkVersion and buildId are explicit restrictive source filters. targetSdkVersion is optional context: a target/source mismatch never blocks retrieval or creates an automatic warning. Use actual-source evidence normally; only concrete cited target-relevant change evidence supports a specific compatibility notice. Source proof is not compilation or runtime verification. These instructions guide agent behavior; they do not mechanically guarantee obedience.

        Before writing code, search_knowledge how to work correctly in each SDK area the code changes (models, threads, layers and views, controllers, add-on lifecycle, workspaces) and follow the rules returned.
        After the last edit, check_symbols every Luciad import and member taken from the finished files, not from a list made before writing, and follow the usageRules and the classRules of each name's ruleClasses.
        """;

    static String description(String name) {
        return switch (name) {
            case "search_knowledge" -> "Find relevant documentation, samples and reviewed explanations by query: describe the task in your own words or give exact names. Matches meaning as well as keywords when the build has vectors; mode LEXICAL is keyword-only, mode BROWSE with an empty query lists records. Returns record IDs, snippets and actual-source citations for follow-up get_record; the first five hits also list linked records such as samples using the API, guide sections and explanations. Include contractVersion read-tools/5; source SDK/build filters are restrictive, target SDK is context only.";
            case "resolve_symbol" -> "Resolve a Luciad type or member to exact source symbols and overload candidates before generating API calls. Preserve EXACT, AMBIGUOUS and unresolved evidence; fetch selected record IDs with get_record. Include contractVersion read-tools/5; target SDK does not restrict source evidence.";
            case "get_record" -> "Fetch saved documentation for returned recordIds, optionally bounded sections and includeContent, to ground Luciad answers/code. Preserve per-ID missing/size outcomes, source citations and partial coverage. Include contractVersion read-tools/5; this tool does not compile or execute code.";
            case "get_relationships" -> "Navigate the SDK graph from a canonical key, record ID or symbol name. To find sample code using an API, use direction IN and types USES_TYPE, CONSTRUCTS or CALLS. Use family CONTEXTUAL from APIs, official sample descriptions, Java examples or approved explanations. DESCRIBES_SAMPLE and RELATED_EXPLANATION lead OUT from the official description and IN from the linked Java example or explanation. APPLICATION_FILE leads OUT from a sample card to the files of its application and IN from a file to its card. IDEA_MEMBER and IDEA_PICTURE lead OUT from an idea to the guide sections, samples and picture pages of its group, and IN from those to the idea. IDEA_NARROWER leads OUT from a topic down to its ideas and IN up to the topic; IDEA_RELATED leads OUT across to a related idea; IN from an idea it lists the cited relation claims that say how the two are used together. Follow the returned record IDs with get_record. DIRECT by default. Include contractVersion read-tools/5.";
            case "check_symbols" -> "Verify up to 50 Luciad type/member names at once, e.g. every API used in generated code. Returns per-name EXACT, AMBIGUOUS (with candidate record IDs) or UNKNOWN_IN_SCOPE in the actual source SDK. Unknown is not proof of absence in other versions. Include contractVersion read-tools/5.";
            case "index_status" -> "Report the served source SDK version, build ID, capabilities, ingestion coverage counts and contract versions. Call once to learn which Luciad version answers come from. Include contractVersion read-tools/5.";
            default -> throw new IllegalArgumentException("Unknown read tool: " + name);
        };
    }
}
