package com.grioteproject.ai.integration.config;

import com.grioteproject.ai.integration.ScientificSourceConnector;
import com.grioteproject.ai.integration.adapter.LocalFolderConnector;
import com.grioteproject.ai.integration.adapter.NoSourceConnector;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(IntegrationProperties.class)
class IntegrationConfig {

    @Bean
    ScientificSourceConnector scientificSourceConnector(IntegrationProperties properties) {
        return switch (properties.source()) {
            case NONE -> new NoSourceConnector();
            case LOCAL -> {
                if (properties.local().path() == null) {
                    throw new IllegalStateException("griote.integration.source=local needs griote.integration.local.path");
                }
                yield new LocalFolderConnector(properties.local().path());
            }
        };
    }
}
