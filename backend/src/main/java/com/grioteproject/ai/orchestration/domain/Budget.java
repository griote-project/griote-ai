package com.grioteproject.ai.orchestration.domain;

/** The limits of one answer (dossier, section 11: cost). */
public record Budget(int maxQuestionChars, int historyTokenBudget, int maxOutputTokens, double temperature,
                     int maxAttempts, int retrievalLimit) {

    public Budget {
        if (maxQuestionChars < 1 || historyTokenBudget < 0 || maxOutputTokens < 1 || maxAttempts < 1 || retrievalLimit < 0) {
            throw new IllegalArgumentException("invalid budget");
        }
        if (temperature < 0 || temperature > 2) {
            throw new IllegalArgumentException("temperature is between 0 and 2");
        }
    }
}
