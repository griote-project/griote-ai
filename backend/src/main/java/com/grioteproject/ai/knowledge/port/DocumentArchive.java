package com.grioteproject.ai.knowledge.port;

/**
 * Where the original file of an indexed work is kept (ADR-10: S3 object storage), under
 * source/ref/content_hash (dossier, section 9): keeping the same file twice is one object, and a
 * document always points to the exact bytes its chunks were cut from.
 */
public interface DocumentArchive {

    /** Returns the key of the stored object, or null when no archive is configured. */
    String keep(String sourceRef, String contentHash, String mediaType, byte[] content);
}
