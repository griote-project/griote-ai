package com.grioteproject.ai.research;

import java.time.Duration;

/**
 * At most {@code maxQuestions} questions per user in any sliding {@code window}. Zero means no
 * limit. It is a soft limit: two questions sent at the same instant can both pass the last slot.
 */
public record QuestionQuota(int maxQuestions, Duration window) {

    public QuestionQuota {
        if (maxQuestions < 0) {
            throw new IllegalArgumentException("maxQuestions must be zero or positive");
        }
        if (window == null || window.isNegative() || window.isZero()) {
            throw new IllegalArgumentException("window must be positive");
        }
    }

    public boolean unlimited() {
        return maxQuestions == 0;
    }
}
