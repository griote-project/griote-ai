-- The original file of a document: its format and its key in the object storage (ADR-10).
-- file_key is null when no object storage is configured.
ALTER TABLE kb.document
    ADD COLUMN media_type text,
    ADD COLUMN file_key   text;

-- The age of the oldest unfinished job, read at each metrics scrape: a partial index keeps it
-- cheap however long the journal grows.
CREATE INDEX ingestion_job_unfinished ON kb.ingestion_job (started_at)
    WHERE state IN ('STARTED', 'FETCHED', 'CHUNKED', 'EMBEDDED');
