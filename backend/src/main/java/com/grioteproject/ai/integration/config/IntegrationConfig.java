package com.grioteproject.ai.integration.config;

import com.grioteproject.ai.integration.ScientificSourceConnector;
import com.grioteproject.ai.integration.WorkAccessCache;
import com.grioteproject.ai.integration.adapter.CachedAccessConnector;
import com.grioteproject.ai.integration.adapter.GriotePlatformConnector;
import com.grioteproject.ai.integration.adapter.LocalFolderConnector;
import com.grioteproject.ai.integration.adapter.NoSourceConnector;
import java.net.http.HttpClient;
import java.util.concurrent.Executors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(IntegrationProperties.class)
class IntegrationConfig {

    private final IntegrationProperties properties;
    private final boolean valkey;
    private final ObjectProvider<StringRedisTemplate> templates;

    IntegrationConfig(IntegrationProperties properties, @Value("${griote.valkey.enabled:false}") boolean valkey,
                      ObjectProvider<StringRedisTemplate> templates) {
        this.properties = properties;
        this.valkey = valkey;
        this.templates = templates;
    }

    @Bean
    ScientificSourceConnector scientificSourceConnector() {
        ScientificSourceConnector source = switch (properties.source()) {
            case NONE -> new NoSourceConnector();
            case LOCAL -> {
                if (properties.local().path() == null) {
                    throw new IllegalStateException("griote.integration.source=local needs griote.integration.local.path");
                }
                yield new LocalFolderConnector(properties.local().path());
            }
            case PLATFORM -> new GriotePlatformConnector(platformClient(properties.platform()));
        };
        return properties.source() == IntegrationProperties.Source.PLATFORM && valkey
                ? new CachedAccessConnector(source, templates.getObject(), properties.platform().accessCacheTtl())
                : source;
    }

    @Bean
    WorkAccessCache workAccessCache(ScientificSourceConnector connector) {
        return connector instanceof WorkAccessCache cache ? cache : WorkAccessCache.NONE;
    }

    /** HTTP/2 when the platform offers it, virtual threads, and bounded waits: a slow platform never holds an answer. */
    private static RestClient platformClient(IntegrationProperties.Platform platform) {
        if (platform.baseUrl() == null || platform.token() == null || platform.token().isBlank()) {
            throw new IllegalStateException("griote.integration.source=platform needs griote.integration.platform.base-url and token");
        }
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_2)
                .connectTimeout(platform.connectTimeout())
                .executor(Executors.newVirtualThreadPerTaskExecutor())
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(platform.readTimeout());
        return RestClient.builder()
                .requestFactory(factory)
                .baseUrl(platform.baseUrl().toString())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + platform.token())
                .build();
    }
}
