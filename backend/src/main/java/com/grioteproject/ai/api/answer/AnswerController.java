package com.grioteproject.ai.api.answer;

import com.grioteproject.ai.api.ApiProperties;
import com.grioteproject.ai.conversation.ConversationService;
import com.grioteproject.ai.identity.CurrentUser;
import com.grioteproject.ai.identity.CurrentUserProvider;
import com.grioteproject.ai.research.AskQuestion;
import com.grioteproject.ai.research.ResearchAssistant;
import jakarta.validation.Valid;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.ObjectMapper;

@RestController
class AnswerController {

    static final String CORRELATION_HEADER = "X-Correlation-Id";
    static final String STREAM_HEADER = "X-Griote-Stream";
    private static final Pattern CORRELATION_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");
    private static final Logger log = LoggerFactory.getLogger(AnswerController.class);

    private final CurrentUserProvider users;
    private final ConversationService conversations;
    private final ResearchAssistant research;
    private final ExecutorService executor;
    private final ApiProperties properties;
    private final ObjectMapper json;
    private final AnswerReplay replay;

    AnswerController(CurrentUserProvider users, ConversationService conversations, ResearchAssistant research,
                     @Qualifier("answerExecutor") ExecutorService executor, ApiProperties properties, ObjectMapper json,
                     AnswerReplay replay) {
        this.users = users;
        this.conversations = conversations;
        this.research = research;
        this.executor = executor;
        this.properties = properties;
        this.json = json;
        this.replay = replay;
    }

    @PostMapping(path = "/api/v1/conversations/{conversationId}/messages", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    ResponseEntity<SseEmitter> ask(@PathVariable UUID conversationId, @Valid @RequestBody AskRequest request,
                   @RequestHeader(name = CORRELATION_HEADER, required = false) String correlationHeader) {
        CurrentUser user = users.current();
        // A missing conversation is a plain 404, before any stream is opened.
        conversations.get(user.id(), conversationId);
        // A used-up quota is a plain 429 too: the stream never opens.
        research.admit(user);
        String correlationId = correlationHeader != null && CORRELATION_ID.matcher(correlationHeader).matches()
                ? correlationHeader
                : UUID.randomUUID().toString();

        SseEmitter emitter = new SseEmitter(properties.answerTimeout().toMillis());
        UUID streamId = UUID.randomUUID();
        replay.open(streamId, user.id());
        SseAnswerSink sink = new SseAnswerSink(emitter, json, replay, streamId);
        emitter.onTimeout(sink::detach);
        emitter.onError(error -> sink.detach());
        executor.execute(() -> {
            try {
                sink.finish(research.ask(new AskQuestion(user, conversationId, request.content(), correlationId), sink));
            } catch (RuntimeException exception) {
                // The question itself is never logged (dossier, section 11: confidentiality).
                log.error("answer failed, correlation id {}", correlationId, exception);
                sink.fail();
            }
        });
        // The id to resume (GET /api/v1/streams/{id} with Last-Event-ID) or stop (DELETE) this answer.
        return ResponseEntity.ok()
                .header(STREAM_HEADER, streamId.toString())
                .header("Cache-Control", "no-cache")
                // Proxies such as nginx buffer responses unless told not to: tokens would come in bursts.
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }
}
