package com.grioteproject.ai.research.port;

import com.grioteproject.ai.orchestration.AnswerTrace;
import java.util.UUID;

public interface AnswerTraceLog {

    void record(UUID messageId, AnswerTrace trace);
}
