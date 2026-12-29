package com.grioteproject.ai.knowledge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("griote.knowledge")
record KnowledgeProperties(@DefaultValue Chunking chunking, @DefaultValue Search search, @DefaultValue Ingestion ingestion) {

    /** About 350 tokens a passage: a few paragraphs, enough to stand alone when cited. */
    record Chunking(@DefaultValue("350") int targetTokens, @DefaultValue("600") int maxTokens, @DefaultValue("80") int overlapTokens) {
    }

    /**
     * Cosine similarities, to tune per embedding model: under {@code minSimilarity} a passage is
     * never cited; from {@code confidentSimilarity} it is cited without the full text agreeing.
     */
    record Search(@DefaultValue("40") int candidates, @DefaultValue("0.45") double minSimilarity,
                  @DefaultValue("0.6") double confidentSimilarity, @DefaultValue("2") int maxPerWork) {
    }

    /** {@code maxFileBytes}: a thesis with figures is often tens of megabytes. */
    record Ingestion(@DefaultValue("52428800") int maxFileBytes) {
    }
}
