package com.grioteproject.ai.api.conversation;

import com.grioteproject.ai.conversation.MessageView;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/** {@code role} is "user" or "assistant", the vocabulary of the web client. */
public record MessageResponse(UUID id, String role, String content, Instant createdAt) {

    static MessageResponse of(MessageView message) {
        return new MessageResponse(message.id(), message.role().name().toLowerCase(Locale.ROOT), message.content(), message.createdAt());
    }
}
