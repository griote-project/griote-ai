package com.grioteproject.ai.support;

import com.grioteproject.ai.conversation.domain.Conversation;
import com.grioteproject.ai.conversation.domain.Message;
import com.grioteproject.ai.conversation.port.ConversationStore;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Copies on the way in and out, like a database: a test cannot pass by sharing an object. */
public class InMemoryConversationStore implements ConversationStore {

    private final Map<UUID, Conversation> conversations = new LinkedHashMap<>();
    public final List<Message> messages = new ArrayList<>();

    @Override
    public void insert(Conversation conversation) {
        conversations.put(conversation.id(), copy(conversation));
    }

    @Override
    public Optional<Conversation> find(UUID conversationId) {
        return Optional.ofNullable(conversations.get(conversationId)).map(InMemoryConversationStore::copy);
    }

    @Override
    public List<Conversation> listByOwner(UUID ownerId, int limit) {
        return conversations.values().stream()
                .filter(conversation -> conversation.isOwnedBy(ownerId))
                .sorted(Comparator.comparing(Conversation::updatedAt).reversed())
                .limit(limit)
                .map(InMemoryConversationStore::copy)
                .toList();
    }

    @Override
    public List<Message> messages(UUID conversationId) {
        return messages.stream().filter(message -> message.conversationId().equals(conversationId)).toList();
    }

    @Override
    public void append(Conversation conversation, Message message) {
        messages.add(message);
        conversations.put(conversation.id(), copy(conversation));
    }

    @Override
    public void delete(UUID conversationId) {
        conversations.remove(conversationId);
        messages.removeIf(message -> message.conversationId().equals(conversationId));
    }

    @Override
    public int deleteInactiveBefore(java.time.Instant cutoff) {
        List<UUID> inactive = conversations.values().stream().filter(c -> c.updatedAt().isBefore(cutoff)).map(Conversation::id).toList();
        inactive.forEach(this::delete);
        return inactive.size();
    }

    private static Conversation copy(Conversation c) {
        return Conversation.restore(c.id(), c.ownerId(), c.title(), c.createdAt(), c.updatedAt());
    }
}
