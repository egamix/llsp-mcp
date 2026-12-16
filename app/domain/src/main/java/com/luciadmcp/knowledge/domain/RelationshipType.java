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
    /** From a sample card to a file of the sample application it describes (Work Item 5.9, part F); the evidence names the file's role. */
    APPLICATION_FILE,
    RELATED_EXPLANATION,
    /** From an approved idea to a guide section or sample in the 3.12 group it was written from. */
    IDEA_MEMBER,
    /** From an approved idea to the record that shows a picture of its 3.12 group. */
    IDEA_PICTURE,
    /** From a topic to an idea or narrower topic directly under it (Story 3.14). */
    IDEA_NARROWER,
    /** From an idea or topic to another one, named by a cited relation claim (Story 3.14). */
    IDEA_RELATED;

    public boolean contextual() {
        return switch (this) {
            case EXPLAINS_API, CITES_SAMPLE, DESCRIBES_SAMPLE, APPLICATION_FILE, RELATED_EXPLANATION, IDEA_MEMBER, IDEA_PICTURE, IDEA_NARROWER, IDEA_RELATED -> true;
            default -> false;
        };
    }
}
