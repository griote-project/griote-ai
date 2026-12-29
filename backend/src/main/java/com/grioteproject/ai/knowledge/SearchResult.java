package com.grioteproject.ai.knowledge;

import java.util.List;

/**
 * {@code lexicalOnly}: the embedding model could not be reached and only the full-text ranking
 * was used. The answer degrades instead of failing (dossier, section 11: availability).
 */
public record SearchResult(List<SearchHit> hits, boolean lexicalOnly) {

    public SearchResult {
        hits = List.copyOf(hits);
    }
}
