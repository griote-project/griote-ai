package com.grioteproject.ai.research.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("griote.research")
record ResearchProperties(@DefaultValue Quota quota) {

    record Quota(@DefaultValue("100") int maxQuestions, @DefaultValue("24h") Duration window) {
    }
}
