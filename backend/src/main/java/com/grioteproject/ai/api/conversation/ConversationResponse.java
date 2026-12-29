package com.grioteproject.ai.api.conversation;

import com.grioteproject.ai.conversation.ConversationSummary;
import java.time.Instant;
import java.util.UUID;

public record ConversationResponse(UUID id, String title, Instant createdAt, Instant updatedAt) {

    static ConversationResponse of(ConversationSummary summary) {
        return new ConversationResponse(summary.id(), summary.title(), summary.createdAt(), summary.updatedAt());
    }
}
