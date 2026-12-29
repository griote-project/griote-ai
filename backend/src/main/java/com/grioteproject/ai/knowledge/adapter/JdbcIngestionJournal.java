package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.knowledge.port.IngestionJournal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcIngestionJournal implements IngestionJournal {

    private static final int ERROR_LIMIT = 500;

    private final JdbcClient jdbc;

    JdbcIngestionJournal(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public UUID start(String sourceRef, Instant at) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO kb.ingestion_job (id, source_ref, state, started_at, updated_at)
                VALUES (:id, :ref, 'STARTED', :at, :at)""")
                .param("id", id).param("ref", sourceRef).param("at", Timestamp.from(at)).update();
        return id;
    }

    @Override
    public void advance(UUID jobId, State state, Integer chunks, Instant at) {
        jdbc.sql("UPDATE kb.ingestion_job SET state = :state, chunks = COALESCE(:chunks, chunks), updated_at = :at WHERE id = :id")
                .param("state", state.name()).param("chunks", chunks).param("at", Timestamp.from(at)).param("id", jobId).update();
    }

    @Override
    public void fail(UUID jobId, String error, Instant at) {
        String bounded = error == null ? null : error.substring(0, Math.min(error.length(), ERROR_LIMIT));
        jdbc.sql("UPDATE kb.ingestion_job SET state = 'FAILED', error = :error, updated_at = :at WHERE id = :id")
                .param("error", bounded).param("at", Timestamp.from(at)).param("id", jobId).update();
    }

    @Override
    public Instant oldestUnfinished() {
        return jdbc.sql("SELECT min(started_at) FROM kb.ingestion_job WHERE state IN ('STARTED', 'FETCHED', 'CHUNKED', 'EMBEDDED')")
                .query((row, number) -> {
                    Timestamp started = row.getTimestamp(1);
                    return started == null ? null : started.toInstant();
                })
                .single();
    }
}
