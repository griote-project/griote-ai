package com.grioteproject.ai.orchestration;

import java.time.Duration;

/** Metrics of the pipeline, per step (dossier, section 12). Implemented outside: orchestration imports no SDK. */
public interface PipelineTelemetry {

    PipelineTelemetry NONE = new PipelineTelemetry() {
        @Override
        public void stepCompleted(String step, Duration duration) {
        }

        @Override
        public void answerCompleted(Outcome outcome, Duration duration, int attempts) {
        }
    };

    void stepCompleted(String step, Duration duration);

    void answerCompleted(Outcome outcome, Duration duration, int attempts);
}
