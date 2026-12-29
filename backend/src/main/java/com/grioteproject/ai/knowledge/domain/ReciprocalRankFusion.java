package com.grioteproject.ai.knowledge.domain;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reciprocal rank fusion (Cormack, Clarke and Büttcher, SIGIR 2009): each ranking gives an item
 * {@code 1 / (k + rank)}, and the sums order the items. It needs no calibration between rankings
 * whose scores are not comparable, here cosine similarity and full-text rank. {@code k = 60} is
 * the value of the paper.
 */
public final class ReciprocalRankFusion {

    public static final int PAPER_K = 60;

    private final int k;

    public ReciprocalRankFusion(int k) {
        if (k <= 0) {
            throw new IllegalArgumentException("k must be positive");
        }
        this.k = k;
    }

    /** @param rankings each ordered best first; an item may appear in any of them */
    public <T> Map<T, Double> fuse(List<List<T>> rankings) {
        Map<T, Double> scores = new HashMap<>();
        for (List<T> ranking : rankings) {
            for (int rank = 0; rank < ranking.size(); rank++) {
                scores.merge(ranking.get(rank), 1.0 / (k + rank + 1), Double::sum);
            }
        }
        Map<T, Double> ordered = new LinkedHashMap<>();
        scores.entrySet().stream()
                .sorted(Map.Entry.<T, Double>comparingByValue(Comparator.reverseOrder()))
                .forEach(entry -> ordered.put(entry.getKey(), entry.getValue()));
        return ordered;
    }
}
