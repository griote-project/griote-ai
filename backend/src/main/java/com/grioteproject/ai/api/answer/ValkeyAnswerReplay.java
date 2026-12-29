package com.grioteproject.ai.api.answer;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * One Valkey stream per answer, {@code griote:sse:<id>}, expiring after {@code retention}: the
 * replica that streams appends, any replica replays and then tails with a blocking read. A failed
 * append costs the replay, never the answer.
 */
final class ValkeyAnswerReplay implements AnswerReplay {

    // Under the client's command timeout (spring.data.redis.timeout, 2 s), or every idle read fails.
    private static final Duration BLOCK = Duration.ofSeconds(1);

    private final StringRedisTemplate valkey;
    private final Duration retention;

    ValkeyAnswerReplay(StringRedisTemplate valkey, Duration retention) {
        this.valkey = valkey;
        this.retention = retention;
    }

    @Override
    public void open(UUID streamId, UUID ownerId) {
        try {
            valkey.opsForValue().set(ownerKey(streamId), ownerId.toString(), retention);
        } catch (RuntimeException unavailable) {
            // No replay for this answer.
        }
    }

    @Override
    public void append(UUID streamId, long id, String name, String json) {
        try {
            MapRecord<String, String, String> record = StreamRecords.newRecord().in(streamKey(streamId))
                    .ofMap(Map.of("id", Long.toString(id), "name", name, "data", json));
            valkey.opsForStream().add(record);
            if (id == 1) {
                valkey.expire(streamKey(streamId), retention);
            }
        } catch (RuntimeException unavailable) {
            // The live stream goes on; only its replay is incomplete.
        }
    }

    @Override
    public boolean owns(UUID streamId, UUID ownerId) {
        return ownerId.toString().equals(valkey.opsForValue().get(ownerKey(streamId)));
    }

    @Override
    @SuppressWarnings("unchecked")
    public void follow(UUID streamId, long afterId, Duration wait, Consumer<Event> sink) {
        String key = streamKey(streamId);
        String cursor = "0";
        for (MapRecord<String, Object, Object> record : valkey.opsForStream().range(key, Range.unbounded())) {
            cursor = record.getId().getValue();
            if (deliver(record, afterId, sink)) {
                return;
            }
        }
        Instant deadline = Instant.now().plus(wait);
        while (Instant.now().isBefore(deadline)) {
            List<MapRecord<String, Object, Object>> next = valkey.opsForStream()
                    .read(StreamReadOptions.empty().block(BLOCK).count(64), StreamOffset.create(key, ReadOffset.from(cursor)));
            if (next == null || next.isEmpty()) {
                continue;
            }
            for (MapRecord<String, Object, Object> record : next) {
                cursor = record.getId().getValue();
                if (deliver(record, afterId, sink)) {
                    return;
                }
            }
            deadline = Instant.now().plus(wait);
        }
    }

    /** True once the terminal event is delivered. */
    private static boolean deliver(MapRecord<String, Object, Object> record, long afterId, Consumer<Event> sink) {
        Map<Object, Object> fields = record.getValue();
        long id = Long.parseLong(String.valueOf(fields.get("id")));
        String name = String.valueOf(fields.get("name"));
        if (id > afterId) {
            sink.accept(new Event(id, name, String.valueOf(fields.get("data"))));
        }
        return TERMINAL.contains(name);
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public void requestCancel(UUID streamId) {
        valkey.opsForValue().set(streamKey(streamId) + ":cancel", "1", retention);
    }

    @Override
    public boolean cancelRequested(UUID streamId) {
        try {
            return Boolean.TRUE.equals(valkey.hasKey(streamKey(streamId) + ":cancel"));
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private static String streamKey(UUID streamId) {
        return "griote:sse:" + streamId;
    }

    private static String ownerKey(UUID streamId) {
        return "griote:sse:" + streamId + ":owner";
    }
}
