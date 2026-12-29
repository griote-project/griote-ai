package com.grioteproject.ai.research.application;

import com.grioteproject.ai.conversation.ConversationService;
import com.grioteproject.ai.conversation.ConversationThread;
import com.grioteproject.ai.conversation.MessageRole;
import com.grioteproject.ai.conversation.MessageView;
import com.grioteproject.ai.identity.CurrentUser;
import com.grioteproject.ai.orchestration.AiOrchestrator;
import com.grioteproject.ai.orchestration.AnswerResult;
import com.grioteproject.ai.orchestration.AnswerSink;
import com.grioteproject.ai.orchestration.ResearchTask;
import com.grioteproject.ai.orchestration.Speaker;
import com.grioteproject.ai.orchestration.Turn;
import com.grioteproject.ai.research.AskQuestion;
import com.grioteproject.ai.research.Exchange;
import com.grioteproject.ai.research.QuestionQuota;
import com.grioteproject.ai.research.QuotaExceededException;
import com.grioteproject.ai.research.ResearchAssistant;
import com.grioteproject.ai.research.port.AnswerTraceLog;
import com.grioteproject.ai.research.port.FeedbackLog;
import com.grioteproject.ai.research.port.QuestionLedger;
import com.grioteproject.ai.research.Rating;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The sequence of the dossier, section 7: record, have it answered, record the result. */
public class DefaultResearchAssistant implements ResearchAssistant {

    private final ConversationService conversations;
    private final AiOrchestrator orchestrator;
    private final AnswerTraceLog traces;
    private final QuestionLedger ledger;
    private final QuestionQuota quota;
    private final FeedbackLog feedback;
    private final Clock clock;

    public DefaultResearchAssistant(ConversationService conversations, AiOrchestrator orchestrator, AnswerTraceLog traces,
                                    QuestionLedger ledger, QuestionQuota quota, FeedbackLog feedback, Clock clock) {
        this.feedback = feedback;
        this.conversations = conversations;
        this.orchestrator = orchestrator;
        this.traces = traces;
        this.ledger = ledger;
        this.quota = quota;
        this.clock = clock;
    }

    @Override
    public void admit(CurrentUser user) {
        if (quota.unlimited()) {
            return;
        }
        Instant now = clock.instant();
        QuestionLedger.Usage usage = ledger.usageSince(user.id(), now.minus(quota.window()));
        if (usage.count() >= quota.maxQuestions()) {
            Duration retryAfter = usage.oldest()
                    .map(oldest -> Duration.between(now, oldest.plus(quota.window())))
                    .filter(wait -> !wait.isNegative())
                    .orElse(Duration.ZERO);
            throw new QuotaExceededException(quota.maxQuestions(), quota.window(), retryAfter);
        }
    }

    @Override
    public Exchange ask(AskQuestion command, AnswerSink sink) {
        UUID ownerId = command.user().id();
        ConversationThread before = conversations.thread(ownerId, command.conversationId());
        admit(command.user());
        MessageView question = conversations.append(ownerId, command.conversationId(), MessageRole.USER, command.question());
        // Counted once recorded, whatever the outcome: a refused or failed question still used a slot.
        ledger.record(ownerId, clock.instant());

        ResearchTask task = new ResearchTask(question.content(), turns(before), command.user().subject(), command.correlationId());
        AnswerResult result = orchestrator.answer(task, sink);

        if (result.text().isBlank()) {
            return new Exchange(question.id(), Optional.empty(), result);
        }
        MessageView answer = conversations.append(ownerId, command.conversationId(), MessageRole.ASSISTANT, result.text());
        traces.record(answer.id(), result.trace());
        return new Exchange(question.id(), Optional.of(answer.id()), result);
    }

    private static List<Turn> turns(ConversationThread thread) {
        return thread.messages().stream()
                .map(message -> new Turn(message.role() == MessageRole.USER ? Speaker.USER : Speaker.ASSISTANT, message.content()))
                .toList();
    }

    @Override
    public boolean rate(CurrentUser user, UUID conversationId, UUID answerId, Rating rating) {
        return feedback.record(user.id(), conversationId, answerId, rating, clock.instant());
    }
}
