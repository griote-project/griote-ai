package com.grioteproject.ai.intelligence.context;

import java.util.List;

/** The part of the history sent to the model, oldest first, and how much was left out. */
public record ContextWindow(List<HistoryTurn> turns, int omittedTurns, int estimatedTokens) {

    public ContextWindow {
        turns = List.copyOf(turns);
    }

    public static ContextWindow empty() {
        return new ContextWindow(List.of(), 0, 0);
    }
}
