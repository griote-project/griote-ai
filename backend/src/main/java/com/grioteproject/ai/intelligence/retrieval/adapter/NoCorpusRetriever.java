package com.grioteproject.ai.intelligence.retrieval.adapter;

import com.grioteproject.ai.intelligence.retrieval.KnowledgeRetriever;
import com.grioteproject.ai.intelligence.retrieval.RetrievalQuery;
import com.grioteproject.ai.intelligence.retrieval.RetrievalResult;

/**
 * The retriever of the MVP: the corpus is indexed in Evolution 1 (hybrid search, dossier
 * section 14), so there is nothing to retrieve yet, and the pipeline says so to the user.
 */
public class NoCorpusRetriever implements KnowledgeRetriever {

    @Override
    public RetrievalResult retrieve(RetrievalQuery query) {
        return RetrievalResult.unavailable();
    }
}
