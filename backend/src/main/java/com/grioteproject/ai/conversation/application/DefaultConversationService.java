package com.grioteproject.ai.conversation.application;

import com.grioteproject.ai.conversation.ConversationNotFoundException;
import com.grioteproject.ai.conversation.ConversationService;
import com.grioteproject.ai.conversation.ConversationSummary;
import com.grioteproject.ai.conversation.ConversationThread;
import com.grioteproject.ai.conversation.MessageRole;
import com.grioteproject.ai.conversation.MessageView;
import com.grioteproject.ai.conversation.domain.Conversation;
import com.grioteproject.ai.conversation.domain.Message;
import com.grioteproject.ai.conversation.port.ConversationStore;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

public class DefaultConversationService implements ConversationService {

    static final int MAX_LIST = 100;

    private final ConversationStore store;
    private final Clock clock;

    public DefaultConversationService(ConversationStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    @Override
    public ConversationSummary start(UUID ownerId, String title) {
        Conversation conversation = Conversation.start(UUID.randomUUID(), ownerId, title, clock.instant());
        store.insert(conversation);
        return summary(conversation);
    }

    @Override
    public List<ConversationSummary> list(UUID ownerId, int limit) {
        int bounded = Math.clamp(limit, 1, MAX_LIST);
        return store.listByOwner(ownerId, bounded).stream().map(DefaultConversationService::summary).toList();
    }

    @Override
    public ConversationSummary get(UUID ownerId, UUID conversationId) {
        return summary(require(ownerId, conversationId));
    }

    @Override
    public ConversationThread thread(UUID ownerId, UUID conversationId) {
        Conversation conversation = require(ownerId, conversationId);
        List<MessageView> messages = store.messages(conversationId).stream().map(DefaultConversationService::view).toList();
        return new ConversationThread(summary(conversation), messages);
    }

    @Override
    public MessageView append(UUID ownerId, UUID conversationId, MessageRole role, String content) {
        Conversation conversation = require(ownerId, conversationId);
        Message message = conversation.record(UUID.randomUUID(), role, content, clock.instant());
        store.append(conversation, message);
        return view(message);
    }

    @Override
    public void delete(UUID ownerId, UUID conversationId) {
        require(ownerId, conversationId);
        store.delete(conversationId);
    }

    private Conversation require(UUID ownerId, UUID conversationId) {
        return store.find(conversationId)
                .filter(conversation -> conversation.isOwnedBy(ownerId))
                .orElseThrow(() -> new ConversationNotFoundException(conversationId));
    }

    private static ConversationSummary summary(Conversation conversation) {
        return new ConversationSummary(conversation.id(), conversation.title(), conversation.createdAt(), conversation.updatedAt());
    }

    private static MessageView view(Message message) {
        return new MessageView(message.id(), message.role(), message.content(), message.createdAt());
    }
}
