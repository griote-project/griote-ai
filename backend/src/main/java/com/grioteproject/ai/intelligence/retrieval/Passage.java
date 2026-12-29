package com.grioteproject.ai.intelligence.retrieval;

import java.util.Objects;

/** An excerpt of an indexed work the user is allowed to read. */
public record Passage(String sourceId, String title, String excerpt, String locator, String url, double score) {

    public Passage {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(excerpt, "excerpt");
    }
}
