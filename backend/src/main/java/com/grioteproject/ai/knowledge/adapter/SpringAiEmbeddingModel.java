package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.knowledge.port.EmbeddingModel;
import com.grioteproject.ai.knowledge.port.EmbeddingUnavailableException;
import java.util.List;

/**
 * Vectors from a Spring AI embedding model: any server speaking the OpenAI embeddings API
 * (Ollama and vLLM self-hosted, D-23). Queries get the instruction that instruction-tuned models
 * such as Qwen3-Embedding expect; documents get none. A vector of the wrong size is refused here,
 * before PostgreSQL would.
 */
public class SpringAiEmbeddingModel implements EmbeddingModel {

    private final org.springframework.ai.embedding.EmbeddingModel model;
    private final EmbeddingProperties properties;
    private final int dimensions;

    public SpringAiEmbeddingModel(org.springframework.ai.embedding.EmbeddingModel model, EmbeddingProperties properties, int dimensions) {
        if (isBlank(properties.baseUrl()) || isBlank(properties.model())) {
            throw new IllegalStateException("griote.embedding: openai-compatible needs base-url and model");
        }
        this.model = model;
        this.properties = properties;
        this.dimensions = dimensions;
    }

    @Override
    public List<float[]> embed(List<String> texts, Purpose purpose) {
        if (texts.isEmpty()) {
            return List.of();
        }
        List<String> inputs = purpose == Purpose.QUERY && !isBlank(properties.queryInstruction())
                ? texts.stream().map(text -> properties.queryInstruction() + text).toList()
                : texts;
        List<float[]> vectors;
        try {
            vectors = model.embed(inputs);
        } catch (RuntimeException exception) {
            throw new EmbeddingUnavailableException("the embedding model cannot be reached: " + exception.getClass().getSimpleName(), exception);
        }
        if (vectors.size() != texts.size()) {
            throw new EmbeddingUnavailableException("the embedding model returned " + vectors.size() + " vectors for " + texts.size() + " texts");
        }
        for (float[] vector : vectors) {
            if (vector.length != dimensions) {
                throw new EmbeddingUnavailableException("the embedding model returned " + vector.length + " dimensions, the index holds " + dimensions);
            }
        }
        return vectors;
    }

    @Override
    public String name() {
        return properties.model();
    }

    @Override
    public boolean configured() {
        return true;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
