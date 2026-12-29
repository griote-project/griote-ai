package com.grioteproject.ai.orchestration;

import java.util.List;

/** What the user sees while an answer is produced, in order. */
public sealed interface AnswerEvent {

    /** A piece of the answer being written. */
    record TextDelta(String text) implements AnswerEvent {
    }

    /** The documents the answer may cite, before its first word. */
    record SourcesFound(List<SourceRef> sources) implements AnswerEvent {

        public SourcesFound {
            sources = List.copyOf(sources);
        }
    }

    /** The text streamed so far failed validation and is being written again: discard it. */
    record Retracted(String reason) implements AnswerEvent {
    }

    /** Something the user should know about this answer, in French. */
    record Notice(NoticeCode code, String message) implements AnswerEvent {
    }

    enum NoticeCode {
        SOURCES_UNAVAILABLE,
        NO_MATCHING_SOURCES,
        HISTORY_TRUNCATED,
        ANSWER_TRUNCATED
    }
}
