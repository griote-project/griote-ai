package com.grioteproject.ai.api;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code webhookSecret}: shared with Griote Platform, signs its webhooks (HMAC-SHA256); empty
 * refuses every webhook. {@code webhookTolerance}: how old a signed webhook may be, against replay.
 */
@ConfigurationProperties("griote.api")
public record ApiProperties(@DefaultValue("180s") Duration answerTimeout, String webhookSecret,
                            @DefaultValue("5m") Duration webhookTolerance, @DefaultValue("10m") Duration replayRetention) {
}
