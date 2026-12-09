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
    RELATED_EXPLANATION,
    /** From an approved idea to a guide section or sample in the 3.12 group it was written from. */
    IDEA_MEMBER,
    /** From an approved idea to the record that shows a picture of its 3.12 group. */
    IDEA_PICTURE;

    public boolean contextual() {
        return switch (this) {
            case EXPLAINS_API, CITES_SAMPLE, DESCRIBES_SAMPLE, RELATED_EXPLANATION, IDEA_MEMBER, IDEA_PICTURE -> true;
            default -> false;
        };
    }
}
