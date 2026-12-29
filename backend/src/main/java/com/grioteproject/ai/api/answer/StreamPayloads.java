package com.grioteproject.ai.api.answer;

import com.grioteproject.ai.orchestration.SourceRef;
import java.util.List;
import java.util.UUID;

/**
 * The data of each server-sent event. Event names: delta, sources, retract, notice, then exactly
 * one of done, refused or error, which ends the stream.
 */
final class StreamPayloads {

    record Delta(String text) {
    }

    record Sources(List<SourceRef> sources) {
    }

    record Retract(String reason) {
    }

    record Notice(String code, String message) {
    }

    /** {@code messageId} is null when the answer was stopped before its first word. */
    record Done(UUID messageId, String outcome, List<SourceRef> sources) {
    }

    record Refused(UUID messageId, String message) {
    }

    record Error(String code, String message) {
    }

    private StreamPayloads() {
    }
}
