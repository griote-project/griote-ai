-- Time to first token, the responsiveness requirement of the dossier (section 11): null when no
-- text was generated (refused input, unavailable model).
ALTER TABLE ops.ai_trace ADD COLUMN first_token_ms bigint CHECK (first_token_ms >= 0);
