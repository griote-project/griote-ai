package com.grioteproject.ai.integration;

import java.time.Instant;

public record WorkChange(String sourceRef, Kind kind, Instant occurredAt) {

    /** The webhooks work.updated, work.deleted and work.access_changed of the platform contract. */
    public enum Kind {
        UPDATED,
        DELETED,
        ACCESS_CHANGED
    }
}
