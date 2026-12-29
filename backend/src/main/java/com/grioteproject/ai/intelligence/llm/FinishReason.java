package com.grioteproject.ai.intelligence.llm;

public enum FinishReason {
    STOP,
    /** The output budget ran out before the model finished. */
    LENGTH,
    CANCELLED,
    OTHER
}
