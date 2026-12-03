package com.luciadmcp.knowledge.domain;

/**
 * The fixed set of relationship-edge types in the knowledge graph.
 *
 * <p>SDK and contextual types are exposed as separate relationship families.
 */
public enum RelationshipType {
    EXTENDS_CLASS,
    EXTENDS_INTERFACE,
    IMPLEMENTS,
    IMPLEMENTED_BY,
    DIRECT_SUBCLASS,
    RETURN_TYPE,
    PARAMETER_TYPE,
    THROWS_TYPE,
    FIELD_TYPE,
    CONSTRUCTOR_PARAMETER_TYPE,
    OVERRIDES,
    SPECIFIED_BY,
    SEE_ALSO,
    USES_TYPE,
    CONSTRUCTS,
    CALLS,
    WORKFLOW_REQUIRES,
    EXPLAINS_API,
    CITES_SAMPLE,
    DESCRIBES_SAMPLE,
    RELATED_EXPLANATION;

    public boolean contextual() {
        return switch (this) {
            case EXPLAINS_API, CITES_SAMPLE, DESCRIBES_SAMPLE, RELATED_EXPLANATION -> true;
            default -> false;
        };
    }
}
