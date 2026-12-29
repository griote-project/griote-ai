package com.grioteproject.ai.integration;

/** One file of a work, as {@code GET /v1/works/{id}/files/{fileId}} serves it. */
public record WorkFile(String id, String mediaType) {
}
