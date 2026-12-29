package com.grioteproject.ai.orchestration;

/** Where events go while the answer is produced: the SSE stream, a test, a batch job. */
public interface AnswerSink {

    void emit(AnswerEvent event);

    /** True once the user stopped the answer or left. */
    boolean cancelled();
}
