package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.knowledge.domain.TextChunk;
import com.grioteproject.ai.knowledge.port.IndexReader;
import com.grioteproject.ai.knowledge.port.IndexWriter;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * The kb schema on PostgreSQL (ADR-04). Vectors travel as pgvector's text form, so no driver
 * extension is needed; pgvector's operator is written {@code OPERATOR(public.<=>)} so that it
 * resolves whatever the search path.
 */
@Repository
class JdbcKnowledgeIndex implements IndexWriter, IndexReader {

    static final int EF_SEARCH = 100;

    private static final String INDEXED = "d.indexed_at IS NOT NULL";

    private final JdbcClient jdbc;

    JdbcKnowledgeIndex(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<IndexedDocument> find(String sourceRef) {
        return jdbc.sql("SELECT id, content_hash, indexed_at IS NOT NULL AS indexed FROM kb.document WHERE source_ref = :ref")
                .param("ref", sourceRef)
                .query((row, number) -> new IndexedDocument(row.getObject("id", UUID.class), row.getString("content_hash"), row.getBoolean("indexed")))
                .optional();
    }

    @Override
    @Transactional
    public UUID begin(DocumentRecord document) {
        UUID id = jdbc.sql("""
                INSERT INTO kb.document (id, source_ref, title, authors, discipline, license, url, content_hash, source_updated_at,
                                         media_type, file_key, indexed_at)
                VALUES (:id, :ref, :title, :authors, :discipline, :license, :url, :hash, :updatedAt, :mediaType, :fileKey, NULL)
                ON CONFLICT (source_ref) DO UPDATE SET title = EXCLUDED.title, authors = EXCLUDED.authors,
                    discipline = EXCLUDED.discipline, license = EXCLUDED.license, url = EXCLUDED.url,
                    content_hash = EXCLUDED.content_hash, source_updated_at = EXCLUDED.source_updated_at,
                    media_type = EXCLUDED.media_type, file_key = EXCLUDED.file_key, indexed_at = NULL
                RETURNING id""")
                .param("id", UUID.randomUUID())
                .param("ref", document.sourceRef())
                .param("mediaType", document.mediaType())
                .param("fileKey", document.fileKey())
                .param("title", document.title())
                .param("authors", document.authors().toArray(String[]::new))
                .param("discipline", document.discipline())
                .param("license", document.license())
                .param("url", document.url())
                .param("hash", document.contentHash())
                .param("updatedAt", Timestamp.from(document.sourceUpdatedAt()))
                .query(UUID.class)
                .single();
        // Their embeddings go with them (ON DELETE CASCADE).
        jdbc.sql("DELETE FROM kb.chunk WHERE document_id = :id").param("id", id).update();
        return id;
    }

    @Override
    @Transactional
    public void addChunks(UUID documentId, List<TextChunk> chunks) {
        for (TextChunk chunk : chunks) {
            jdbc.sql("""
                    INSERT INTO kb.chunk (id, document_id, ordinal, locator, content, token_count)
                    VALUES (:id, :documentId, :ordinal, :locator, :content, :tokens)""")
                    .param("id", UUID.randomUUID())
                    .param("documentId", documentId)
                    .param("ordinal", chunk.ordinal())
                    .param("locator", chunk.locator())
                    .param("content", chunk.content())
                    .param("tokens", chunk.tokenCount())
                    .update();
        }
    }

    @Override
    public List<PendingChunk> withoutEmbedding(UUID documentId) {
        return jdbc.sql("""
                SELECT c.id, d.title, c.locator, c.content
                FROM kb.chunk c JOIN kb.document d ON d.id = c.document_id
                LEFT JOIN kb.chunk_embedding e ON e.chunk_id = c.id
                WHERE c.document_id = :id AND e.chunk_id IS NULL
                ORDER BY c.ordinal""")
                .param("id", documentId)
                .query((row, number) -> new PendingChunk(row.getObject("id", UUID.class), row.getString("title"),
                        row.getString("locator"), row.getString("content")))
                .list();
    }

    @Override
    @Transactional
    public void addEmbeddings(String model, Map<UUID, float[]> vectors) {
        vectors.forEach((chunkId, vector) -> jdbc.sql("""
                        INSERT INTO kb.chunk_embedding (chunk_id, model, embedding) VALUES (:id, :model, CAST(:vector AS public.vector))
                        ON CONFLICT (chunk_id) DO UPDATE SET model = EXCLUDED.model, embedding = EXCLUDED.embedding""")
                .param("id", chunkId)
                .param("model", model)
                .param("vector", literal(vector))
                .update());
    }

    @Override
    public void markIndexed(UUID documentId, Instant at) {
        jdbc.sql("UPDATE kb.document SET indexed_at = :at WHERE id = :id").param("at", Timestamp.from(at)).param("id", documentId).update();
    }

    @Override
    public void delete(String sourceRef) {
        jdbc.sql("DELETE FROM kb.document WHERE source_ref = :ref").param("ref", sourceRef).update();
    }

    @Override
    public Set<String> sourceRefs() {
        return new HashSet<>(jdbc.sql("SELECT source_ref FROM kb.document").query(String.class).list());
    }

    @Override
    public boolean hasIndexedDocuments() {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM kb.document d WHERE " + INDEXED + ")").query(Boolean.class).single();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Ranked> nearest(float[] vector, int limit) {
        // The filter on indexed documents applies after the HNSW scan: without an iterative scan
        // (pgvector 0.8) a filtered query can return fewer rows than asked. ef_search above the
        // default 40 trades a little latency for recall; both settings last for this transaction.
        jdbc.sql("SELECT set_config('hnsw.ef_search', :ef, true), set_config('hnsw.iterative_scan', 'relaxed_order', true)")
                .param("ef", String.valueOf(Math.max(EF_SEARCH, limit)))
                .query((row, number) -> 1)
                .single();
        return jdbc.sql("""
                SELECT c.id, c.document_id, 1 - (e.embedding OPERATOR(public.<=>) CAST(:vector AS public.vector)) AS similarity
                FROM kb.chunk_embedding e
                JOIN kb.chunk c ON c.id = e.chunk_id
                JOIN kb.document d ON d.id = c.document_id
                WHERE %s
                ORDER BY e.embedding OPERATOR(public.<=>) CAST(:vector AS public.vector)
                LIMIT :limit""".formatted(INDEXED))
                .param("vector", literal(vector))
                .param("limit", limit)
                .query((row, number) -> new Ranked(row.getObject("id", UUID.class), row.getObject("document_id", UUID.class), row.getDouble("similarity")))
                .list();
    }

