package com.grioteproject.ai.orchestration;

import java.util.List;

/** {@code text} is what goes to the history: the answer, a refusal, or what was written before a stop. */
public record AnswerResult(Outcome outcome, String text, List<SourceRef> sources, AnswerTrace trace) {

    public AnswerResult {
        sources = List.copyOf(sources);
    }
}
