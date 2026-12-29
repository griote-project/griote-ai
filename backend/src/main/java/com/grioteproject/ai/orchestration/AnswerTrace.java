package com.grioteproject.ai.orchestration;

import java.util.List;

/**
 * How an answer was made: the traceability requirement of the dossier (section 11), one row of
 * ops.ai_trace. It holds no user text, so it can be logged and exported as is.
 *
 * <p>{@code firstTokenMillis} is null when no text was generated (refused input, unavailable model).
 * {@code citations} counts the citations of the delivered answer, {@code supportedCitations}
 * those whose passage supports the citing sentence.
 */
public record AnswerTrace(
        String correlationId,
        Outcome outcome,
        String intent,
        String model,
        String promptProfile,
        String retrievalStatus,
        List<String> sourceIds,
        int attempts,
        List<String> violations,
        long latencyMillis,
        Long firstTokenMillis,
        int tokensIn,
        int tokensOut,
        boolean tokensEstimated,
        int citations,
        int supportedCitations) {

    public AnswerTrace {
        sourceIds = List.copyOf(sourceIds);
        violations = List.copyOf(violations);
    }
}
