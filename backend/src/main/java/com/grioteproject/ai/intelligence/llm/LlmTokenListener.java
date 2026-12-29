package com.grioteproject.ai.intelligence.llm;

/** Receives the answer as it is generated, and can stop it. */
public interface LlmTokenListener {

    void onToken(String text);

    /** Checked between tokens: when true, the gateway stops reading and closes the stream. */
    default boolean cancelled() {
        return false;
    }
}
