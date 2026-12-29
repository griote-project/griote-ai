package com.grioteproject.ai.integration;

import java.time.Instant;
import java.util.List;

/** A work as Griote AI understands it, whatever the source: the only shape knowledge indexes. */
public record CanonicalWork(String sourceRef, String title, List<String> authors, String discipline,
                            String license, String status, Instant updatedAt) {

    public CanonicalWork {
        authors = List.copyOf(authors);
    }
}
