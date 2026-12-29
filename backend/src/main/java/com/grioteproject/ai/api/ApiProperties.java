package com.grioteproject.ai.api;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("griote.api")
public record ApiProperties(@DefaultValue("180s") Duration answerTimeout) {
}
