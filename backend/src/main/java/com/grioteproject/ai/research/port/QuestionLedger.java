package com.grioteproject.ai.research.port;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * When each user asked: what the quota counts. Kept apart from the messages so that deleting a
 * conversation does not give the questions back. Holds no text.
 */
public interface QuestionLedger {

    void record(UUID userId, Instant askedAt);

    Usage usageSince(UUID userId, Instant since);

    record Usage(int count, Optional<Instant> oldest) {
    }
}
