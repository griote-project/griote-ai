package com.grioteproject.ai.intelligence.llm.adapter;

import com.grioteproject.ai.intelligence.context.TokenEstimator;
import com.grioteproject.ai.intelligence.llm.FinishReason;
import com.grioteproject.ai.intelligence.llm.LlmCompletion;
import com.grioteproject.ai.intelligence.llm.LlmGateway;
import com.grioteproject.ai.intelligence.llm.LlmMessage;
import com.grioteproject.ai.intelligence.llm.LlmRequest;
import com.grioteproject.ai.intelligence.llm.LlmTokenListener;
import com.grioteproject.ai.intelligence.llm.LlmUnavailableException;
import com.grioteproject.ai.intelligence.llm.TokenUsage;
import com.openai.errors.OpenAIServiceException;
import java.time.Duration;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Generation through a Spring AI {@link ChatModel}: any server speaking the OpenAI chat API
 * (vLLM and Ollama self-hosted, OpenRouter for tests), with Spring AI's Micrometer observations
 * (gen_ai.client.operation, token usage) exported over OpenTelemetry like the rest.
 *
 * <p>The answer is a Reactor stream read on the caller's virtual thread: back-pressure is the
 * reader's pace, and closing the stream, when the user leaves, cancels the HTTP call at once.
 * The first chunk must come within {@code firstTokenTimeout}, each next one within
 * {@code idleTimeout}: a provider that stalls fails the answer instead of holding it.
 */
public class SpringAiLlmGateway implements LlmGateway {

    private static final int PREFETCH = 32;

    private final ChatModel chat;
    private final LlmProperties properties;
    private final Duration idleTimeout;

    public SpringAiLlmGateway(ChatModel chat, LlmProperties properties, Duration idleTimeout) {
        properties.requireComplete();
        this.chat = chat;
        this.properties = properties;
        this.idleTimeout = idleTimeout;
    }

    /** The options every request carries; reasoning is switched off where OpenRouter allows it. */
    public static OpenAiChatOptions defaults(LlmProperties properties) {
        return options(properties).build();
    }

    private static OpenAiChatOptions.Builder options(LlmProperties properties) {
        OpenAiChatOptions.Builder builder = OpenAiChatOptions.builder();
        builder.baseUrl(properties.baseUrl())
                .apiKey(properties.hasApiKey() ? properties.apiKey() : "none")
                .model(properties.model())
                .streamUsage(properties.includeUsage())
                .timeout(properties.connectTimeout().plus(properties.firstTokenTimeout()).plusMinutes(5))
                // One retry on 429 and 5xx before the first byte; never once text has been streamed.
                .maxRetries(1);
        if (properties.reasoning() == LlmProperties.Reasoning.DISABLED) {
            builder.extraBody(Map.of("reasoning", Map.of("enabled", false)));
        }
        return builder;
    }

    @Override
    public LlmCompletion generate(LlmRequest request, LlmTokenListener listener) {
        OpenAiChatOptions.Builder perRequest = options(properties);
        perRequest.maxTokens(request.maxOutputTokens()).temperature(request.temperature());
        ChatOptions options = perRequest.build();
        Flux<ChatResponse> responses = chat.stream(new Prompt(messages(request.messages()), options))
                .timeout(Mono.delay(properties.firstTokenTimeout()), next -> Mono.delay(idleTimeout));

        StringBuilder text = new StringBuilder();
        String model = properties.model();
        FinishReason finish = FinishReason.OTHER;
        Usage usage = null;
        try (Stream<ChatResponse> stream = responses.toStream(PREFETCH)) {
            Iterator<ChatResponse> chunks = stream.iterator();
            while (chunks.hasNext()) {
                ChatResponse response = chunks.next();
                if (response.getMetadata() != null) {
                    if (response.getMetadata().getModel() != null && !response.getMetadata().getModel().isBlank()) {
                        model = response.getMetadata().getModel();
                    }
                    if (hasCounts(response.getMetadata().getUsage())) {
                        usage = response.getMetadata().getUsage();
                    }
                }
                for (Generation generation : response.getResults()) {
                    String piece = generation.getOutput().getText();
                    if (piece != null && !piece.isEmpty()) {
                        text.append(piece);
                        listener.onToken(piece);
                    }
                    String reason = generation.getMetadata().getFinishReason();
                    if (reason != null && !reason.isBlank()) {
                        finish = finishReason(reason);
                    }
                }
                if (listener.cancelled()) {
                    // Leaving the try closes the stream: the subscription and the HTTP call end now.
                    return new LlmCompletion(text.toString(), model, usage(request, text, usage), FinishReason.CANCELLED);
                }
            }
        } catch (RuntimeException exception) {
            throw unavailable(exception);
        }
        return new LlmCompletion(text.toString(), model, usage(request, text, usage), finish);
    }

    private static List<Message> messages(List<LlmMessage> messages) {
        return messages.stream().<Message>map(message -> switch (message.role()) {
            case SYSTEM -> new SystemMessage(message.content());
            case USER -> new UserMessage(message.content());
            case ASSISTANT -> new AssistantMessage(message.content());
        }).toList();
    }

    static FinishReason finishReason(String reason) {
        return switch (reason.toLowerCase(Locale.ROOT)) {
            case "stop", "end_turn" -> FinishReason.STOP;
            case "length", "max_tokens" -> FinishReason.LENGTH;
            default -> FinishReason.OTHER;
        };
    }

    private static boolean hasCounts(Usage usage) {
        return usage != null && usage.getPromptTokens() != null && usage.getCompletionTokens() != null
                && (usage.getPromptTokens() > 0 || usage.getCompletionTokens() > 0);
    }

    private static TokenUsage usage(LlmRequest request, CharSequence text, Usage reported) {
        if (reported != null) {
            return new TokenUsage(reported.getPromptTokens(), reported.getCompletionTokens(), false);
        }
        int input = request.messages().stream().mapToInt(message -> TokenEstimator.estimate(message.content())).sum();
        return new TokenUsage(input, TokenEstimator.estimate(text.toString()), true);
    }

    /** The status and kind of failure, never the prompt or the provider's message, which may echo it. */
    private static LlmUnavailableException unavailable(RuntimeException exception) {
        Throwable cause = exception;
        while (cause != null) {
            if (cause instanceof OpenAIServiceException service) {
                return new LlmUnavailableException("the model provider answered HTTP " + service.statusCode(), exception);
            }
            if (cause instanceof TimeoutException) {
                return new LlmUnavailableException("the model provider did not answer in time", exception);
            }
            cause = cause.getCause();
        }
        return new LlmUnavailableException("the model provider cannot be reached: " + exception.getClass().getSimpleName(), exception);
    }
}
