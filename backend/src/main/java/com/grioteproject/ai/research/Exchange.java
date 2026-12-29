package com.grioteproject.ai.research;

import com.grioteproject.ai.orchestration.AnswerResult;
import java.util.Optional;
import java.util.UUID;

/** A question and what came of it. {@code answerId} is empty when nothing was written before a stop or a failure. */
public record Exchange(UUID questionId, Optional<UUID> answerId, AnswerResult result) {
}
