package com.grioteproject.ai.knowledge;

/**
 * Hybrid search of the indexed works: vector similarity and French full text, fused by rank. It
 * does not check rights: the caller filters the hits for the user, at every answer.
 */
public interface KnowledgeSearch {

    /**
     * @param limit the most hits returned, best first
     * @throws KnowledgeUnavailableException when nothing is indexed yet or the index cannot be read
     */
    SearchResult search(String text, int limit);
}
