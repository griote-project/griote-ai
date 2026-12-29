package com.grioteproject.ai.integration;

import java.time.Instant;
import java.util.List;

/**
 * A work as Griote AI understands it, whatever the source: the only shape knowledge indexes.
 * {@code url} is where a reader opens the work (null when it has no public page); {@code files}
 * are what can be fetched and indexed.
 */
public record CanonicalWork(String sourceRef, String title, List<String> authors, String discipline,
                            String license, String status, String url, List<WorkFile> files, Instant updatedAt) {

    /** The status of a work that may be indexed and cited. */
    public static final String PUBLISHED = "PUBLISHED";

    public CanonicalWork {
        authors = List.copyOf(authors);
        files = List.copyOf(files);
    }

    public boolean published() {
        return PUBLISHED.equals(status);
    }
}
