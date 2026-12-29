package com.grioteproject.ai.intelligence.context;

import java.util.Objects;

public record HistoryTurn(Speaker speaker, String text) {

    public HistoryTurn {
        Objects.requireNonNull(speaker, "speaker");
        Objects.requireNonNull(text, "text");
    }
}
