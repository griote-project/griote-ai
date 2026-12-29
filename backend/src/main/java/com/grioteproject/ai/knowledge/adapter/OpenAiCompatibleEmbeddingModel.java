package com.grioteproject.ai.knowledge.adapter;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.grioteproject.ai.knowledge.port.EmbeddingModel;
import com.grioteproject.ai.knowledge.port.EmbeddingUnavailableException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Any provider of {@code POST /embeddings} in the OpenAI format: Ollama, vLLM, LiteLLM... (D-23:
 * an open-weight model run locally first). On the JDK HTTP client, like the LLM gateway.
 */
public class OpenAiCompatibleEmbeddingModel implements EmbeddingModel {

    private static final int ERROR_BODY_LIMIT = 300;

    private final HttpClient http;
    private final ObjectMapper json;
    private final EmbeddingProperties properties;
    private final int dimensions;
    private final URI endpoint;

    public OpenAiCompatibleEmbeddingModel(HttpClient http, ObjectMapper json, EmbeddingProperties properties, int dimensions) {
        if (isBlank(properties.baseUrl()) || isBlank(properties.model())) {
            throw new IllegalStateException("griote.embedding: openai-compatible needs base-url and model");
        }
        this.http = http;
        this.json = json;
        this.properties = properties;
        this.dimensions = dimensions;
        this.endpoint = URI.create(properties.baseUrl().replaceAll("/+$", "") + "/embeddings");
    }

    @Override
    public List<float[]> embed(List<String> texts, Purpose purpose) {
        if (texts.isEmpty()) {
            return List.of();
        }
        List<String> inputs = purpose == Purpose.QUERY && !isBlank(properties.queryInstruction())
                ? texts.stream().map(text -> properties.queryInstruction() + text).toList()
                : texts;
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.model());
        body.put("input", inputs);
        body.put("encoding_format", "float");
        HttpRequest.Builder request = HttpRequest.newBuilder(endpoint)
                .timeout(properties.requestTimeout())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        if (!isBlank(properties.apiKey())) {
            request.header("Authorization", "Bearer " + properties.apiKey());
        }
        HttpResponse<String> response;
        try {
            response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException exception) {
            throw new EmbeddingUnavailableException("embedding provider unreachable", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new EmbeddingUnavailableException("interrupted while calling the embedding provider", exception);
        }
        if (response.statusCode() != 200) {
            String detail = response.body() == null ? "" : response.body();
            throw new EmbeddingUnavailableException("embedding provider answered HTTP " + response.statusCode() + ": "
                    + detail.substring(0, Math.min(detail.length(), ERROR_BODY_LIMIT)));
        }
        return vectors(response.body(), texts.size());
    }

    private List<float[]> vectors(String body, int expected) {
        Answer answer;
        try {
            answer = json.readValue(body, Answer.class);
        } catch (JacksonException exception) {
            throw new EmbeddingUnavailableException("unreadable answer from the embedding provider", exception);
        }
        if (answer.data() == null || answer.data().size() != expected) {
            throw new EmbeddingUnavailableException("the embedding provider returned "
                    + (answer.data() == null ? 0 : answer.data().size()) + " vectors for " + expected + " texts");
        }
        return answer.data().stream()
                .sorted(Comparator.comparingInt(Item::index))
                .map(item -> {
                    if (item.embedding() == null || item.embedding().length != dimensions) {
                        // A model with another dimension needs a migration (ADR-06), not a silent mismatch.
                        throw new EmbeddingUnavailableException("the model returns " + (item.embedding() == null ? 0 : item.embedding().length)
                                + " dimensions, the index holds " + dimensions);
                    }
                    return item.embedding();
                })
                .toList();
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

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Answer(List<Item> data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Item(int index, float[] embedding) {
    }
}
