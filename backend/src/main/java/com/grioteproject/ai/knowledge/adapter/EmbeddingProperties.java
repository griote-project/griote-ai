package com.grioteproject.ai.knowledge.adapter;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code queryInstruction} precedes each question before it is embedded: instruction-tuned
 * models such as Qwen3-Embedding expect one on queries and none on documents.
 */
@ConfigurationProperties("griote.embedding")
public record EmbeddingProperties(
        @DefaultValue("none") Provider provider,
        String baseUrl,
        String apiKey,
        String model,
        String queryInstruction,
        @DefaultValue("16") int batchSize,
        @DefaultValue("5s") Duration connectTimeout,
        @DefaultValue("60s") Duration requestTimeout) {

    public enum Provider {
        NONE,
        OPENAI_COMPATIBLE
    }
}
