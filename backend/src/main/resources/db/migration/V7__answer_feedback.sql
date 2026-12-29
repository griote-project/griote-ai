-- The quality channel of the dossier (section 12): what users think of each answer. No text,
-- so that it can be kept and analysed with the traces; it goes when the answer goes.
CREATE TABLE ops.answer_feedback (
    message_id uuid        PRIMARY KEY REFERENCES ops.message (id) ON DELETE CASCADE,
    rating     text        NOT NULL CHECK (rating IN ('UP', 'DOWN')),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL
);
