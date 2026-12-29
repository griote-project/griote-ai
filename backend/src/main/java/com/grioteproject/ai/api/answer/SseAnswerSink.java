package com.grioteproject.ai.api.answer;

import com.grioteproject.ai.orchestration.AnswerEvent;
import com.grioteproject.ai.orchestration.AnswerResult;
import com.grioteproject.ai.orchestration.AnswerSink;
import com.grioteproject.ai.research.Exchange;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Turns pipeline events into server-sent events. A failed write means the user left: generation stops. */
final class SseAnswerSink implements AnswerSink {

    static final String LLM_UNAVAILABLE = "Le modèle de langage ne répond pas pour le moment. Réessayez dans un instant.";
    static final String INTERNAL = "Une erreur est survenue. Réessayez dans un instant.";

    private final SseEmitter emitter;
    private final AtomicBoolean cancelled = new AtomicBoolean();
    // Event ids let a client resume with Last-Event-ID once replay is stored (dossier, section 9).
    private final AtomicLong sequence = new AtomicLong();

    SseAnswerSink(SseEmitter emitter) {
        this.emitter = emitter;
    }

    @Override
    public void emit(AnswerEvent event) {
        switch (event) {
            case AnswerEvent.TextDelta delta -> send("delta", new StreamPayloads.Delta(delta.text()));
            case AnswerEvent.SourcesFound found -> send("sources", new StreamPayloads.Sources(found.sources()));
            case AnswerEvent.Retracted retracted -> send("retract", new StreamPayloads.Retract(retracted.reason()));
            case AnswerEvent.Notice notice -> send("notice", new StreamPayloads.Notice(notice.code().name(), notice.message()));
        }
    }

    @Override
    public boolean cancelled() {
        return cancelled.get();
    }

    void cancel() {
        cancelled.set(true);
    }

    void finish(Exchange exchange) {
        AnswerResult result = exchange.result();
        UUID messageId = exchange.answerId().orElse(null);
        switch (result.outcome()) {
            case ANSWERED, STOPPED -> send("done", new StreamPayloads.Done(messageId, result.outcome().name(), result.sources()));
            case REFUSED_INPUT, REFUSED_OUTPUT -> send("refused", new StreamPayloads.Refused(messageId, result.text()));
            case FAILED -> send("error", new StreamPayloads.Error("LLM_UNAVAILABLE", LLM_UNAVAILABLE));
        }
        emitter.complete();
    }

    void fail() {
        send("error", new StreamPayloads.Error("INTERNAL", INTERNAL));
        emitter.complete();
    }

    private void send(String name, Object data) {
        if (cancelled.get()) {
            return;
        }
        try {
            emitter.send(SseEmitter.event().id(Long.toString(sequence.incrementAndGet())).name(name).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException exception) {
            cancelled.set(true);
        }
    }
}
