package com.grioteproject.ai.integration.config;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** {@code source}: none, or local (a folder of Markdown works) until Griote Platform's v1 API exists. */
@ConfigurationProperties("griote.integration")
record IntegrationProperties(@DefaultValue("none") Source source, @DefaultValue Local local) {

    enum Source {
        NONE,
        LOCAL
    }

    record Local(Path path) {
    }
}
