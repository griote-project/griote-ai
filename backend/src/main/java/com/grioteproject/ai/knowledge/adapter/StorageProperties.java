package com.grioteproject.ai.knowledge.adapter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The S3 object storage of ADR-10: Garage, self-hosted, in dev and in production. Any S3 server
 * works; {@code pathStyle} is what self-hosted servers expect.
 */
@ConfigurationProperties("griote.storage")
public record StorageProperties(
        @DefaultValue("none") Provider provider,
        String endpoint,
        @DefaultValue("garage") String region,
        @DefaultValue("griote-ai-works") String bucket,
        String accessKey,
        String secretKey,
        @DefaultValue("true") boolean pathStyle) {

    public enum Provider {
        NONE,
        S3
    }
}
