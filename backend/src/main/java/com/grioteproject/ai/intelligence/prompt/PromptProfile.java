package com.grioteproject.ai.intelligence.prompt;

import java.util.Objects;

/**
 * A versioned system prompt (ADR-08). Its id is stored with every answer, so that any answer
 * can be traced back to the exact instructions it was produced with.
 */
public record PromptProfile(String name, String version, String template) {

    public PromptProfile {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(version, "version");
        if (template == null || template.isBlank()) {
            throw new IllegalArgumentException("a prompt profile has a template");
        }
    }

    public String id() {
        return name + "@" + version;
    }
}
