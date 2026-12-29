package com.grioteproject.ai.orchestration.config;

import com.grioteproject.ai.orchestration.domain.Budget;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("griote.orchestration")
record OrchestrationProperties(
        @DefaultValue("4000") int maxQuestionChars,
        @DefaultValue("3000") int historyTokenBudget,
        @DefaultValue("1200") int maxOutputTokens,
        @DefaultValue("0.2") double temperature,
        @DefaultValue("2") int maxAttempts,
        @DefaultValue("6") int retrievalLimit) {

    Budget budget() {
        return new Budget(maxQuestionChars, historyTokenBudget, maxOutputTokens, temperature, maxAttempts, retrievalLimit);
    }
}
