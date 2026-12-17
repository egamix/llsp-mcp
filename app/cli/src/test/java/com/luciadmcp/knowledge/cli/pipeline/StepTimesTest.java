package com.luciadmcp.knowledge.cli.pipeline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.luciadmcp.knowledge.cli.IngestArguments;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StepTimesTest {

    @Test
    void reportListsEveryStageWithItsTime(@TempDir Path tmp) throws Exception {
        IngestArguments args = PipelineTestSupport.argsIn(tmp);
        List<Stage> stages = PipelineTestSupport.recordingStages(new ArrayList<>());
        PipelineResult result = new IngestPipelineRunner(stages, FailurePolicy.FAIL_FAST).runToResult(args);

        JsonNode times = times(args, result);
        List<String> names = names(times);
        assertEquals("read inputs", names.getFirst());
        for (PipelineStage stage : PipelineStage.values()) assertTrue(names.contains(stage.name()), stage.name());
        long sum = 0;
        for (JsonNode step : times.get("steps")) {
            assertTrue(step.get("millis").asLong() >= 0);
            assertFalse(step.has("skipped"));
            if (!step.get("step").asText().contains(": ")) sum += step.get("millis").asLong();
        }
        assertTrue(sum <= times.get("totalMillis").asLong(), "steps " + sum + " > total " + times.get("totalMillis"));
    }

    @Test
    void resumedStagesAreListedAsSkipped(@TempDir Path tmp) throws Exception {
        IngestArguments args = PipelineTestSupport.argsIn(tmp);
        List<Stage> crashing = PipelineTestSupport.recordingStages(new ArrayList<>());
        PipelineTestSupport.injectCrash(crashing, PipelineStage.LEXICAL_INDEX, new ArrayList<>());
        assertThrows(RuntimeException.class, () -> new IngestPipelineRunner(crashing, FailurePolicy.FAIL_FAST).runToResult(args));

        PipelineResult result = new IngestPipelineRunner(PipelineTestSupport.recordingStages(new ArrayList<>()), FailurePolicy.FAIL_FAST)
                .runToResult(args);

        JsonNode times = times(args, result);
        for (JsonNode step : times.get("steps")) {
            String name = step.get("step").asText();
            boolean done = name.equals("CATALOG") || name.equals("RELATIONSHIPS") || name.equals("EXAMPLES_WORKFLOWS");
            assertEquals(done, step.has("skipped"), name);
            if (done) {
                assertEquals("SKIPPED_ON_RESUME", step.get("skipped").asText());
                assertEquals(0, step.get("millis").asLong());
            }
        }
    }

    @Test
    void aStepIsTimedEvenWhenItFails() {
        var times = new StepTimes();
        assertThrows(IllegalStateException.class, () -> times.time("broken", () -> { throw new IllegalStateException("x"); }));
        assertEquals(List.of("broken"), times.steps().stream().map(StepTimes.Step::name).toList());
        times.restart();
        assertTrue(times.steps().isEmpty());
    }

    private static JsonNode times(IngestArguments args, PipelineResult result) throws Exception {
        Path file = args.out().resolve(result.manifest().buildId()).resolve(IngestPipelineRunner.TIMES_FILE);
        JsonNode times = new ObjectMapper().readTree(file.toFile());
        assertTrue(times.has("totalMillis") && times.has("steps"), "times file has a total and steps");
        return times;
    }

    private static List<String> names(JsonNode times) {
        var names = new ArrayList<String>();
        times.get("steps").forEach(s -> names.add(s.get("step").asText()));
        return names;
    }
}
