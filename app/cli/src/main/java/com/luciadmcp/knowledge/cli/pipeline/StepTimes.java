package com.luciadmcp.knowledge.cli.pipeline;

import java.util.ArrayList;
import java.util.List;

/**
 * Wall time of each step of one ingest run, in the order the steps start, written next to the ingest report
 * ({@link IngestPipelineRunner#TIMES_FILE}). A step named
 * {@code "STAGE: part"} is a part of that stage and is also counted in the stage's own time. Times are not part of
 * any digest, identity or validation.
 */
final class StepTimes {
    record Step(String name, long millis, String skipped) { }

    private final List<Step> steps = new ArrayList<>();
    private long started = System.nanoTime();

    /** Starts a new run: forgets earlier steps and restarts the total. */
    synchronized void restart() {
        steps.clear();
        started = System.nanoTime();
    }

    void time(String name, Runnable body) {
        long start = System.nanoTime();
        try {
            body.run();
        } finally {
            add(new Step(name, (System.nanoTime() - start) / 1_000_000, null));
        }
    }

    /** A step that did not run in this run, with the reason (for example a stage reused from an earlier run). */
    synchronized void skipped(String name, String why) {
        steps.add(new Step(name, 0, why));
    }

    /** A step timed by the caller; {@code note} says why it did not run in full, or is null. */
    synchronized void add(String name, long millis, String note) {
        steps.add(new Step(name, millis, note));
    }

    private synchronized void add(Step step) {
        steps.add(step);
    }

    synchronized List<Step> steps() {
        return List.copyOf(steps);
    }

    synchronized long totalMillis() {
        return (System.nanoTime() - started) / 1_000_000;
    }

    /** {@code {"totalMillis": n, "steps": [{"step": "...", "millis": n}, ...]}} */
    synchronized String toJson() {
        var sb = new StringBuilder("{\"totalMillis\": ").append(totalMillis()).append(", \"steps\": [");
        for (int i = 0; i < steps.size(); i++) {
            var s = steps.get(i);
            sb.append(i == 0 ? "\n    " : ",\n    ").append("{\"step\": ").append(IngestionReport.quote(s.name()))
                    .append(", \"millis\": ").append(s.millis());
            if (s.skipped() != null) sb.append(", \"skipped\": ").append(IngestionReport.quote(s.skipped()));
            sb.append('}');
        }
        return sb.append(steps.isEmpty() ? "]}" : "\n]}").toString();
    }
}
