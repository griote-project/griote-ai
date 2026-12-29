package com.grioteproject.ai.knowledge.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.grioteproject.ai.integration.WorkChange;
import com.grioteproject.ai.support.Valkey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ValkeyChangeQueueIT {

    @Test
    @DisplayName("delivers each change to the group, counts what is left, and retries a failed one")
    void deliversAndRetries() throws InterruptedException {
        ValkeyChangeQueue queue = new ValkeyChangeQueue(Valkey.template(), "it-" + System.nanoTime(), Duration.ofMillis(200));
        List<WorkChange> applied = new CopyOnWriteArrayList<>();
        AtomicBoolean failedOnce = new AtomicBoolean();
        queue.subscribe(change -> {
            if (change.sourceRef().endsWith("flaky") && failedOnce.compareAndSet(false, true)) {
                throw new IllegalStateException("first attempt fails");
            }
            applied.add(change);
        });
        WorkChange first = new WorkChange("local:a", WorkChange.Kind.UPDATED, Instant.parse("2026-12-29T10:00:00Z"));
        WorkChange flaky = new WorkChange("local:flaky", WorkChange.Kind.DELETED, Instant.parse("2026-12-29T10:01:00Z"));

        queue.start();
        try {
            queue.publish(first);
            queue.publish(flaky);

            assertThat(within(Duration.ofSeconds(20), () -> applied.size() == 2 && queue.pending() == 0)).isTrue();
            assertThat(applied).containsExactlyInAnyOrder(first, flaky);
            assertThat(failedOnce).isTrue();
        } finally {
            queue.stop();
        }
    }

    private static boolean within(Duration timeout, BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return true;
            }
            Thread.sleep(100);
        }
        return condition.getAsBoolean();
    }
}
