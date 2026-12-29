package com.grioteproject.ai.intelligence.llm.adapter;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("griote.llm")
public record LlmProperties(
        @DefaultValue("offline") Provider provider,
        String baseUrl,
        String apiKey,
        String model,
        @DefaultValue("5s") Duration connectTimeout,
        @DefaultValue("30s") Duration firstTokenTimeout,
        @DefaultValue("true") boolean includeUsage) {

    public enum Provider {
        OFFLINE,
        OPENAI_COMPATIBLE
    }

    public void requireComplete() {
        if (provider == Provider.OPENAI_COMPATIBLE && (isBlank(baseUrl) || isBlank(model))) {
            throw new IllegalStateException("griote.llm: openai-compatible needs base-url and model");
        }
    }

    boolean hasApiKey() {
        return !isBlank(apiKey);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
