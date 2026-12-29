package com.grioteproject.ai.research;

import com.grioteproject.ai.identity.CurrentUser;
import java.util.Objects;
import java.util.UUID;

public record AskQuestion(CurrentUser user, UUID conversationId, String question, String correlationId) {

    public AskQuestion {
        Objects.requireNonNull(user, "user");
        Objects.requireNonNull(conversationId, "conversationId");
        Objects.requireNonNull(question, "question");
        Objects.requireNonNull(correlationId, "correlationId");
    }
}
