package com.grioteproject.ai.orchestration;

/** The only component that chains the AI capabilities (dossier, section 4). */
public interface AiOrchestrator {

    /** Never throws for a provider failure: the result says FAILED and why. */
    AnswerResult answer(ResearchTask task, AnswerSink sink);
}
