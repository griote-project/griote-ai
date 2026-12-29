-- The share of verified citations (dossier, section 12): per answer, its citations and those
-- whose passage supports the citing sentence.
ALTER TABLE ops.ai_trace
    ADD COLUMN citations           smallint NOT NULL DEFAULT 0 CHECK (citations >= 0),
    ADD COLUMN supported_citations smallint NOT NULL DEFAULT 0 CHECK (supported_citations >= 0 AND supported_citations <= citations);

-- Tokens per conversation: the cost per conversation of the dossier, once multiplied by the
-- price of the model (zero for a self-hosted one).
CREATE VIEW ops.conversation_usage AS
SELECT m.conversation_id,
       t.model,
       count(*)          AS answers,
       sum(t.tokens_in)  AS tokens_in,
       sum(t.tokens_out) AS tokens_out,
       bool_or(t.tokens_estimated) AS estimated,
       max(t.created_at) AS last_answer_at
FROM ops.ai_trace t
JOIN ops.message m ON m.id = t.message_id
GROUP BY m.conversation_id, t.model;
