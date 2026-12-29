package com.grioteproject.ai.intelligence.validation;

import java.util.Objects;

/** {@code feedback} is French and addressed to the model, for the second attempt. */
public record Violation(Code code, String feedback) {

    public enum Code {
        EMPTY_ANSWER,
        UNKNOWN_CITATION,
        /** A quotation attributed to a source that the source does not contain. */
        MISQUOTED_SOURCE,
        PROMPT_LEAK
    }

    public Violation {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(feedback, "feedback");
    }
}
