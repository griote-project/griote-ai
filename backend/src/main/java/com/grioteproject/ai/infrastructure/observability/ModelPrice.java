package com.grioteproject.ai.infrastructure.observability;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Dollars per million tokens of the configured model: zero for a self-hosted or free one (D-23). */
@ConfigurationProperties("griote.observability.price")
record ModelPrice(@DefaultValue("0") double inputPerMillion, @DefaultValue("0") double outputPerMillion) {

    double of(int tokensIn, int tokensOut) {
        return (tokensIn * inputPerMillion + tokensOut * outputPerMillion) / 1_000_000d;
    }
}
