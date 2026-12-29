package com.grioteproject.ai.intelligence.context;

/**
 * About four characters per token for English and French with BPE tokenizers. Good enough to
 * size budgets; the provider's own count is what ai_trace stores when it gives one.
 */
public final class TokenEstimator {

    static final int CHARACTERS_PER_TOKEN = 4;

    private TokenEstimator() {
    }

    public static int estimate(String text) {
        return text == null || text.isEmpty() ? 0 : (text.length() + CHARACTERS_PER_TOKEN - 1) / CHARACTERS_PER_TOKEN;
    }
}
