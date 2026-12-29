package com.grioteproject.ai.orchestration;

import java.time.Duration;

/**
 * Metrics of the pipeline (dossier, section 12). Implemented outside: orchestration imports no
 * SDK. The answer's trace carries everything the AI indicators are computed from: time to first
 * token, answers without sources, validation rejections, tokens.
 */
public interface PipelineTelemetry {

    PipelineTelemetry NONE = new PipelineTelemetry() {
        @Override
        public void stepCompleted(String step, Duration duration) {
        }

        @Override
        public void answerCompleted(AnswerTrace trace) {
        }
    };

    void stepCompleted(String step, Duration duration);

    /** Once per answer, whatever its outcome. */
    void answerCompleted(AnswerTrace trace);
}
