package com.grioteproject.ai.intelligence.retrieval.adapter;

import com.grioteproject.ai.integration.ScientificSourceConnector;
import com.grioteproject.ai.intelligence.retrieval.KnowledgeRetriever;
import com.grioteproject.ai.intelligence.retrieval.Passage;
import com.grioteproject.ai.intelligence.retrieval.RetrievalQuery;
import com.grioteproject.ai.intelligence.retrieval.RetrievalResult;
import com.grioteproject.ai.knowledge.KnowledgeSearch;
import com.grioteproject.ai.knowledge.KnowledgeUnavailableException;
import com.grioteproject.ai.knowledge.SearchHit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Reads the corpus through the knowledge module's search, then keeps only the works the user may
 * read, asked to the source at every answer: rights change after indexing (dossier, section 7).
 * It never throws: an unreachable index or source means an answer without sources.
 */
public class CorpusRetriever implements KnowledgeRetriever {

    /** More hits than needed are fetched, since some may be filtered out for the user. */
    static final int OVERFETCH = 3;

    private final KnowledgeSearch search;
    private final ScientificSourceConnector sources;

    public CorpusRetriever(KnowledgeSearch search, ScientificSourceConnector sources) {
        this.search = search;
        this.sources = sources;
    }

    @Override
    public RetrievalResult retrieve(RetrievalQuery query) {
        try {
            List<SearchHit> hits = search.search(query.text(), query.limit() * OVERFETCH).hits();
            // One access check for every work of the hits, not one per hit.
            Set<String> allowed = sources.accessible(query.subject(), new LinkedHashSet<>(hits.stream().map(SearchHit::sourceRef).toList()));
            List<Passage> passages = new ArrayList<>();
            for (SearchHit hit : hits) {
                if (allowed.contains(hit.sourceRef())) {
                    passages.add(new Passage(hit.sourceRef(), hit.title(), hit.excerpt(), hit.locator(), hit.url(), hit.score()));
                }
                if (passages.size() == query.limit()) {
                    break;
                }
            }
            return passages.isEmpty()
                    ? new RetrievalResult(RetrievalResult.Status.NO_MATCH, List.of())
                    : new RetrievalResult(RetrievalResult.Status.FOUND, passages);
        } catch (KnowledgeUnavailableException exception) {
            return RetrievalResult.unavailable();
        } catch (RuntimeException exception) {
            // The source failed the access check: no source may be cited unchecked.
            return RetrievalResult.unavailable();
        }
    }
}
