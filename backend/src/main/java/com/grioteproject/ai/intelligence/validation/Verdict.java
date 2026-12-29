package com.grioteproject.ai.intelligence.validation;

import java.util.List;
import java.util.Objects;

public record Verdict(List<Violation> violations, CitationReport citations) {

    public Verdict {
        violations = List.copyOf(violations);
        Objects.requireNonNull(citations, "citations");
    }

    public Verdict(List<Violation> violations) {
        this(violations, CitationReport.NONE);
    }

    public static Verdict conform() {
        return new Verdict(List.of());
    }

    public boolean isConform() {
        return violations.isEmpty();
    }
}
