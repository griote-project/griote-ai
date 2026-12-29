package com.grioteproject.ai.conversation.domain;

import com.grioteproject.ai.conversation.MessageRole;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** The aggregate: who owns the conversation, its title, and when it last moved. */
public final class Conversation {

    private final UUID id;
    private final UUID ownerId;
    private String title;
    private final Instant createdAt;
    private Instant updatedAt;

    private Conversation(UUID id, UUID ownerId, String title, Instant createdAt, Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.title = Objects.requireNonNull(title, "title");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
    }

    public static Conversation start(UUID id, UUID ownerId, String requestedTitle, Instant now) {
        return new Conversation(id, ownerId, Title.requested(requestedTitle), now, now);
    }

    public static Conversation restore(UUID id, UUID ownerId, String title, Instant createdAt, Instant updatedAt) {
        return new Conversation(id, ownerId, title, createdAt, updatedAt);
    }

    public boolean isOwnedBy(UUID userId) {
        return ownerId.equals(userId);
    }

    /** Adds a message; an untitled conversation takes the title of its first question. */
    public Message record(UUID messageId, MessageRole role, String content, Instant now) {
        Message message = new Message(messageId, id, role, content.strip(), now);
        if (role == MessageRole.USER && Title.UNTITLED.equals(title)) {
            title = Title.fromQuestion(message.content());
        }
        updatedAt = now;
        return message;
    }

    public UUID id() {
        return id;
    }

    public UUID ownerId() {
        return ownerId;
    }

    public String title() {
        return title;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
