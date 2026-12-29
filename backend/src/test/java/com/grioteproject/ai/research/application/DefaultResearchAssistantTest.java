package com.grioteproject.ai.research.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.grioteproject.ai.conversation.MessageRole;
import com.grioteproject.ai.conversation.application.DefaultConversationService;
import com.grioteproject.ai.identity.CurrentUser;
import com.grioteproject.ai.orchestration.AiOrchestrator;
import com.grioteproject.ai.orchestration.AnswerEvent;
import com.grioteproject.ai.orchestration.AnswerResult;
import com.grioteproject.ai.orchestration.AnswerTrace;
import com.grioteproject.ai.orchestration.Outcome;
import com.grioteproject.ai.orchestration.ResearchTask;
import com.grioteproject.ai.research.AskQuestion;
import com.grioteproject.ai.research.Exchange;
import com.grioteproject.ai.support.InMemoryConversationStore;
import com.grioteproject.ai.support.RecordingSink;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DefaultResearchAssistantTest {

    private final InMemoryConversationStore store = new InMemoryConversationStore();
    private final DefaultConversationService conversations = new DefaultConversationService(store, Clock.systemUTC());
    private final Map<UUID, AnswerTrace> traces = new LinkedHashMap<>();
    private final List<ResearchTask> tasks = new ArrayList<>();
    private final CurrentUser user = new CurrentUser(UUID.randomUUID(), "subject-1");

    private DefaultResearchAssistant assistant(Outcome outcome, String text) {
        AiOrchestrator orchestrator = (task, sink) -> {
            tasks.add(task);
            sink.emit(new AnswerEvent.TextDelta(text));
            return new AnswerResult(outcome, text, List.of(), trace(outcome));
        };
        return new DefaultResearchAssistant(conversations, orchestrator, traces::put);
    }

    private static AnswerTrace trace(Outcome outcome) {
        return new AnswerTrace("corr", outcome, "CONCEPT", "m", "p@v1", "SKIPPED", List.of(), 1, List.of(), 5, 1L, 1, 1, false);
    }

    @Test
    @DisplayName("records the question, the answer and its trace, and passes the earlier history")
    void recordsTheExchange() {
        UUID conversationId = conversations.start(user.id(), null).id();
        conversations.append(user.id(), conversationId, MessageRole.USER, "Première");
        conversations.append(user.id(), conversationId, MessageRole.ASSISTANT, "Réponse 1");

        Exchange exchange = assistant(Outcome.ANSWERED, "Réponse 2")
                .ask(new AskQuestion(user, conversationId, "Deuxième", "corr"), new RecordingSink());

        assertThat(store.messages).extracting(message -> message.content()).containsExactly("Première", "Réponse 1", "Deuxième", "Réponse 2");
        assertThat(exchange.answerId()).isPresent();
        assertThat(traces).containsOnlyKeys(exchange.answerId().get());
        assertThat(tasks.getFirst().history()).extracting(turn -> turn.text()).containsExactly("Première", "Réponse 1");
        assertThat(tasks.getFirst().subject()).isEqualTo("subject-1");
    }

    @Test
    @DisplayName("keeps the question but writes no empty answer when nothing was generated")
    void keepsQuestionOnFailure() {
        UUID conversationId = conversations.start(user.id(), null).id();

        Exchange exchange = assistant(Outcome.FAILED, "").ask(new AskQuestion(user, conversationId, "Question", "corr"), new RecordingSink());

        assertThat(exchange.answerId()).isEmpty();
        assertThat(store.messages).extracting(message -> message.role()).containsExactly(MessageRole.USER);
        assertThat(traces).isEmpty();
    }
}
