package com.grioteproject.ai.orchestration;

/** A document given to the model; {@code number} is the n of its citations {@code [n]}. */
public record SourceRef(int number, String sourceId, String title, String locator, String url) {
}
