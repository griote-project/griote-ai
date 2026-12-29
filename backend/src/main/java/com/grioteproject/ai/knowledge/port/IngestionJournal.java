package com.grioteproject.ai.knowledge.port;

import java.time.Instant;
import java.util.UUID;

/** kb.ingestion_job: each step of each ingestion, so that a stopped job shows where it stopped. */
public interface IngestionJournal {

    enum State {
        STARTED,
        FETCHED,
        CHUNKED,
        EMBEDDED,
        INDEXED,
        UNCHANGED,
        DELETED,
        FAILED
    }

    UUID start(String sourceRef, Instant at);

    void advance(UUID jobId, State state, Integer chunks, Instant at);

    /** {@code error} names what failed; it never holds the content of a work. */
    void fail(UUID jobId, String error, Instant at);

    /** When the oldest job still in progress started, or null: a job stuck there is a stuck ingestion. */
    Instant oldestUnfinished();
}
