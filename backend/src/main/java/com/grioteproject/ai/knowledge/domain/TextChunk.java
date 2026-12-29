package com.grioteproject.ai.knowledge.domain;

/** A passage of a work, the unit that is embedded, indexed and cited. */
public record TextChunk(int ordinal, String locator, String content, int tokenCount) {
}
