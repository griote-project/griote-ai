package com.grioteproject.ai.intelligence.llm;

/**
 * Generation behind a port (ADR-07): the provider changes by configuration, and orchestration
 * never sees an SDK or an HTTP client.
 */
public interface LlmGateway {

    /**
     * Streams the answer to {@code listener} and returns it whole once finished.
     *
     * @throws LlmUnavailableException when the provider cannot be reached or refuses the request
     */
    LlmCompletion generate(LlmRequest request, LlmTokenListener listener);
}
