package com.grioteproject.ai.research.port;

import com.grioteproject.ai.research.Rating;
import java.time.Instant;
import java.util.UUID;

/** One rating per answer and user; rating again replaces it. Holds no text. */
public interface FeedbackLog {

    /** False when the answer is not one of the user's, in that conversation. */
    boolean record(UUID userId, UUID conversationId, UUID answerId, Rating rating, Instant at);
}
