package com.grioteproject.ai.intelligence.prompt.adapter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code location} may point outside the jar (file:/etc/griote/prompts): a new profile or a
 * rollback is then a configuration change and a restart, not a release (ADR-08).
 */
@ConfigurationProperties("griote.prompts")
public record PromptProperties(
        @DefaultValue("classpath:prompts") String location,
        @DefaultValue("research-assistant") String profile,
        @DefaultValue("v1") String version) {
}
