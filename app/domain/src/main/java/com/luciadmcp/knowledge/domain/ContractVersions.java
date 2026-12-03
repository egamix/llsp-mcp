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
    public static final String INTERFACE = "read-tools/3";
    public static final String LEGACY_INTERFACE = "read-tools/2";
}
