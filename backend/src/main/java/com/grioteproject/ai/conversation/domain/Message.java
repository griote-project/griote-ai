package com.grioteproject.ai.conversation.domain;

import com.grioteproject.ai.conversation.MessageRole;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Message(UUID id, UUID conversationId, MessageRole role, String content, Instant createdAt) {

    public static final int MAX_LENGTH = 32_000;

    public Message {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(conversationId, "conversationId");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(createdAt, "createdAt");
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("a message has content");
        }
        if (content.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("a message is at most " + MAX_LENGTH + " characters");
        }
    }
}
