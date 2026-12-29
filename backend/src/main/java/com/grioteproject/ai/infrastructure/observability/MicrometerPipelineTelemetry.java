package com.grioteproject.ai.infrastructure.observability;

import com.grioteproject.ai.orchestration.Outcome;
import com.grioteproject.ai.orchestration.PipelineTelemetry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import org.springframework.stereotype.Component;

/** Exposed on /actuator/prometheus; the AI indicators of the dossier, section 12, start here. */
@Component
class MicrometerPipelineTelemetry implements PipelineTelemetry {

    private final MeterRegistry registry;

    MicrometerPipelineTelemetry(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void stepCompleted(String step, Duration duration) {
        Timer.builder("griote.ai.pipeline.step").tag("step", step).publishPercentileHistogram().register(registry).record(duration);
    }

    @Override
    public void answerCompleted(Outcome outcome, Duration duration, int attempts) {
        Timer.builder("griote.ai.answer").tag("outcome", outcome.name()).publishPercentileHistogram().register(registry).record(duration);
        Counter.builder("griote.ai.answers").tag("outcome", outcome.name()).register(registry).increment();
        DistributionSummary.builder("griote.ai.answer.attempts").register(registry).record(attempts);
    }
}
