package com.grioteproject.ai.conversation;

import java.util.List;
import java.util.UUID;

/**
 * Conversations and their messages: the context of a user, kept apart from the knowledge base
 * (dossier, principle "Contexte ≠ connaissance"). Every method checks that the owner is the
 * one asking.
 */
public interface ConversationService {

    ConversationSummary start(UUID ownerId, String title);

    /** Most recently updated first. */
    List<ConversationSummary> list(UUID ownerId, int limit);

    /** @throws ConversationNotFoundException when it does not exist or belongs to someone else */
    ConversationSummary get(UUID ownerId, UUID conversationId);

    /** @throws ConversationNotFoundException when it does not exist or belongs to someone else */
    ConversationThread thread(UUID ownerId, UUID conversationId);

    /** @throws ConversationNotFoundException when it does not exist or belongs to someone else */
    MessageView append(UUID ownerId, UUID conversationId, MessageRole role, String content);

    /** @throws ConversationNotFoundException when it does not exist or belongs to someone else */
    void delete(UUID ownerId, UUID conversationId);
}
