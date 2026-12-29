package com.grioteproject.ai.knowledge.port;

import java.util.List;

/**
 * Turns texts into vectors, behind a port so that the model changes by configuration (dossier,
 * principle "fournisseurs interchangeables"). Documents and queries are told apart because
 * instruction-tuned embedding models encode them differently.
 */
public interface EmbeddingModel {

    enum Purpose {
        DOCUMENT,
        QUERY
    }

    /**
     * @return one vector per text, in the same order
     * @throws EmbeddingUnavailableException when the model cannot be reached or answers badly
     */
    List<float[]> embed(List<String> texts, Purpose purpose);

    /** Recorded with each vector, so that a change of model is visible in the index. */
    String name();

    /** False when no model is configured: nothing can be indexed. */
    boolean configured();
}
