package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.integration.WorkChange;
import com.grioteproject.ai.knowledge.port.ChangeQueue;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.RedisStreamCommands;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessage;
import org.springframework.data.redis.connection.stream.PendingMessages;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * The ingestion queue on a Valkey stream with a consumer group: every replica consumes, each
 * change goes to one of them, and is acknowledged only once applied. A change whose consumer died
 * stays pending; after {@code claimAfter} another replica claims it. The stream is capped, so an
 * idle queue costs nothing and a flood of webhooks cannot exhaust memory. An applied change is
 * acknowledged and deleted: the length of the stream is the ingestion lag.
 */
public class ValkeyChangeQueue implements ChangeQueue, SmartLifecycle {

    static final String STREAM = "griote:ingestion";
    static final String GROUP = "ingestion";
    private static final long MAX_LENGTH = 100_000;
    private static final int BATCH = 16;
    // Under the client's command timeout (spring.data.redis.timeout, 2 s), or every idle read fails.
    private static final Duration BLOCK = Duration.ofSeconds(1);
    private static final Logger log = LoggerFactory.getLogger(ValkeyChangeQueue.class);

    private final StringRedisTemplate valkey;
    private final String consumer;
    private final Duration claimAfter;
    private volatile Consumer<WorkChange> handler;
    private volatile Thread worker;
    private volatile boolean running;

    public ValkeyChangeQueue(StringRedisTemplate valkey, String consumer, Duration claimAfter) {
        this.valkey = valkey;
        this.consumer = consumer;
        this.claimAfter = claimAfter;
    }

    @Override
    public void publish(WorkChange change) {
        MapRecord<String, String, String> record = StreamRecords.newRecord().in(STREAM).ofMap(Map.of(
                "ref", change.sourceRef(), "kind", change.kind().name(), "at", change.occurredAt().toString()));
        valkey.opsForStream().add(record, RedisStreamCommands.XAddOptions.maxlen(MAX_LENGTH).approximateTrimming(true));
    }

    @Override
    public void subscribe(Consumer<WorkChange> handler) {
        this.handler = handler;
    }

    /** Applied changes are deleted from the stream, so its length is exactly what is left to do. */
    @Override
    public long pending() {
        Long length = valkey.opsForStream().size(STREAM);
        return length == null ? 0 : length;
    }

    @Override
    public void start() {
        createGroup();
        running = true;
        worker = Thread.ofVirtual().name("ingestion-queue").start(this::loop);
    }

    @Override
    public void stop() {
        running = false;
        Thread current = worker;
        if (current != null) {
            current.interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void createGroup() {
        try {
            valkey.opsForStream().createGroup(STREAM, ReadOffset.from("0"), GROUP);
        } catch (RedisSystemException exception) {
            // BUSYGROUP: another replica, or an earlier run, created it.
        }
    }

    @SuppressWarnings("unchecked")
    private void loop() {
        var group = org.springframework.data.redis.connection.stream.Consumer.from(GROUP, consumer);
        while (running) {
            try {
                claimAbandoned(group);
                List<MapRecord<String, Object, Object>> records = valkey.opsForStream().read(group,
                        StreamReadOptions.empty().count(BATCH).block(BLOCK), StreamOffset.create(STREAM, ReadOffset.lastConsumed()));
                if (records != null) {
                    records.forEach(this::handle);
                }
            } catch (RuntimeException exception) {
                if (!running) {
                    return;
                }
                log.warn("ingestion queue unavailable, retrying: {}", exception.getClass().getSimpleName());
                sleep(BLOCK);
            }
        }
    }

    private void claimAbandoned(org.springframework.data.redis.connection.stream.Consumer group) {
        PendingMessages abandoned = valkey.opsForStream().pending(STREAM, GROUP, Range.unbounded(), BATCH);
        RecordId[] stale = abandoned.stream()
                .filter(message -> message.getElapsedTimeSinceLastDelivery().compareTo(claimAfter) >= 0)
                .map(PendingMessage::getId)
                .toArray(RecordId[]::new);
        if (stale.length > 0) {
            valkey.opsForStream().claim(STREAM, GROUP, group.getName(), claimAfter, stale).forEach(this::handle);
        }
    }

    private void handle(MapRecord<String, ?, ?> record) {
        Consumer<WorkChange> current = handler;
        if (current == null) {
            return;
        }
        Map<?, ?> fields = record.getValue();
        WorkChange change = new WorkChange(String.valueOf(fields.get("ref")), WorkChange.Kind.valueOf(String.valueOf(fields.get("kind"))),
                Instant.parse(String.valueOf(fields.get("at"))));
        try {
            current.accept(change);
            valkey.opsForStream().acknowledge(STREAM, GROUP, record.getId());
            valkey.opsForStream().delete(STREAM, record.getId());
        } catch (RuntimeException exception) {
            // Not acknowledged: it stays pending and is claimed again after claimAfter.
            log.warn("ingestion change failed, will be retried: {}", exception.getClass().getSimpleName());
        }
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
