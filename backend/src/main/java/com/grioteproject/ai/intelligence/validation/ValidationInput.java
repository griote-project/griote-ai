package com.grioteproject.ai.intelligence.validation;

import java.util.List;

/**
 * {@code sources}: the excerpts the model was given, in citation order ([1] is the first);
 * {@code canary}: the secret of the prompt.
 */
public record ValidationInput(String answer, List<String> sources, String canary) {

    public ValidationInput {
        sources = List.copyOf(sources);
    }

    public int sourceCount() {
        return sources.size();
    }
}
