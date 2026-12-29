package com.grioteproject.ai.knowledge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("griote.knowledge")
record KnowledgeProperties(@DefaultValue Chunking chunking, @DefaultValue Search search) {

    /** About 350 tokens a passage: a few paragraphs, enough to stand alone when cited. */
    record Chunking(@DefaultValue("350") int targetTokens, @DefaultValue("600") int maxTokens, @DefaultValue("80") int overlapTokens) {
    }

    /** {@code minSimilarity}: the cosine similarity a passage needs to be cited; tune it per embedding model. */
    record Search(@DefaultValue("20") int candidates, @DefaultValue("0.45") double minSimilarity, @DefaultValue("2") int maxPerWork) {
    }
}
