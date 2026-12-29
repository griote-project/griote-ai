package com.grioteproject.ai.research.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import com.grioteproject.ai.research.QuestionQuota;
import com.grioteproject.ai.research.QuotaExceededException;
import com.grioteproject.ai.research.port.QuestionLedger;
import com.grioteproject.ai.support.InMemoryConversationStore;
import com.grioteproject.ai.support.RecordingSink;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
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
    private final Instant now = Instant.parse("2026-12-29T12:00:00Z");
    private final InMemoryLedger ledger = new InMemoryLedger();
    private QuestionQuota quota = new QuestionQuota(0, Duration.ofHours(24));

    /** Keeps every row, so the window is the use case's business, not the store's. */
    static final class InMemoryLedger implements QuestionLedger {
        final List<Instant> asked = new ArrayList<>();

        @Override
        public void record(UUID userId, Instant askedAt) {
            asked.add(askedAt);
        }

        @Override
        public Usage usageSince(UUID userId, Instant since) {
            List<Instant> inWindow = asked.stream().filter(at -> !at.isBefore(since)).sorted().toList();
            return new Usage(inWindow.size(), inWindow.stream().findFirst());
        }
    }

    private DefaultResearchAssistant assistant(Outcome outcome, String text) {
        AiOrchestrator orchestrator = (task, sink) -> {
            tasks.add(task);
            sink.emit(new AnswerEvent.TextDelta(text));
            return new AnswerResult(outcome, text, List.of(), trace(outcome));
        };
        return new DefaultResearchAssistant(conversations, orchestrator, traces::put, ledger, quota,
                (user, conversation, answer, rating, at) -> true, Clock.fixed(now, ZoneOffset.UTC));
    }

    private static AnswerTrace trace(Outcome outcome) {
        return new AnswerTrace("corr", outcome, "CONCEPT", "m", "p@v1", "SKIPPED", List.of(), 1, List.of(), 5, 1L, 1, 1, false, 0, 0);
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

    @Test
    @DisplayName("counts every recorded question, answered or not")
    void countsQuestions() {
        UUID conversationId = conversations.start(user.id(), null).id();

        assistant(Outcome.FAILED, "").ask(new AskQuestion(user, conversationId, "Question", "corr"), new RecordingSink());

        assertThat(ledger.asked).containsExactly(now);
    }

    @Test
    @DisplayName("refuses once the quota of the window is used, and says when the oldest question leaves it")
    void refusesOverQuota() {
        quota = new QuestionQuota(2, Duration.ofHours(24));
        ledger.asked.add(now.minus(Duration.ofHours(20)));
        ledger.asked.add(now.minus(Duration.ofHours(1)));
        UUID conversationId = conversations.start(user.id(), null).id();
        DefaultResearchAssistant assistant = assistant(Outcome.ANSWERED, "Réponse");

        assertThatThrownBy(() -> assistant.admit(user))
                .isInstanceOfSatisfying(QuotaExceededException.class, exception -> {
                    assertThat(exception.limit()).isEqualTo(2);
                    assertThat(exception.retryAfter()).isEqualTo(Duration.ofHours(4));
                });
        assertThatThrownBy(() -> assistant.ask(new AskQuestion(user, conversationId, "Une de trop", "corr"), new RecordingSink()))
                .isInstanceOf(QuotaExceededException.class);
        assertThat(store.messages).isEmpty();
        assertThat(tasks).isEmpty();
    }

    @Test
    @DisplayName("forgets the questions that left the window")
    void slidingWindow() {
        quota = new QuestionQuota(1, Duration.ofHours(24));
        ledger.asked.add(now.minus(Duration.ofHours(25)));

        assistant(Outcome.ANSWERED, "Réponse").admit(user);
    }

    @Test
    @DisplayName("never refuses when the quota is zero, which means no limit")
    void unlimited() {
        ledger.asked.addAll(java.util.Collections.nCopies(1000, now));

        assistant(Outcome.ANSWERED, "Réponse").admit(user);
    }
}
