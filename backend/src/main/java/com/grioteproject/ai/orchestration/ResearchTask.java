package com.grioteproject.ai.orchestration;

import java.util.List;
import java.util.Objects;

/**
 * One question to answer. {@code history} is the conversation before it, oldest first;
 * {@code subject} identifies the user to the knowledge base, which filters by their rights.
 */
public record ResearchTask(String question, List<Turn> history, String subject, String correlationId) {

    public ResearchTask {
        Objects.requireNonNull(question, "question");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(correlationId, "correlationId");
        history = List.copyOf(history);
    }
}
