package com.grioteproject.ai.intelligence.llm;

public record LlmCompletion(String text, String model, TokenUsage usage, FinishReason finishReason) {
}
