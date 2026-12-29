package com.grioteproject.ai.intelligence.retrieval;

import java.util.List;

public record RetrievalResult(Status status, List<Passage> passages) {

    public enum Status {
        FOUND,
        NO_MATCH,
        /** The corpus or Griote Platform cannot be reached: the answer goes on without sources. */
        UNAVAILABLE
    }

    public RetrievalResult {
        passages = List.copyOf(passages);
    }

    public static RetrievalResult unavailable() {
        return new RetrievalResult(Status.UNAVAILABLE, List.of());
    }
}
