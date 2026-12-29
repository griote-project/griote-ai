package com.grioteproject.ai.identity;

import java.util.Objects;
import java.util.UUID;

/** The person behind a request: Griote AI's own id, and the subject their identity provider gave them. */
public record CurrentUser(UUID id, String subject) {

    public CurrentUser {
        Objects.requireNonNull(id, "id");
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("subject is required");
        }
    }
}
