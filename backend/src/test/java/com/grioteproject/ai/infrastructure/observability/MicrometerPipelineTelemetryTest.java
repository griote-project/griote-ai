package com.grioteproject.ai.infrastructure.observability;

import static org.assertj.core.api.Assertions.assertThat;

import com.grioteproject.ai.orchestration.AnswerTrace;
import com.grioteproject.ai.orchestration.Outcome;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MicrometerPipelineTelemetryTest {

    final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    final MicrometerPipelineTelemetry telemetry = new MicrometerPipelineTelemetry(registry, new ModelPrice(1.0, 2.0));

    static AnswerTrace trace(Outcome outcome, String model, String retrieval, Long firstToken, List<String> violations) {
        return new AnswerTrace("corr", outcome, "LITERATURE", model, "p@v1", retrieval, List.of(), 1 + violations.size(),
                violations, 900, firstToken, 120, 40, false, 0, 0);
    }

    @Test
    @DisplayName("records the time to first token per model")
    void firstToken() {
        telemetry.answerCompleted(trace(Outcome.ANSWERED, "qwen3:8b", "UNAVAILABLE", 350L, List.of()));

        assertThat(registry.get("griote.ai.answer.first_token").tag("model", "qwen3:8b").timer().totalTime(TimeUnit.MILLISECONDS))
                .isEqualTo(350);
    }

    @Test
    @DisplayName("counts answers by retrieval status, so answers without sources show")
    void answersWithoutSources() {
        telemetry.answerCompleted(trace(Outcome.ANSWERED, "m", "UNAVAILABLE", 10L, List.of()));
        telemetry.answerCompleted(trace(Outcome.ANSWERED, "m", "FOUND", 10L, List.of()));

        assertThat(registry.get("griote.ai.answers").tag("retrieval", "UNAVAILABLE").counter().count()).isEqualTo(1);
        assertThat(registry.get("griote.ai.answers").tag("retrieval", "FOUND").counter().count()).isEqualTo(1);
    }

    @Test
    @DisplayName("counts validation violations by code, and tokens by direction")
    void violationsAndTokens() {
        telemetry.answerCompleted(trace(Outcome.REFUSED_OUTPUT, "m", "SKIPPED", 10L, List.of("UNKNOWN_CITATION", "PROMPT_LEAK")));

        assertThat(registry.get("griote.ai.validation.violations").tag("code", "PROMPT_LEAK").counter().count()).isEqualTo(1);
        assertThat(registry.get("griote.ai.tokens").tag("direction", "in").counter().count()).isEqualTo(120);
        assertThat(registry.get("griote.ai.tokens").tag("direction", "out").counter().count()).isEqualTo(40);
    }

    @Test
    @DisplayName("records no first token and tags no model when nothing was generated")
    void refusedInput() {
        telemetry.answerCompleted(trace(Outcome.REFUSED_INPUT, null, "SKIPPED", null, List.of()));

        assertThat(registry.find("griote.ai.answer.first_token").timer()).isNull();
        assertThat(registry.get("griote.ai.answers").tag("outcome", "REFUSED_INPUT").counter().count()).isEqualTo(1);
        assertThat(registry.get("griote.ai.answer").tag("model", "none").timer().count()).isEqualTo(1);
    }
}
