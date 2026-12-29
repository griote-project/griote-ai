package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.knowledge.CorpusSynchronizer;
import com.grioteproject.ai.knowledge.SyncReport;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * When the corpus is synchronised: at startup when asked, and on a cron ("-", the default, turns
 * it off). Never two runs at once. Logs counts only, never a work's content.
 */
@Component
class KnowledgeSyncJob {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeSyncJob.class);

    private final CorpusSynchronizer synchronizer;
    private final boolean onStartup;
    private final AtomicBoolean running = new AtomicBoolean();

    KnowledgeSyncJob(CorpusSynchronizer synchronizer, @Value("${griote.knowledge.sync.on-startup:false}") boolean onStartup) {
        this.synchronizer = synchronizer;
        this.onStartup = onStartup;
    }

    @EventListener(ApplicationReadyEvent.class)
    void atStartup() {
        if (onStartup) {
            // Off the main thread: the service answers while the corpus is indexed.
            Thread.ofVirtual().name("knowledge-sync").start(this::run);
        }
    }

    @Scheduled(cron = "${griote.knowledge.sync.cron:-}", zone = "UTC")
    void onSchedule() {
        run();
    }

    void run() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        try {
            SyncReport report = synchronizer.synchronize();
            if (report.skipped()) {
                log.info("knowledge sync skipped: no embedding model is configured");
            } else {
                log.info("knowledge sync: {} indexed, {} unchanged, {} withdrawn, {} failed",
                        report.indexed(), report.unchanged(), report.deleted(), report.failed());
            }
        } catch (RuntimeException exception) {
            log.error("knowledge sync failed", exception);
        } finally {
            running.set(false);
        }
    }
}
