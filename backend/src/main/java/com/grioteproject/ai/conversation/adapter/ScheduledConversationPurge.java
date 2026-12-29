package com.grioteproject.ai.conversation.adapter;

import com.grioteproject.ai.conversation.application.ConversationRetention;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Runs the retention once a day. Every replica may run it: the delete is idempotent. */
@Component
class ScheduledConversationPurge {

    private static final Logger log = LoggerFactory.getLogger(ScheduledConversationPurge.class);

    private final ConversationRetention retention;

    ScheduledConversationPurge(ConversationRetention retention) {
        this.retention = retention;
    }

    @Scheduled(cron = "${griote.conversation.purge-cron:0 30 3 * * *}", zone = "UTC")
    void purge() {
        int deleted = retention.purge();
        if (deleted > 0) {
            log.info("retention: {} inactive conversations deleted", deleted);
        }
    }
}
