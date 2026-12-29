package com.grioteproject.ai.intelligence.validation;

import java.util.List;

public record Verdict(List<Violation> violations) {

    public Verdict {
        violations = List.copyOf(violations);
    }

    public static Verdict conform() {
        return new Verdict(List.of());
    }

    public boolean isConform() {
        return violations.isEmpty();
    }
}
