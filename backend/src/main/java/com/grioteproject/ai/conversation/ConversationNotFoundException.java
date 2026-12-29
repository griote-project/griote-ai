package com.grioteproject.ai.conversation;

import java.util.UUID;

/** Also thrown for a conversation of someone else: its existence is not disclosed. */
public class ConversationNotFoundException extends RuntimeException {

    public ConversationNotFoundException(UUID conversationId) {
        super("conversation " + conversationId + " not found");
    }
}
