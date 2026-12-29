package com.grioteproject.ai.integration;

/** Forgets the access decisions kept on a work, when the source says its rights changed. */
public interface WorkAccessCache {

    WorkAccessCache NONE = sourceRef -> { };

    void invalidate(String sourceRef);
}
