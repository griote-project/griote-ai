package com.grioteproject.ai.orchestration;

public enum Outcome {
    ANSWERED,
    /** Stopped at the input check: the model was not called. */
    REFUSED_INPUT,
    /** Every attempt failed validation: a reasoned refusal is given instead. */
    REFUSED_OUTPUT,
    STOPPED,
    FAILED
}
