package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.knowledge.port.EmbeddingModel;
import com.grioteproject.ai.knowledge.port.EmbeddingUnavailableException;
import java.util.List;

/** No embedding model configured: the corpus is not indexed, and search says it is unavailable. */
public class NoEmbeddingModel implements EmbeddingModel {

    @Override
    public List<float[]> embed(List<String> texts, Purpose purpose) {
        throw new EmbeddingUnavailableException("no embedding model is configured");
    }

    @Override
    public String name() {
        return "none";
    }

    @Override
    public boolean configured() {
        return false;
    }
}
