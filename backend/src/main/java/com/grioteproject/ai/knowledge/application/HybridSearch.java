package com.grioteproject.ai.knowledge.application;

import com.grioteproject.ai.knowledge.KnowledgeSearch;
import com.grioteproject.ai.knowledge.KnowledgeUnavailableException;
import com.grioteproject.ai.knowledge.SearchHit;
import com.grioteproject.ai.knowledge.SearchResult;
import com.grioteproject.ai.knowledge.domain.ReciprocalRankFusion;
import com.grioteproject.ai.knowledge.port.EmbeddingModel;
import com.grioteproject.ai.knowledge.port.EmbeddingUnavailableException;
import com.grioteproject.ai.knowledge.port.IndexReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The hybrid search of the dossier (ADR-04): nearest vectors and French full text, fused by
 * reciprocal rank (Cormack et al., 2009).
 *
 * <p>Before fusion, a relevance gate in the spirit of Corrective RAG (Yan et al., 2024): when
 * vectors are available, a chunk is kept only if its cosine similarity to the question reaches
 * {@code minSimilarity}. Sharing a word is not enough to be cited. When the embedding model is
 * down, the full text alone answers, and the result says so.
 *
 * <p>After fusion, at most {@code maxPerWork} chunks of one work, so that the sources the model
 * sees are diverse.
 */
public class HybridSearch implements KnowledgeSearch {

    private final IndexReader index;
    private final EmbeddingModel embeddings;
    private final ReciprocalRankFusion fusion;
    private final int candidates;
    private final double minSimilarity;
    private final int maxPerWork;

    public HybridSearch(IndexReader index, EmbeddingModel embeddings, ReciprocalRankFusion fusion,
                        int candidates, double minSimilarity, int maxPerWork) {
        this.index = index;
        this.embeddings = embeddings;
        this.fusion = fusion;
        this.candidates = candidates;
        this.minSimilarity = minSimilarity;
        this.maxPerWork = maxPerWork;
    }

    @Override
    public SearchResult search(String text, int limit) {
        try {
            if (!index.hasIndexedDocuments()) {
                throw new KnowledgeUnavailableException("nothing is indexed yet");
            }
            List<IndexReader.Ranked> lexical = index.lexical(text, candidates);
            List<IndexReader.Ranked> vector;
            boolean lexicalOnly;
            try {
                vector = index.nearest(embeddings.embed(List.of(text), EmbeddingModel.Purpose.QUERY).getFirst(), candidates);
                lexicalOnly = false;
            } catch (EmbeddingUnavailableException exception) {
                vector = List.of();
                lexicalOnly = true;
            }

            Map<UUID, Double> fused;
            if (lexicalOnly) {
                fused = fusion.fuse(List.of(ids(lexical)));
            } else {
                Set<UUID> relevant = vector.stream().filter(hit -> hit.score() >= minSimilarity)
                        .map(IndexReader.Ranked::chunkId).collect(Collectors.toSet());
                fused = fusion.fuse(List.of(
                        ids(vector).stream().filter(relevant::contains).toList(),
                        ids(lexical).stream().filter(relevant::contains).toList()));
            }
            return new SearchResult(hits(fused, documentsOf(lexical, vector), limit), lexicalOnly);
        } catch (KnowledgeUnavailableException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new KnowledgeUnavailableException("the index cannot be read", exception);
        }
    }

    private List<SearchHit> hits(Map<UUID, Double> fused, Map<UUID, UUID> documents, int limit) {
        List<UUID> chosen = new ArrayList<>();
        Map<UUID, Integer> perWork = new HashMap<>();
        for (UUID chunk : fused.keySet()) {
            if (chosen.size() == limit) {
                break;
            }
            if (perWork.merge(documents.get(chunk), 1, Integer::sum) <= maxPerWork) {
                chosen.add(chunk);
            }
        }
        Map<UUID, IndexReader.StoredChunk> stored = index.load(chosen).stream()
                .collect(Collectors.toMap(IndexReader.StoredChunk::chunkId, Function.identity()));
        return chosen.stream()
                .filter(stored::containsKey)
                .map(chunk -> {
                    IndexReader.StoredChunk found = stored.get(chunk);
                    return new SearchHit(found.sourceRef(), found.title(), found.content(), found.locator(), found.url(), fused.get(chunk));
                })
                .toList();
    }

    private static List<UUID> ids(List<IndexReader.Ranked> ranking) {
        return ranking.stream().map(IndexReader.Ranked::chunkId).toList();
    }

    private static Map<UUID, UUID> documentsOf(List<IndexReader.Ranked> lexical, List<IndexReader.Ranked> vector) {
        Map<UUID, UUID> documents = new HashMap<>();
        lexical.forEach(hit -> documents.put(hit.chunkId(), hit.documentId()));
        vector.forEach(hit -> documents.put(hit.chunkId(), hit.documentId()));
        return documents;
    }
}
