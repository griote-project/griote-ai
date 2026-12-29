package com.grioteproject.ai.research.adapter;

import com.grioteproject.ai.research.Rating;
import com.grioteproject.ai.research.port.FeedbackLog;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcFeedbackLog implements FeedbackLog {

    private final JdbcClient jdbc;

    JdbcFeedbackLog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Ownership is part of the statement: an answer of someone else's matches no row. */
    @Override
    public boolean record(UUID userId, UUID conversationId, UUID answerId, Rating rating, Instant at) {
        return jdbc.sql("""
                INSERT INTO ops.answer_feedback (message_id, rating, created_at, updated_at)
                SELECT m.id, :rating, :at, :at
                FROM ops.message m
                JOIN ops.conversation c ON c.id = m.conversation_id
                WHERE m.id = :answerId AND m.role = 'ASSISTANT' AND c.id = :conversationId AND c.user_id = :userId
                ON CONFLICT (message_id) DO UPDATE SET rating = EXCLUDED.rating, updated_at = EXCLUDED.updated_at""")
                .param("rating", rating.name())
                .param("at", Timestamp.from(at))
                .param("answerId", answerId)
                .param("conversationId", conversationId)
                .param("userId", userId)
                .update() == 1;
    }
}
