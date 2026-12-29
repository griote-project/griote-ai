package com.grioteproject.ai.research.adapter;

import com.grioteproject.ai.orchestration.AnswerTrace;
import com.grioteproject.ai.research.port.AnswerTraceLog;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAnswerTraceLog implements AnswerTraceLog {

    private final JdbcClient jdbc;

    JdbcAnswerTraceLog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void record(UUID messageId, AnswerTrace trace) {
        jdbc.sql("""
                INSERT INTO ops.ai_trace (id, message_id, correlation_id, outcome, intent, model, prompt_profile,
                    retrieval_status, source_ids, attempts, violations, latency_ms, first_token_ms, tokens_in, tokens_out, tokens_estimated,
                    citations, supported_citations)
                VALUES (:id, :messageId, :correlationId, :outcome, :intent, :model, :promptProfile,
                    :retrievalStatus, :sourceIds, :attempts, :violations, :latencyMs, :firstTokenMs, :tokensIn, :tokensOut, :tokensEstimated,
                    :citations, :supportedCitations)""")
                .param("id", UUID.randomUUID())
                .param("messageId", messageId)
                .param("correlationId", trace.correlationId())
                .param("outcome", trace.outcome().name())
                .param("intent", trace.intent())
                .param("model", trace.model())
                .param("promptProfile", trace.promptProfile())
                .param("retrievalStatus", trace.retrievalStatus())
                .param("sourceIds", trace.sourceIds().toArray(String[]::new))
                .param("attempts", trace.attempts())
                .param("violations", trace.violations().toArray(String[]::new))
                .param("latencyMs", (int) Math.min(Integer.MAX_VALUE, trace.latencyMillis()))
                .param("firstTokenMs", trace.firstTokenMillis())
                .param("tokensIn", trace.tokensIn())
                .param("tokensOut", trace.tokensOut())
                .param("tokensEstimated", trace.tokensEstimated())
                .param("citations", trace.citations())
                .param("supportedCitations", trace.supportedCitations())
                .update();
    }
}
