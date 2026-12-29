package com.grioteproject.ai.infrastructure.observability;

import com.grioteproject.ai.orchestration.AnswerTrace;
import com.grioteproject.ai.orchestration.PipelineTelemetry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * The AI indicators of the dossier, section 12, on /actuator/prometheus. Each is a ratio or a
 * quantile of these meters:
 *
 * <ul>
 *   <li>time to first token, p95 per model: {@code griote_ai_answer_first_token_seconds}</li>
 *   <li>answers without sources: {@code griote_ai_answers_total} by {@code retrieval}
 *       (UNAVAILABLE and NO_MATCH over all but SKIPPED)</li>
 *   <li>validation rejection rate: {@code griote_ai_validation_violations_total} by {@code code}
 *       over {@code griote_ai_answers_total}</li>
 *   <li>share of verified citations: {@code griote_ai_citations_total} with {@code supported=true}
 *       over all</li>
 *   <li>cost: {@code griote_ai_tokens_total} by {@code direction} and {@code model}, and
 *       {@code griote_ai_cost_usd_total} at the configured price (zero for a self-hosted model);
 *       per conversation, the view {@code ops.conversation_usage}</li>
 * </ul>
 *
 * <p>Tags take values from closed sets (outcomes, statuses, codes, the configured model), never
 * from user input, so the number of series stays bounded.
 */
@Component
class MicrometerPipelineTelemetry implements PipelineTelemetry {

    private static final String NO_MODEL = "none";

    private final MeterRegistry registry;
    private final ModelPrice price;

    MicrometerPipelineTelemetry(MeterRegistry registry, ModelPrice price) {
        this.registry = registry;
        this.price = price;
    }

    @Override
    public void stepCompleted(String step, Duration duration) {
        Timer.builder("griote.ai.pipeline.step").tag("step", step).publishPercentileHistogram().register(registry).record(duration);
    }

    @Override
    public void answerCompleted(AnswerTrace trace) {
        String model = trace.model() == null ? NO_MODEL : trace.model();
        String outcome = trace.outcome().name();

        Timer.builder("griote.ai.answer").tag("outcome", outcome).tag("model", model)
                .publishPercentileHistogram().register(registry).record(Duration.ofMillis(trace.latencyMillis()));
        Counter.builder("griote.ai.answers").tag("outcome", outcome).tag("retrieval", trace.retrievalStatus())
                .register(registry).increment();
        DistributionSummary.builder("griote.ai.answer.attempts").register(registry).record(trace.attempts());

        if (trace.firstTokenMillis() != null) {
            Timer.builder("griote.ai.answer.first_token").tag("model", model)
                    .publishPercentileHistogram().register(registry).record(Duration.ofMillis(trace.firstTokenMillis()));
        }
        trace.violations().forEach(code ->
                Counter.builder("griote.ai.validation.violations").tag("code", code).register(registry).increment());
        tokens("in", model, trace.tokensEstimated(), trace.tokensIn());
        tokens("out", model, trace.tokensEstimated(), trace.tokensOut());
        if (trace.citations() > 0) {
            Counter.builder("griote.ai.citations").tag("supported", "true").register(registry).increment(trace.supportedCitations());
            Counter.builder("griote.ai.citations").tag("supported", "false").register(registry)
                    .increment(trace.citations() - trace.supportedCitations());
        }
        double cost = price.of(trace.tokensIn(), trace.tokensOut());
        if (cost > 0) {
            Counter.builder("griote.ai.cost").baseUnit("usd").tag("model", model).register(registry).increment(cost);
        }
    }

    private void tokens(String direction, String model, boolean estimated, int count) {
        if (count > 0) {
            Counter.builder("griote.ai.tokens").tag("direction", direction).tag("model", model)
                    .tag("estimated", Boolean.toString(estimated)).register(registry).increment(count);
        }
    }
}
