package com.grioteproject.ai.api.answer;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The events of each streamed answer, kept for the length of the answer (dossier, section 9,
 * "reprise du streaming SSE"): a client cut off, or whose replica went down, resumes from its
 * Last-Event-ID on any replica.
 */
interface AnswerReplay {

    /** Events after {@code afterId} are replayed; the stream ends at one of these names. */
    List<String> TERMINAL = List.of("done", "refused", "error");

    void open(UUID streamId, UUID ownerId);

    void append(UUID streamId, long id, String name, String json);

    /** False when the stream is unknown, expired, or someone else's. */
    boolean owns(UUID streamId, UUID ownerId);

    /**
     * Sends the events after {@code afterId}, then the next ones as they come, until a terminal
     * event or {@code wait} without any.
     */
    void follow(UUID streamId, long afterId, Duration wait, Consumer<Event> sink);

    boolean available();

    /** The user pressed stop, on whichever replica: the one streaming stops generating. */
    void requestCancel(UUID streamId);

    boolean cancelRequested(UUID streamId);

    record Event(long id, String name, String json) {
    }

    AnswerReplay NONE = new AnswerReplay() {
        @Override
        public void open(UUID streamId, UUID ownerId) {
        }

        @Override
        public void append(UUID streamId, long id, String name, String json) {
        }

        @Override
        public boolean owns(UUID streamId, UUID ownerId) {
            return false;
        }

        @Override
        public void follow(UUID streamId, long afterId, Duration wait, Consumer<Event> sink) {
        }

        @Override
        public boolean available() {
            return false;
        }

        @Override
        public void requestCancel(UUID streamId) {
        }

        @Override
        public boolean cancelRequested(UUID streamId) {
            return false;
        }
    };
}
