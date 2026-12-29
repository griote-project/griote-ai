package com.grioteproject.ai.research.application;

import com.grioteproject.ai.conversation.ConversationService;
import com.grioteproject.ai.conversation.ConversationThread;
import com.grioteproject.ai.conversation.MessageRole;
import com.grioteproject.ai.conversation.MessageView;
import com.grioteproject.ai.orchestration.AiOrchestrator;
import com.grioteproject.ai.orchestration.AnswerResult;
import com.grioteproject.ai.orchestration.AnswerSink;
import com.grioteproject.ai.orchestration.ResearchTask;
import com.grioteproject.ai.orchestration.Speaker;
import com.grioteproject.ai.orchestration.Turn;
import com.grioteproject.ai.research.AskQuestion;
import com.grioteproject.ai.research.Exchange;
import com.grioteproject.ai.research.ResearchAssistant;
import com.grioteproject.ai.research.port.AnswerTraceLog;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The sequence of the dossier, section 7: record, have it answered, record the result. */
public class DefaultResearchAssistant implements ResearchAssistant {

    private final ConversationService conversations;
    private final AiOrchestrator orchestrator;
    private final AnswerTraceLog traces;

    public DefaultResearchAssistant(ConversationService conversations, AiOrchestrator orchestrator, AnswerTraceLog traces) {
        this.conversations = conversations;
        this.orchestrator = orchestrator;
        this.traces = traces;
    }

    @Override
    public Exchange ask(AskQuestion command, AnswerSink sink) {
        UUID ownerId = command.user().id();
        ConversationThread before = conversations.thread(ownerId, command.conversationId());
        MessageView question = conversations.append(ownerId, command.conversationId(), MessageRole.USER, command.question());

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
}
