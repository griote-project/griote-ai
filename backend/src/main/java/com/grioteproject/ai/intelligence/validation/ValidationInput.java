package com.grioteproject.ai.intelligence.validation;

/** {@code sourceCount}: how many documents the model was given; {@code canary}: the secret of the prompt. */
public record ValidationInput(String answer, int sourceCount, String canary) {
}
