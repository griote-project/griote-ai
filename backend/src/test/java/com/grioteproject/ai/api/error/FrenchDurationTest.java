package com.grioteproject.ai.api.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FrenchDurationTest {

    @Test
    @DisplayName("writes durations the way the user reads them, rounded up to the minute")
    void formats() {
        assertThat(ApiExceptionHandler.french(Duration.ZERO)).isEqualTo("1 minute");
        assertThat(ApiExceptionHandler.french(Duration.ofSeconds(61))).isEqualTo("2 minutes");
        assertThat(ApiExceptionHandler.french(Duration.ofMinutes(60))).isEqualTo("1 heure");
        assertThat(ApiExceptionHandler.french(Duration.ofMinutes(65))).isEqualTo("1 h 05 min");
        assertThat(ApiExceptionHandler.french(Duration.ofHours(24))).isEqualTo("24 heures");
    }
}
