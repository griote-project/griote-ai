-- The knowledge base (dossier, section 9), apart from the conversational context of ops.
-- Vectors use pgvector and its HNSW index (Malkov and Yashunin, 2020); full text uses the French
-- dictionary; the two rankings are fused at query time (reciprocal rank fusion, Cormack et al., 2009).
CREATE EXTENSION IF NOT EXISTS vector WITH SCHEMA public;

CREATE TABLE kb.document (
    id                uuid PRIMARY KEY,
    source_ref        text        NOT NULL UNIQUE,
    title             text        NOT NULL,
    authors           text[]      NOT NULL DEFAULT '{}',
    discipline        text,
    license           text,
    url               text,
    content_hash      text        NOT NULL,
    source_updated_at timestamptz NOT NULL,
    -- Null while the document is (re)indexed: search ignores it until its chunks and vectors are in.
    indexed_at        timestamptz
);

-- One row per ingestion of a work. Each step moves the state on, so that an interrupted job is
-- visible and the next synchronisation picks the work up again (dossier, section 9).
CREATE TABLE kb.ingestion_job (
    id         uuid PRIMARY KEY,
    source_ref text        NOT NULL,
    state      text        NOT NULL CHECK (state IN ('STARTED', 'FETCHED', 'CHUNKED', 'EMBEDDED', 'INDEXED',
                                                      'UNCHANGED', 'DELETED', 'FAILED')),
    error      text,
    chunks     int,
    started_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL
);

CREATE INDEX ingestion_job_by_work ON kb.ingestion_job (source_ref, started_at DESC);

CREATE TABLE kb.chunk (
    id          uuid PRIMARY KEY,
    document_id uuid NOT NULL REFERENCES kb.document (id) ON DELETE CASCADE,
    ordinal     int  NOT NULL CHECK (ordinal >= 0),
    locator     text,
    content     text NOT NULL CHECK (length(content) > 0),
    token_count int  NOT NULL,
    lexemes     tsvector GENERATED ALWAYS AS (to_tsvector('french', content)) STORED,
    UNIQUE (document_id, ordinal)
);

CREATE INDEX chunk_lexemes ON kb.chunk USING gin (lexemes);

-- 1,024 dimensions: Qwen3-Embedding-0.6B and BGE-M3 (D-23), under the 2,000 of ADR-06. Another
-- model with another dimension is a new migration and a full re-indexing.
CREATE TABLE kb.chunk_embedding (
    chunk_id  uuid PRIMARY KEY REFERENCES kb.chunk (id) ON DELETE CASCADE,
    model     text NOT NULL,
    embedding public.vector(1024) NOT NULL
);

CREATE INDEX chunk_embedding_hnsw ON kb.chunk_embedding USING hnsw (embedding public.vector_cosine_ops);
