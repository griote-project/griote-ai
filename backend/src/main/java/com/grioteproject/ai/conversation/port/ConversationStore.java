package com.grioteproject.ai.conversation.port;

import com.grioteproject.ai.conversation.domain.Conversation;
import com.grioteproject.ai.conversation.domain.Message;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationStore {

    void insert(Conversation conversation);

    Optional<Conversation> find(UUID conversationId);

    List<Conversation> listByOwner(UUID ownerId, int limit);

    /** Oldest first. */
    List<Message> messages(UUID conversationId);

    /** Stores the message and the conversation's new title and date, together or not at all. */
    void append(Conversation conversation, Message message);

    void delete(UUID conversationId);

    /** Deletes, with their messages, the conversations last updated before {@code cutoff}. */
    int deleteInactiveBefore(Instant cutoff);
}
