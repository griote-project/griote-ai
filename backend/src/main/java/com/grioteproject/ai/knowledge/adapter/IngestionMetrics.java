package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.knowledge.port.ChangeQueue;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;

/**
 * The freshness of the index (dossier, section 12, "ingestion queue lag"):
 * {@code griote_ai_ingestion_queue_pending} changes waiting, and
 * {@code griote_ai_ingestion_oldest_unfinished_seconds}, the age of the oldest job that neither
 * finished nor failed. Read at each scrape.
 */
public final class IngestionMetrics {

    private IngestionMetrics() {
    }

    public static void register(MeterRegistry registry, ChangeQueue queue, Supplier<Instant> oldestUnfinished, Clock clock) {
        Gauge.builder("griote.ai.ingestion.queue.pending", () -> safely(queue::pending))
                .description("Changes of the source queued and not yet applied").register(registry);
        Gauge.builder("griote.ai.ingestion.oldest_unfinished", () -> {
                    Instant oldest = oldestUnfinished.get();
                    return oldest == null ? 0 : Duration.between(oldest, clock.instant()).toSeconds();
                })
                .baseUnit("seconds").description("Age of the oldest ingestion job still running").register(registry);
    }

    private static double safely(Supplier<Long> value) {
        try {
            return value.get();
        } catch (RuntimeException unavailable) {
            return Double.NaN;
        }
    }
}
