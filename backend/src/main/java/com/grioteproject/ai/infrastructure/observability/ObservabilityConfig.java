package com.grioteproject.ai.infrastructure.observability;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ModelPrice.class)
class ObservabilityConfig {
}
