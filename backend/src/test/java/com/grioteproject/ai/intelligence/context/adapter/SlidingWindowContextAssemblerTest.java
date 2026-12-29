package com.grioteproject.ai.intelligence.context.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.grioteproject.ai.intelligence.context.ContextWindow;
import com.grioteproject.ai.intelligence.context.HistoryTurn;
import com.grioteproject.ai.intelligence.context.Speaker;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SlidingWindowContextAssemblerTest {

    private final SlidingWindowContextAssembler assembler = new SlidingWindowContextAssembler();

    @Test
    @DisplayName("keeps the most recent turns that fit, in their order")
    void keepsMostRecent() {
        List<HistoryTurn> history = List.of(
                new HistoryTurn(Speaker.USER, "a".repeat(40)),
                new HistoryTurn(Speaker.ASSISTANT, "b".repeat(40)),
                new HistoryTurn(Speaker.USER, "c".repeat(40)));

        ContextWindow window = assembler.assemble(history, 20);

        assertThat(window.turns()).extracting(HistoryTurn::text).containsExactly("b".repeat(40), "c".repeat(40));
        assertThat(window.omittedTurns()).isEqualTo(1);
        assertThat(window.estimatedTokens()).isEqualTo(20);
    }

    @Test
    @DisplayName("keeps everything when the budget allows")
    void keepsAll() {
        ContextWindow window = assembler.assemble(List.of(new HistoryTurn(Speaker.USER, "court")), 1000);
        assertThat(window.omittedTurns()).isZero();
        assertThat(window.turns()).hasSize(1);
    }
}
