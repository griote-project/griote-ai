package com.grioteproject.ai.intelligence.context.adapter;

import com.grioteproject.ai.intelligence.context.ContextAssembler;
import com.grioteproject.ai.intelligence.context.ContextWindow;
import com.grioteproject.ai.intelligence.context.HistoryTurn;
import com.grioteproject.ai.intelligence.context.TokenEstimator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Keeps the most recent turns that fit the budget. Recent turns sit next to the question, where
 * models use context best (Liu et al., 2024, "Lost in the Middle"). Older turns are dropped and
 * counted; summarising them instead, as MemGPT (Packer et al., 2023) pages memory out, is the
 * next implementation of this port.
 */
public class SlidingWindowContextAssembler implements ContextAssembler {

    @Override
    public ContextWindow assemble(List<HistoryTurn> history, int tokenBudget) {
        List<HistoryTurn> kept = new ArrayList<>();
        int used = 0;
        for (int index = history.size() - 1; index >= 0; index--) {
            int cost = TokenEstimator.estimate(history.get(index).text());
            if (used + cost > tokenBudget) {
                break;
            }
            kept.add(history.get(index));
            used += cost;
        }
        Collections.reverse(kept);
        return new ContextWindow(kept, history.size() - kept.size(), used);
    }
}
