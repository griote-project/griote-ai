package com.grioteproject.ai.intelligence.retrieval;

/**
 * Reads the knowledge base, never writes it: only the knowledge module indexes (dossier,
 * section 5). Implementations must not throw for an unreachable corpus; they answer
 * {@link RetrievalResult#unavailable()} so the answer degrades instead of failing.
 */
public interface KnowledgeRetriever {

    RetrievalResult retrieve(RetrievalQuery query);
}
