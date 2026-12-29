package com.grioteproject.ai.intelligence.context;

import java.util.List;

public interface ContextAssembler {

    /** @param history oldest first, without the question being answered */
    ContextWindow assemble(List<HistoryTurn> history, int tokenBudget);
}
