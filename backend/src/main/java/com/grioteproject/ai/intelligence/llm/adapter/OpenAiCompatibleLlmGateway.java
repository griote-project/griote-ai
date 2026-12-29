package com.grioteproject.ai.intelligence.llm.adapter;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.grioteproject.ai.intelligence.context.TokenEstimator;
import com.grioteproject.ai.intelligence.llm.FinishReason;
import com.grioteproject.ai.intelligence.llm.LlmCompletion;
import com.grioteproject.ai.intelligence.llm.LlmGateway;
import com.grioteproject.ai.intelligence.llm.LlmMessage;
import com.grioteproject.ai.intelligence.llm.LlmRequest;
import com.grioteproject.ai.intelligence.llm.LlmTokenListener;
import com.grioteproject.ai.intelligence.llm.LlmUnavailableException;
import com.grioteproject.ai.intelligence.llm.TokenUsage;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Any provider that speaks {@code POST /chat/completions} with server-sent events: OpenAI,
 * Mistral, Groq, vLLM, Ollama, LiteLLM... (ADR-07). Written on the JDK HTTP client rather than a
 * vendor SDK, so that changing provider is a matter of base URL and model.
 */
public class OpenAiCompatibleLlmGateway implements LlmGateway {

    private static final String DATA_PREFIX = "data:";
    private static final String END_OF_STREAM = "[DONE]";
    private static final int ERROR_BODY_LIMIT = 300;

    private final HttpClient http;
    private final ObjectMapper json;
    private final LlmProperties properties;
    private final URI endpoint;

    public OpenAiCompatibleLlmGateway(HttpClient http, ObjectMapper json, LlmProperties properties) {
        properties.requireComplete();
        this.http = http;
        this.json = json;
        this.properties = properties;
        this.endpoint = URI.create(properties.baseUrl().replaceAll("/+$", "") + "/chat/completions");
    }

    @Override
    public LlmCompletion generate(LlmRequest request, LlmTokenListener listener) {
        HttpResponse<Stream<String>> response = send(request);
        StringBuilder text = new StringBuilder();
        String model = properties.model();
        FinishReason finish = FinishReason.OTHER;
        Usage usage = null;
        try (Stream<String> lines = response.body()) {
            Iterator<String> iterator = lines.iterator();
            while (iterator.hasNext()) {
                if (listener.cancelled()) {
                    finish = FinishReason.CANCELLED;
                    break;
                }
                String line = iterator.next();
                if (!line.startsWith(DATA_PREFIX)) {
                    continue;
                }
                String payload = line.substring(DATA_PREFIX.length()).strip();
                if (END_OF_STREAM.equals(payload)) {
                    break;
                }
                Chunk chunk = parse(payload);
                if (chunk.model() != null) {
                    model = chunk.model();
                }
                if (chunk.usage() != null) {
                    usage = chunk.usage();
                }
                for (Choice choice : chunk.choicesOrEmpty()) {
                    if (choice.delta() != null && choice.delta().content() != null && !choice.delta().content().isEmpty()) {
                        text.append(choice.delta().content());
                        listener.onToken(choice.delta().content());
                    }
                    if (choice.finishReason() != null) {
                        finish = finishReason(choice.finishReason());
                    }
                }
            }
        } catch (java.io.UncheckedIOException exception) {
            throw new LlmUnavailableException("the model stream broke off", exception);
        }
        return new LlmCompletion(text.toString(), model, tokenUsage(usage, request, text), finish);
    }

    private HttpResponse<Stream<String>> send(LlmRequest request) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(endpoint)
                // Bounds the wait for the response headers, that is for the first token of most providers.
                .timeout(properties.firstTokenTimeout())
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(body(request)));
        if (properties.hasApiKey()) {
            builder.header("Authorization", "Bearer " + properties.apiKey());
        }
        try {
            HttpResponse<Stream<String>> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofLines());
            if (response.statusCode() != 200) {
                String detail;
                try (Stream<String> lines = response.body()) {
                    detail = String.join(" ", lines.limit(5).toList());
                }
                throw new LlmUnavailableException("model provider answered HTTP " + response.statusCode() + ": "
                        + detail.substring(0, Math.min(detail.length(), ERROR_BODY_LIMIT)));
            }
            return response;
        } catch (IOException exception) {
            throw new LlmUnavailableException("model provider unreachable", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new LlmUnavailableException("interrupted while calling the model provider", exception);
        }
    }

    private String body(LlmRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.model());
        body.put("messages", request.messages().stream().map(OpenAiCompatibleLlmGateway::message).toList());
        body.put("stream", true);
        body.put("max_tokens", request.maxOutputTokens());
        body.put("temperature", request.temperature());
        if (properties.includeUsage()) {
            body.put("stream_options", Map.of("include_usage", true));
        }
        if (properties.reasoning() == LlmProperties.Reasoning.DISABLED) {
            body.put("reasoning", Map.of("enabled", false));
        }
        return json.writeValueAsString(body);
    }

    private static Map<String, String> message(LlmMessage message) {
        return Map.of("role", message.role().name().toLowerCase(Locale.ROOT), "content", message.content());
    }

    private Chunk parse(String payload) {
        try {
            return json.readValue(payload, Chunk.class);
        } catch (JacksonException exception) {
            throw new LlmUnavailableException("unreadable chunk from the model provider", exception);
        }
    }

    private static FinishReason finishReason(String value) {
        return switch (value) {
            case "stop" -> FinishReason.STOP;
            case "length" -> FinishReason.LENGTH;
            default -> FinishReason.OTHER;
        };
    }

    private static TokenUsage tokenUsage(Usage usage, LlmRequest request, CharSequence text) {
        if (usage != null && usage.promptTokens() != null && usage.completionTokens() != null) {
            return new TokenUsage(usage.promptTokens(), usage.completionTokens(), false);
        }
        int input = request.messages().stream().mapToInt(message -> TokenEstimator.estimate(message.content())).sum();
        return new TokenUsage(input, TokenEstimator.estimate(text.toString()), true);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Chunk(String model, List<Choice> choices, Usage usage) {

        List<Choice> choicesOrEmpty() {
            return choices == null ? List.of() : choices;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Choice(Delta delta, @JsonProperty("finish_reason") String finishReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Delta(String content) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Usage(@JsonProperty("prompt_tokens") Integer promptTokens, @JsonProperty("completion_tokens") Integer completionTokens) {
    }
}
