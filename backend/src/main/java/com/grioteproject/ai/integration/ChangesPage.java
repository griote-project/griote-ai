package com.grioteproject.ai.integration;

import java.util.List;

/** {@code nextCursor} is null on the last page. */
public record ChangesPage(List<WorkChange> changes, String nextCursor) {

    public ChangesPage {
        changes = List.copyOf(changes);
    }
}
