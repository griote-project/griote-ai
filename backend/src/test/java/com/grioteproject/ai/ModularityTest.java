package com.grioteproject.ai;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTest {

    @Test
    @DisplayName("modules reach each other only through their public API, without cycles (ADR-02)")
    void modulesRespectTheirBoundaries() {
        ApplicationModules.of(GrioteAiApplication.class).verify();
    }
}
