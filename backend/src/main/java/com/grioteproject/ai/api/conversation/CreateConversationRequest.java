package com.grioteproject.ai.api.conversation;

import jakarta.validation.constraints.Size;

/** The title is optional: without one, the first question gives it. */
public record CreateConversationRequest(@Size(max = 120, message = "Le titre fait au plus 120 caractères.") String title) {
}
