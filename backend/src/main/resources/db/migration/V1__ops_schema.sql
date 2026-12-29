-- Operational data of Griote AI (dossier, section 9): who asks, what was said, how each answer was made.
-- The knowledge base (schema kb) comes with the knowledge module, in its own migrations.

CREATE TABLE ops.user_ref (
    id               uuid        PRIMARY KEY,
    external_subject text        NOT NULL UNIQUE,
    role             text        NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    created_at       timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE ops.conversation (
    id         uuid        PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES ops.user_ref (id) ON DELETE CASCADE,
    title      text        NOT NULL CHECK (length(title) BETWEEN 1 AND 120),
    use_case   text        NOT NULL DEFAULT 'RESEARCH',
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL
);

-- The history list: a user's conversations, most recent first.
CREATE INDEX conversation_user_updated_idx ON ops.conversation (user_id, updated_at DESC);

CREATE TABLE ops.message (
    id              uuid        PRIMARY KEY,
    conversation_id uuid        NOT NULL REFERENCES ops.conversation (id) ON DELETE CASCADE,
    role            text        NOT NULL CHECK (role IN ('USER', 'ASSISTANT')),
    content         text        NOT NULL CHECK (length(content) > 0),
    token_count     integer     CHECK (token_count >= 0),
    created_at      timestamptz NOT NULL
);

CREATE INDEX message_conversation_created_idx ON ops.message (conversation_id, created_at);

-- One trace per assistant message: intent, prompt profile, model, sources and cost (traceability).
CREATE TABLE ops.ai_trace (
    id               uuid        PRIMARY KEY,
    message_id       uuid        NOT NULL UNIQUE REFERENCES ops.message (id) ON DELETE CASCADE,
    correlation_id   text        NOT NULL,
    outcome          text        NOT NULL,
    intent           text,
    model            text,
    prompt_profile   text        NOT NULL,
    retrieval_status text        NOT NULL,
    source_ids       text[]      NOT NULL DEFAULT '{}',
    attempts         smallint    NOT NULL CHECK (attempts >= 0),
    violations       text[]      NOT NULL DEFAULT '{}',
    latency_ms       integer     NOT NULL CHECK (latency_ms >= 0),
    tokens_in        integer     NOT NULL CHECK (tokens_in >= 0),
    tokens_out       integer     NOT NULL CHECK (tokens_out >= 0),
    tokens_estimated boolean     NOT NULL,
    created_at       timestamptz NOT NULL DEFAULT now()
);
