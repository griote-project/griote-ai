package com.grioteproject.ai.integration;

import java.io.InputStream;
import java.time.Instant;
import java.util.Optional;

/**
 * One interface for every source of works; Griote Platform is the first implementation
 * (GET /v1/works, GET /v1/works/{id}, GET /v1/works/{id}/files/{fileId}, POST /v1/access/check).
 * An unreachable source never blocks an answer: callers degrade to an answer without sources.
 */
public interface ScientificSourceConnector {

    ChangesPage listChanges(Instant updatedSince, String cursor);

    Optional<CanonicalWork> fetchMetadata(String sourceRef);

    /** The caller closes the stream. */
    InputStream fetchContent(String sourceRef, String fileId);

    /** Checked again at every answer, not only at indexing: rights change. */
    boolean isAccessible(String subject, String sourceRef);
}