    @Override
    public List<Ranked> lexical(String text, int limit) {
        // Any lexeme of the question may match (OR), not all of them: a question is a sentence, not keywords.
        return jdbc.sql("""
                SELECT c.id, c.document_id, ts_rank_cd(c.lexemes, q.query) AS rank
                FROM kb.chunk c
                JOIN kb.document d ON d.id = c.document_id
                CROSS JOIN (SELECT to_tsquery('french', replace(plainto_tsquery('french', :text)::text, ' & ', ' | ')) AS query) q
                WHERE %s AND c.lexemes @@ q.query
                ORDER BY rank DESC
                LIMIT :limit""".formatted(INDEXED))
                .param("text", text)
                .param("limit", limit)
                .query((row, number) -> new Ranked(row.getObject("id", UUID.class), row.getObject("document_id", UUID.class), row.getDouble("rank")))
                .list();
    }

    @Override
    public List<StoredChunk> load(Collection<UUID> chunkIds) {
        if (chunkIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("""
                SELECT c.id, c.document_id, d.source_ref, d.title, c.locator, c.content, d.url
                FROM kb.chunk c JOIN kb.document d ON d.id = c.document_id
                WHERE c.id IN (:ids) AND %s""".formatted(INDEXED))
                .param("ids", chunkIds)
                .query((row, number) -> new StoredChunk(row.getObject("id", UUID.class), row.getObject("document_id", UUID.class),
                        row.getString("source_ref"), row.getString("title"), row.getString("locator"), row.getString("content"), row.getString("url")))
                .list();
    }

    static String literal(float[] vector) {
        if (vector.length != VECTOR_DIMENSIONS) {
            throw new IllegalArgumentException("a vector of " + vector.length + " dimensions, the index holds " + VECTOR_DIMENSIONS);
        }
        StringBuilder text = new StringBuilder(vector.length * 10).append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                text.append(',');
            }
            text.append(Float.toString(vector[i]));
        }
        return text.append(']').toString();
    }
}
