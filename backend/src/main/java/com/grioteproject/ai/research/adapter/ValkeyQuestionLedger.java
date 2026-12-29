package com.grioteproject.ai.research.adapter;

import com.grioteproject.ai.research.QuestionQuota;
import com.grioteproject.ai.research.port.QuestionLedger;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;

/**
 * The quota in Valkey (ADR-09), shared by every replica: one sorted set per user, the score being
 * when each question was asked. The window slides exactly, as in PostgreSQL, rather than resetting
 * at a fixed hour: a user cannot ask twice the quota across a boundary. The set expires with the
 * window, so an idle user costs nothing.
 */
public class ValkeyQuestionLedger implements QuestionLedger {

    private final StringRedisTemplate valkey;
    private final QuestionQuota quota;

    public ValkeyQuestionLedger(StringRedisTemplate valkey, QuestionQuota quota) {
        this.valkey = valkey;
        this.quota = quota;
    }

    @Override
    public void record(UUID userId, Instant askedAt) {
        String key = key(userId);
        // A random suffix: two questions in the same millisecond are two members.
        valkey.opsForZSet().add(key, askedAt.toEpochMilli() + ":" + ThreadLocalRandom.current().nextInt(1 << 20), askedAt.toEpochMilli());
        if (!quota.unlimited()) {
            valkey.expire(key, quota.window());
        }
    }

    @Override
    public Usage usageSince(UUID userId, Instant since) {
        String key = key(userId);
        valkey.opsForZSet().removeRangeByScore(key, Double.NEGATIVE_INFINITY, since.toEpochMilli() - 1);
        Long count = valkey.opsForZSet().zCard(key);
        Set<ZSetOperations.TypedTuple<String>> oldest = valkey.opsForZSet().rangeWithScores(key, 0, 0);
        Optional<Instant> first = oldest == null || oldest.isEmpty() ? Optional.empty()
                : Optional.ofNullable(oldest.iterator().next().getScore()).map(score -> Instant.ofEpochMilli(score.longValue()));
        return new Usage(count == null ? 0 : count.intValue(), first);
    }

    private static String key(UUID userId) {
        return "griote:quota:" + userId;
    }
}
