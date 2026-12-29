package com.grioteproject.ai.knowledge;

/** One passage of an indexed work. {@code score} only orders the hits of one search. */
public record SearchHit(String sourceRef, String title, String excerpt, String locator, String url, double score) {
}
