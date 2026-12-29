package com.grioteproject.ai.orchestration.domain;

/** {@code reason} is French, shown to the user when the question is refused. */
public record GuardDecision(boolean accepted, String reason) {

    public static GuardDecision accept() {
        return new GuardDecision(true, null);
    }

    public static GuardDecision refuse(String reason) {
        return new GuardDecision(false, reason);
    }
}
