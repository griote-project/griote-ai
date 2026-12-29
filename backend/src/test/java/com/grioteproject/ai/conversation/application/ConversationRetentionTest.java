package com.grioteproject.ai.conversation.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.grioteproject.ai.conversation.MessageRole;
import com.grioteproject.ai.support.InMemoryConversationStore;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConversationRetentionTest {

    final InMemoryConversationStore store = new InMemoryConversationStore();
    final Instant now = Instant.parse("2026-12-29T03:30:00Z");
    final UUID owner = UUID.randomUUID();

    UUID conversationAt(Instant when) {
        DefaultConversationService service = new DefaultConversationService(store, Clock.fixed(when, ZoneOffset.UTC));
        UUID id = service.start(owner, null).id();
        service.append(owner, id, MessageRole.USER, "Question");
        return id;
    }

    @Test
    @DisplayName("deletes conversations inactive for longer than the retention, with their messages")
    void purgesInactive() {
        UUID old = conversationAt(now.minus(Duration.ofDays(31)));
        UUID recent = conversationAt(now.minus(Duration.ofDays(29)));

        int deleted = new ConversationRetention(store, Clock.fixed(now, ZoneOffset.UTC), 30).purge();

        assertThat(deleted).isEqualTo(1);
        assertThat(store.find(old)).isEmpty();
        assertThat(store.find(recent)).isPresent();
        assertThat(store.messages).allSatisfy(message -> assertThat(message.conversationId()).isEqualTo(recent));
    }

    @Test
    @DisplayName("keeps everything when the retention is zero")
    void keepsAll() {
        conversationAt(now.minus(Duration.ofDays(3650)));

        assertThat(new ConversationRetention(store, Clock.fixed(now, ZoneOffset.UTC), 0).purge()).isZero();
    }
}
