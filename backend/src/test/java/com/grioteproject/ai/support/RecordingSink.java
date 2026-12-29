package com.grioteproject.ai.support;

import com.grioteproject.ai.orchestration.AnswerEvent;
import com.grioteproject.ai.orchestration.AnswerSink;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class RecordingSink implements AnswerSink {

    public final List<AnswerEvent> events = new ArrayList<>();
    private final int cancelAfterDeltas;

    public RecordingSink() {
        this(Integer.MAX_VALUE);
    }

    /** Behaves like a user who leaves after {@code cancelAfterDeltas} pieces of text. */
    public RecordingSink(int cancelAfterDeltas) {
        this.cancelAfterDeltas = cancelAfterDeltas;
    }

    @Override
    public void emit(AnswerEvent event) {
        events.add(event);
    }

    @Override
    public boolean cancelled() {
        return deltas().size() >= cancelAfterDeltas;
    }

    public List<AnswerEvent.TextDelta> deltas() {
        return events.stream().filter(AnswerEvent.TextDelta.class::isInstance).map(AnswerEvent.TextDelta.class::cast).toList();
    }

    public String streamedText() {
        return deltas().stream().map(AnswerEvent.TextDelta::text).collect(Collectors.joining());
    }

    public <T extends AnswerEvent> List<T> eventsOf(Class<T> type) {
        return events.stream().filter(type::isInstance).map(type::cast).toList();
    }
}
