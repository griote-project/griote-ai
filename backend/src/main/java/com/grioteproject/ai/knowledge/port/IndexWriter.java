package com.grioteproject.ai.knowledge.port;

import com.grioteproject.ai.knowledge.domain.TextChunk;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** The write side of the kb schema. Only the ingestion uses it (dossier, section 5). */
public interface IndexWriter {

    /** The dimension of kb.chunk_embedding (V4), under the 2,000 of ADR-06. */
    int VECTOR_DIMENSIONS = 1024;

    Optional<IndexedDocument> find(String sourceRef);

    /** Stores the metadata and forgets the old chunks; the document stays out of search until marked indexed. */
    UUID begin(DocumentRecord document);

    void addChunks(UUID documentId, List<TextChunk> chunks);

    /** The chunks of the document that still have no vector: where an interrupted ingestion resumes. */
    List<PendingChunk> withoutEmbedding(UUID documentId);

    void addEmbeddings(String model, Map<UUID, float[]> vectors);

    void markIndexed(UUID documentId, Instant at);

    void delete(String sourceRef);

    Set<String> sourceRefs();

    record IndexedDocument(UUID id, String contentHash, boolean indexed) {
    }

    /** {@code fileKey}: the original in the document archive, null when none is configured. */
    record DocumentRecord(String sourceRef, String title, List<String> authors, String discipline, String license,
                          String url, String contentHash, Instant sourceUpdatedAt, String mediaType, String fileKey) {

        public DocumentRecord {
            authors = List.copyOf(authors);
        }
    }

    record PendingChunk(UUID id, String title, String locator, String content) {
    }
}
