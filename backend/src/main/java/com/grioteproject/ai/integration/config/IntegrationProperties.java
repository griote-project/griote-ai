package com.grioteproject.ai.integration.config;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code source}: none; local, a folder of Markdown or PDF works; or platform, the v1 API of
 * Griote Platform with a service token.
 */
@ConfigurationProperties("griote.integration")
record IntegrationProperties(@DefaultValue("none") Source source, @DefaultValue Local local, @DefaultValue Platform platform) {

    enum Source {
        NONE,
        LOCAL,
        PLATFORM
    }

    record Local(Path path) {
    }

    /** {@code accessCacheTtl}: how long an access decision is reused (with Valkey only). */
    record Platform(URI baseUrl, String token, @DefaultValue("3s") Duration connectTimeout,
                    @DefaultValue("20s") Duration readTimeout, @DefaultValue("60s") Duration accessCacheTtl) {
    }
}
