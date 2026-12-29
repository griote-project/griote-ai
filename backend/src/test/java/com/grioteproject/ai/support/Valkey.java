package com.grioteproject.ai.support;

import java.time.Duration;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/** A real Valkey for the {@code *IT} of the Valkey adapters, started once per JVM like PostgreSQL. */
public final class Valkey {

    private static final GenericContainer<?> CONTAINER = new GenericContainer<>(DockerImageName.parse("valkey/valkey:9.2-alpine"))
            .withExposedPorts(6379);

    private static StringRedisTemplate template;

    private Valkey() {
    }

    public static synchronized StringRedisTemplate template() {
        if (template == null) {
            CONTAINER.start();
            // The command timeout of application.yml: blocking reads must stay under it.
            LettuceConnectionFactory factory = new LettuceConnectionFactory(
                    new RedisStandaloneConfiguration(CONTAINER.getHost(), CONTAINER.getMappedPort(6379)),
                    LettuceClientConfiguration.builder().commandTimeout(Duration.ofSeconds(2)).build());
            factory.afterPropertiesSet();
            factory.start();
            template = new StringRedisTemplate(factory);
        }
        return template;
    }
}
