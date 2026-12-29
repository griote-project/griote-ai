package com.grioteproject.ai.intelligence.prompt.adapter;

import com.grioteproject.ai.intelligence.prompt.PromptProfile;
import com.grioteproject.ai.intelligence.prompt.PromptRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

/** Reads {@code <location>/<profile>/<version>.md} once, at startup: a missing profile stops the boot. */
public class ResourcePromptRepository implements PromptRepository {

    private final PromptProfile active;

    public ResourcePromptRepository(ResourceLoader resources, PromptProperties properties) {
        String path = properties.location().replaceAll("/+$", "") + "/" + properties.profile() + "/" + properties.version() + ".md";
        Resource resource = resources.getResource(path);
        if (!resource.exists()) {
            throw new IllegalStateException("prompt profile not found: " + path);
        }
        try {
            String template = resource.getContentAsString(StandardCharsets.UTF_8);
            this.active = new PromptProfile(properties.profile(), properties.version(), template);
        } catch (IOException exception) {
            throw new UncheckedIOException("cannot read prompt profile " + path, exception);
        }
    }

    @Override
    public PromptProfile active() {
        return active;
    }
}
