package com.grioteproject.ai.research;

import java.time.Duration;

/** The user asked as many questions as the quota allows in its window (dossier, section 11: cost). */
public class QuotaExceededException extends RuntimeException {

    private final int limit;
    private final Duration window;
    private final Duration retryAfter;

    public QuotaExceededException(int limit, Duration window, Duration retryAfter) {
        super("question quota reached");
        this.limit = limit;
        this.window = window;
        this.retryAfter = retryAfter;
    }

    public int limit() {
        return limit;
    }

    public Duration window() {
        return window;
    }

    /** Until the oldest question of the window leaves it. */
    public Duration retryAfter() {
        return retryAfter;
    }
}
