-- What the per-user quota counts (dossier, section 11: cost). Not tied to conversations, so that
-- deleting one does not give the questions back. No text: a user and an instant.
CREATE TABLE ops.question_ledger (
    id       bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id  uuid        NOT NULL REFERENCES ops.user_ref (id) ON DELETE CASCADE,
    asked_at timestamptz NOT NULL
);

CREATE INDEX question_ledger_user_asked_at ON ops.question_ledger (user_id, asked_at);
