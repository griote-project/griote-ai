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
import tools.jackson.databind.ObjectMapper;

/**
 * Turns pipeline events into numbered server-sent events, each also appended to the replay. A
 * failed write means the connection is gone: without replay generation stops, with replay it goes
 * on for a client that comes back (decision D-31).
 */
final class SseAnswerSink implements AnswerSink {

    static final String LLM_UNAVAILABLE = "Le modèle de langage ne répond pas pour le moment. Réessayez dans un instant.";
    static final String INTERNAL = "Une erreur est survenue. Réessayez dans un instant.";

    private final SseEmitter emitter;
    private final ObjectMapper json;
    private final AnswerReplay replay;
    private final UUID streamId;
    private static final long CANCEL_CHECK_NANOS = 1_000_000_000L;

    private final AtomicBoolean detached = new AtomicBoolean();
    private final AtomicBoolean stopped = new AtomicBoolean();
    private volatile long lastCancelCheck = System.nanoTime();
    // Event ids let a client resume with Last-Event-ID from the replay (dossier, section 9).
    private final AtomicLong sequence = new AtomicLong();

    SseAnswerSink(SseEmitter emitter, ObjectMapper json, AnswerReplay replay, UUID streamId) {
        this.emitter = emitter;
        this.json = json;
        this.replay = replay;
        this.streamId = streamId;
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

    /**
     * Without replay, a client that leaves stops the answer: nobody could read the rest. With
     * replay, only an explicit stop does, checked at most once a second, since a client cut off
     * by the network comes back with Last-Event-ID.
     */
    @Override
    public boolean cancelled() {
        if (stopped.get()) {
            return true;
        }
        if (!replay.available()) {
            return detached.get();
        }
        long now = System.nanoTime();
        if (now - lastCancelCheck > CANCEL_CHECK_NANOS) {
            lastCancelCheck = now;
            if (replay.cancelRequested(streamId)) {
                stopped.set(true);
            }
        }
        return stopped.get();
    }

    /** The connection ended: the timeout of the emitter or a client that left. */
    void detach() {
        detached.set(true);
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

    /**
     * Serialised once, for the client and for the replay. A client that left does not stop the
     * replay: it may come back with Last-Event-ID while the answer is still being written.
     */
    private void send(String name, Object data) {
        long id = sequence.incrementAndGet();
        String payload = json.writeValueAsString(data);
        replay.append(streamId, id, name, payload);
        if (detached.get()) {
            return;
        }
        try {
            emitter.send(SseEmitter.event().id(Long.toString(id)).name(name).data(payload, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException exception) {
            detached.set(true);
        }
    }
}
