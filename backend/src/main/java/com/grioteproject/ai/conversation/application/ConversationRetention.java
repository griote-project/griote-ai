package com.grioteproject.ai.conversation.application;

import com.grioteproject.ai.conversation.port.ConversationStore;
import java.time.Clock;
import java.time.Duration;

/**
 * How long an inactive conversation is kept (dossier, section 11: "rétention des conversations
 * configurable"). Zero days keeps them all. Inactive means not updated: a conversation someone
 * still writes in is never purged, however old it is.
 */
public class ConversationRetention {

    private final ConversationStore store;
    private final Clock clock;
    private final int days;

    public ConversationRetention(ConversationStore store, Clock clock, int days) {
        if (days < 0) {
            throw new IllegalArgumentException("retention days must be zero or positive");
        }
        this.store = store;
        this.clock = clock;
        this.days = days;
    }

    /** @return how many conversations were deleted */
    public int purge() {
        if (days == 0) {
            return 0;
        }
        return store.deleteInactiveBefore(clock.instant().minus(Duration.ofDays(days)));
    }
}
