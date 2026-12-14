package com.luciadmcp.knowledge.domain;

/** Explicit rebuild-only contract versions. Technical ratification is recorded separately. */
public final class ContractVersions {
    private ContractVersions() {}
    public static final int SCHEMA = 5;
    public static final String IDENTITY = "identity/1";
    public static final String CONTENT = "content/2";
    public static final String RECIPE = "javadoc-lexical/5";
    public static final String RUNTIME = "catalog-runtime/5";
    public static final String PROFILE = "javadoc-lexical";
    public static final String INTERFACE = "read-tools/4";
    /** read-tools/4 with repeated and default values left out and short record IDs (Work Item 5.9). */
    public static final String COMPACT_INTERFACE = "read-tools/5";
    /** Adds contextual links and approved explanations; search stays keyword-only. */
    public static final String CONTEXTUAL_INTERFACE = "read-tools/3";
    public static final String LEGACY_INTERFACE = "read-tools/2";
    /** Interface value sealed into builds. Stays fixed while stored content is unchanged, so builds remain readable. */
    public static final String STORED_INTERFACE = "read-tools/3";
}
