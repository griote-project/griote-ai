package com.grioteproject.ai.knowledge.port;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** The read side of the kb schema. It only ever sees documents whose indexing is complete. */
public interface IndexReader {

    boolean hasIndexedDocuments();

    /** Nearest chunks by cosine similarity, best first; {@code score} is the similarity, at most 1. */
    List<Ranked> nearest(float[] vector, int limit);

    /** Chunks sharing at least one lexeme with the text (French dictionary), best full-text rank first. */
    List<Ranked> lexical(String text, int limit);

    List<StoredChunk> load(Collection<UUID> chunkIds);

    record Ranked(UUID chunkId, UUID documentId, double score) {
    }

    record StoredChunk(UUID chunkId, UUID documentId, String sourceRef, String title, String locator, String content, String url) {
    }
}
