package com.grioteproject.ai.conversation;

import java.util.List;

/** A conversation with its messages, oldest first. */
public record ConversationThread(ConversationSummary conversation, List<MessageView> messages) {

    public ConversationThread {
        messages = List.copyOf(messages);
    }
}
