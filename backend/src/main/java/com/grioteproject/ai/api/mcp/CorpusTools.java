package com.grioteproject.ai.api.mcp;

import com.grioteproject.ai.identity.CurrentUser;
import com.grioteproject.ai.identity.CurrentUserProvider;
import com.grioteproject.ai.intelligence.retrieval.KnowledgeRetriever;
import com.grioteproject.ai.intelligence.retrieval.Passage;
import com.grioteproject.ai.intelligence.retrieval.RetrievalQuery;
import com.grioteproject.ai.intelligence.retrieval.RetrievalResult;
import java.util.List;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * The corpus of Griote Project as Model Context Protocol tools: another agent (an IDE assistant,
 * a desktop client) searches the published works with the same hybrid search, the same relevance
 * grading and the same access check as Griote AI's own answers, as the user of the token. It
 * returns passages to cite, never generated text: the calling agent writes its own answer.
 */
class CorpusTools {

    static final int MAX_RESULTS = 10;

    private final KnowledgeRetriever retriever;
    private final CurrentUserProvider users;

    CorpusTools(KnowledgeRetriever retriever, CurrentUserProvider users) {
        this.retriever = retriever;
        this.users = users;
    }

    @Tool(name = "search_griote_corpus", description = """
            Recherche dans les travaux publiés sur Griote Project (mémoires, thèses, articles en technologie) \
            et renvoie des passages à citer, avec leur titre, leur page ou section et leur lien. \
            Searches the works published on Griote Project and returns passages to cite.""")
    SearchResponse search(@ToolParam(description = "La question ou les mots-clés, en français ou en anglais") String query,
                          @ToolParam(description = "Nombre de passages, de 1 à 10 (5 par défaut)", required = false) Integer limit) {
        CurrentUser user = users.current();
        int count = limit == null ? 5 : Math.max(1, Math.min(MAX_RESULTS, limit));
        String text = query == null ? "" : query.strip();
        if (text.isEmpty()) {
            return new SearchResponse("EMPTY_QUERY", List.of());
        }
        RetrievalResult result = retriever.retrieve(new RetrievalQuery(text.length() > 1_000 ? text.substring(0, 1_000) : text, user.subject(), count));
        List<Hit> hits = result.passages().stream().map(CorpusTools::hit).toList();
        return new SearchResponse(result.status().name(), hits);
    }

    private static Hit hit(Passage passage) {
        return new Hit(passage.sourceId(), passage.title(), passage.locator(), passage.url(), passage.excerpt(), passage.score());
    }

    /** {@code status}: FOUND, NO_MATCH, or UNAVAILABLE when the corpus cannot be read now. */
    record SearchResponse(String status, List<Hit> passages) {
    }

    record Hit(String sourceRef, String title, String locator, String url, String excerpt, double score) {
    }
}
