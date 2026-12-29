package com.grioteproject.ai.intelligence.prompt;

import com.grioteproject.ai.intelligence.llm.LlmMessage;
import com.grioteproject.ai.intelligence.retrieval.Passage;
import java.util.List;

/**
 * What is sent to the model. {@code sources} are numbered from 1 in this order: a citation
 * {@code [n]} in the answer refers to {@code sources.get(n - 1)}.
 */
public record ComposedPrompt(PromptProfile profile, List<LlmMessage> messages, List<Passage> sources, String canary) {

    public ComposedPrompt {
        messages = List.copyOf(messages);
        sources = List.copyOf(sources);
    }
}
