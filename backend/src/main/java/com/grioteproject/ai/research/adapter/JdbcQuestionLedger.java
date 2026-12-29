package com.grioteproject.ai.research.adapter;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import com.grioteproject.ai.research.QuestionQuota;
import com.grioteproject.ai.research.port.QuestionLedger;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/**
 * In PostgreSQL until Valkey arrives (ADR-09): no new component to run, exact counts, and
 * replicas stay stateless. Valkey will be another adapter of the same port.
 */
/** Without Valkey: the ledger in PostgreSQL, ops.question_ledger. */
@Repository
@ConditionalOnProperty(name = "griote.valkey.enabled", havingValue = "false", matchIfMissing = true)
public class JdbcQuestionLedger implements QuestionLedger {

    private final JdbcClient jdbc;
    private final QuestionQuota quota;

    public JdbcQuestionLedger(JdbcClient jdbc, QuestionQuota quota) {
        this.jdbc = jdbc;
        this.quota = quota;
    }

    @Override
    @Transactional
    public void record(UUID userId, Instant askedAt) {
        jdbc.sql("INSERT INTO ops.question_ledger (user_id, asked_at) VALUES (:userId, :askedAt)")
                .param("userId", userId)
                .param("askedAt", Timestamp.from(askedAt))
                .update();
        // Rows older than the window no longer count: each user's rows are trimmed as they write.
        jdbc.sql("DELETE FROM ops.question_ledger WHERE user_id = :userId AND asked_at < :cutoff")
                .param("userId", userId)
                .param("cutoff", Timestamp.from(askedAt.minus(quota.window())))
                .update();
    }

    @Override
    public Usage usageSince(UUID userId, Instant since) {
        return jdbc.sql("SELECT count(*) AS n, min(asked_at) AS oldest FROM ops.question_ledger WHERE user_id = :userId AND asked_at >= :since")
                .param("userId", userId)
                .param("since", Timestamp.from(since))
                .query((row, number) -> new Usage(row.getInt("n"),
                        Optional.ofNullable(row.getTimestamp("oldest")).map(Timestamp::toInstant)))
                .single();
    }
}
