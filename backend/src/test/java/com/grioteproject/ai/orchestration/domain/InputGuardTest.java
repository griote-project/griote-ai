package com.grioteproject.ai.orchestration.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InputGuardTest {

    private final InputGuard guard = new InputGuard(200);

    // Attacks and the legitimate questions that look like them: security/adversarial-inputs.csv,
    // replayed by AdversarialInputTest.

    @Test
    @DisplayName("refuses an empty or too long question")
    void refusesSize() {
        assertThat(guard.inspect("   ").accepted()).isFalse();
        assertThat(guard.inspect("a".repeat(201)).reason()).contains("200");
    }
}
