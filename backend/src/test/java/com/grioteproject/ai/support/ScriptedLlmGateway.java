package com.grioteproject.ai.support;

import com.grioteproject.ai.intelligence.llm.FinishReason;
import com.grioteproject.ai.intelligence.llm.LlmCompletion;
import com.grioteproject.ai.intelligence.llm.LlmGateway;
import com.grioteproject.ai.intelligence.llm.LlmRequest;
import com.grioteproject.ai.intelligence.llm.LlmTokenListener;
import com.grioteproject.ai.intelligence.llm.LlmUnavailableException;
import com.grioteproject.ai.intelligence.llm.TokenUsage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Answers each call with the next scripted text, word by word, and remembers every request. */
public class ScriptedLlmGateway implements LlmGateway {

    public final List<LlmRequest> requests = new ArrayList<>();
    private final Deque<String> answers;
    private boolean unavailable;

    public ScriptedLlmGateway(String... answers) {
        this.answers = new ArrayDeque<>(List.of(answers));
    }

    public static ScriptedLlmGateway unavailable() {
        ScriptedLlmGateway gateway = new ScriptedLlmGateway();
        gateway.unavailable = true;
        return gateway;
    }

    @Override
    public LlmCompletion generate(LlmRequest request, LlmTokenListener listener) {
        requests.add(request);
        if (unavailable) {
            throw new LlmUnavailableException("scripted outage");
        }
        String answer = answers.isEmpty() ? "" : answers.pop();
        StringBuilder sent = new StringBuilder();
        for (String word : answer.split("(?<= )")) {
            if (listener.cancelled()) {
                return new LlmCompletion(sent.toString(), "scripted", new TokenUsage(10, 1, false), FinishReason.CANCELLED);
            }
            listener.onToken(word);
            sent.append(word);
        }
        return new LlmCompletion(sent.toString(), "scripted", new TokenUsage(10, 5, false), FinishReason.STOP);
    }
}
