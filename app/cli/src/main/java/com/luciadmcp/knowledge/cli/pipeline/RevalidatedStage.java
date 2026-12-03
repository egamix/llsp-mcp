package com.luciadmcp.knowledge.cli.pipeline;

/** A stage whose completed output is checked before a resumed run skips it; a failed check runs it again. */
interface RevalidatedStage {
    boolean stillValid(BuildContext context);
}
