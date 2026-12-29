package com.grioteproject.ai.intelligence.intent;

import java.util.Objects;

/**
 * The route of a question. {@code needsSources} is the retrieval decision of the pipeline:
 * retrieving only when the question calls for it follows Adaptive-RAG (Jeong et al., 2024) and
 * Self-RAG (Asai et al., 2024), both showing that always retrieving costs accuracy and time on
 * questions that do not need it. See docs/references.md.
 */
public record Intent(ResearchIntent kind, boolean needsSources, double confidence) {

    public Intent {
        Objects.requireNonNull(kind, "kind");
        if (confidence < 0 || confidence > 1) {
            throw new IllegalArgumentException("confidence is between 0 and 1");
        }
    }
}
