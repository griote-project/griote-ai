package com.grioteproject.ai.conversation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.grioteproject.ai.conversation.ConversationNotFoundException;
import com.grioteproject.ai.conversation.ConversationSummary;
import com.grioteproject.ai.conversation.MessageRole;
import com.grioteproject.ai.conversation.domain.Title;
import com.grioteproject.ai.support.InMemoryConversationStore;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DefaultConversationServiceTest {

    private final InMemoryConversationStore store = new InMemoryConversationStore();
    private final DefaultConversationService service =
            new DefaultConversationService(store, Clock.fixed(Instant.parse("2026-12-29T10:00:00Z"), ZoneOffset.UTC));
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();

    @Test
    @DisplayName("an untitled conversation takes the title of its first question")
    void titlesFromFirstQuestion() {
        ConversationSummary conversation = service.start(alice, null);
        assertThat(conversation.title()).isEqualTo(Title.UNTITLED);

        service.append(alice, conversation.id(), MessageRole.USER, "  Comment   évaluer un modèle ?  ");
        service.append(alice, conversation.id(), MessageRole.USER, "Deuxième question");

        assertThat(service.get(alice, conversation.id()).title()).isEqualTo("Comment évaluer un modèle ?");
        assertThat(store.messages).extracting(message -> message.content()).first().isEqualTo("Comment   évaluer un modèle ?");
    }

    @Test
    @DisplayName("someone else's conversation does not exist for you")
    void hidesOthersConversations() {
        UUID id = service.start(alice, "Privée").id();

        assertThatThrownBy(() -> service.thread(bob, id)).isInstanceOf(ConversationNotFoundException.class);
        assertThatThrownBy(() -> service.append(bob, id, MessageRole.USER, "x")).isInstanceOf(ConversationNotFoundException.class);
        assertThatThrownBy(() -> service.delete(bob, id)).isInstanceOf(ConversationNotFoundException.class);
        assertThat(service.list(bob, 10)).isEmpty();
        assertThat(service.list(alice, 10)).hasSize(1);
    }

    @Test
    @DisplayName("an over-long title is refused")
    void refusesLongTitle() {
        assertThatThrownBy(() -> service.start(alice, "t".repeat(121))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a long first question gives a shortened title")
    void shortensDerivedTitle() {
        UUID id = service.start(alice, "").id();
        service.append(alice, id, MessageRole.USER, "mot ".repeat(40));
        assertThat(service.get(alice, id).title()).hasSizeLessThanOrEqualTo(80).endsWith("…");
    }
}
