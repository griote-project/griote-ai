package com.grioteproject.ai.intelligence.llm.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.grioteproject.ai.intelligence.llm.FinishReason;
import com.grioteproject.ai.intelligence.llm.LlmCompletion;
import com.grioteproject.ai.intelligence.llm.LlmMessage;
import com.grioteproject.ai.intelligence.llm.LlmRequest;
import com.grioteproject.ai.intelligence.llm.LlmTokenListener;
import com.grioteproject.ai.intelligence.llm.LlmUnavailableException;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;

/** Against a real HTTP server speaking the OpenAI streaming format, on a random local port. */
class SpringAiLlmGatewayTest {

    private HttpServer server;
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private final AtomicReference<String> receivedAuthorization = new AtomicReference<>();

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private SpringAiLlmGateway gateway(int status, String body) throws IOException {
        return gateway(status, body, LlmProperties.Reasoning.PROVIDER_DEFAULT);
    }

    private SpringAiLlmGateway gateway(int status, String body, LlmProperties.Reasoning reasoning) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            receivedAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", status == 200 ? "text/event-stream" : "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        LlmProperties properties = new LlmProperties(LlmProperties.Provider.OPENAI_COMPATIBLE,
                "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/", "secret-key", "test-model",
                Duration.ofSeconds(2), Duration.ofSeconds(5), true, reasoning);
        return new SpringAiLlmGateway(OpenAiChatModel.builder().options(SpringAiLlmGateway.defaults(properties)).build(),
                properties, Duration.ofSeconds(5));
    }

    private static LlmRequest request() {
        return new LlmRequest(List.of(LlmMessage.system("règles"), LlmMessage.user("question")), 100, 0.2);
    }

    private static String sse(String... events) {
        StringBuilder body = new StringBuilder();
        for (String event : events) {
            body.append("data: ").append(event).append("\n\n");
        }
        return body.append("data: [DONE]\n\n").toString();
    }

    /** A chunk as OpenAI-compatible servers send it; the SDK rejects one without its required fields. */
    private static String chunk(String delta, String finishReason) {
        return "{\"id\":\"chatcmpl-1\",\"object\":\"chat.completion.chunk\",\"created\":1767000000,\"model\":\"test-model-2026\","
                + "\"choices\":[{\"index\":0,\"delta\":" + delta + ",\"finish_reason\":"
                + (finishReason == null ? "null" : "\"" + finishReason + "\"") + "}]}";
    }

    private static String content(String text) {
        return chunk("{\"content\":\"" + text + "\"}", null);
    }

    private static String usage(int prompt, int completion) {
        return "{\"id\":\"chatcmpl-1\",\"object\":\"chat.completion.chunk\",\"created\":1767000000,\"model\":\"test-model-2026\","
                + "\"choices\":[],\"usage\":{\"prompt_tokens\":" + prompt + ",\"completion_tokens\":" + completion
                + ",\"total_tokens\":" + (prompt + completion) + "}}";
    }

    @Test
    @DisplayName("streams deltas, reads usage and the finish reason, and sends a well-formed request")
    void streams() throws IOException {
        String body = sse(
                chunk("{\"role\":\"assistant\"}", null),
                content("Bon"),
                chunk("{\"content\":\"jour\"}", "stop"),
                usage(12, 2));
        List<String> tokens = new ArrayList<>();

        LlmCompletion completion = gateway(200, body).generate(request(), tokens::add);

        assertThat(tokens).containsExactly("Bon", "jour");
        assertThat(completion.text()).isEqualTo("Bonjour");
        assertThat(completion.model()).isEqualTo("test-model-2026");
        assertThat(completion.finishReason()).isEqualTo(FinishReason.STOP);
        assertThat(completion.usage().input()).isEqualTo(12);
        assertThat(completion.usage().estimated()).isFalse();
        assertThat(receivedAuthorization.get()).isEqualTo("Bearer secret-key");
        assertThat(receivedBody.get()).contains("\"model\":\"test-model\"", "\"stream\":true", "\"role\":\"system\"",
                "\"max_tokens\":100", "\"include_usage\":true");
        assertThat(receivedBody.get()).doesNotContain("reasoning");
    }

    @Test
    @DisplayName("turns hidden reasoning off only when configured to")
    void disablesReasoning() throws IOException {
        gateway(200, sse(content("Oui")), LlmProperties.Reasoning.DISABLED)
                .generate(request(), token -> { });

        assertThat(receivedBody.get()).contains("\"reasoning\":{\"enabled\":false}");
    }

    @Test
    @DisplayName("estimates usage when the provider gives none")
    void estimatesUsage() throws IOException {
        LlmCompletion completion = gateway(200, sse(content("Texte"))).generate(request(), token -> { });
        assertThat(completion.usage().estimated()).isTrue();
        assertThat(completion.usage().output()).isPositive();
    }

    @Test
    @DisplayName("stops reading when the listener cancels")
    void cancels() throws IOException {
        String body = sse(content("un "), content("deux"));
        List<String> tokens = new ArrayList<>();
        LlmTokenListener listener = new LlmTokenListener() {
            @Override
            public void onToken(String text) {
                tokens.add(text);
            }

            @Override
            public boolean cancelled() {
                return !tokens.isEmpty();
            }
        };

        LlmCompletion completion = gateway(200, body).generate(request(), listener);

        assertThat(completion.finishReason()).isEqualTo(FinishReason.CANCELLED);
        assertThat(completion.text()).isEqualTo("un ");
    }

    @Test
    @DisplayName("turns an HTTP error into LlmUnavailableException, with the status")
    void failsOnHttpError() throws IOException {
        SpringAiLlmGateway gateway = gateway(429, "{\"error\":\"rate limited\"}");
        assertThatThrownBy(() -> gateway.generate(request(), token -> { }))
                .isInstanceOf(LlmUnavailableException.class)
                .hasMessageContaining("429");
    }

    @Test
    @DisplayName("refuses to start without base URL or model")
    void requiresConfiguration() {
        LlmProperties incomplete = new LlmProperties(LlmProperties.Provider.OPENAI_COMPATIBLE, null, null, null,
                Duration.ofSeconds(1), Duration.ofSeconds(1), true, LlmProperties.Reasoning.PROVIDER_DEFAULT);
        assertThatThrownBy(() -> new SpringAiLlmGateway(org.mockito.Mockito.mock(ChatModel.class), incomplete, Duration.ofSeconds(1)))
                .isInstanceOf(IllegalStateException.class);
    }
}
