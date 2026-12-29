package com.grioteproject.ai.intelligence.llm;

import java.util.List;

public record LlmRequest(List<LlmMessage> messages, int maxOutputTokens, double temperature) {

    public LlmRequest {
        messages = List.copyOf(messages);
        if (messages.isEmpty()) {
            throw new IllegalArgumentException("a request has at least one message");
        }
        if (maxOutputTokens < 1) {
            throw new IllegalArgumentException("maxOutputTokens is positive");
        }
    }

    public LlmRequest followedBy(LlmMessage... more) {
        List<LlmMessage> all = new java.util.ArrayList<>(messages);
        all.addAll(List.of(more));
        return new LlmRequest(all, maxOutputTokens, temperature);
    }
}
