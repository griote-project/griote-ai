package com.grioteproject.ai.intelligence.llm;

/** {@code estimated} is true when the provider gave no count and it was computed locally. */
public record TokenUsage(int input, int output, boolean estimated) {
}
