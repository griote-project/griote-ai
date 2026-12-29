package com.grioteproject.ai.intelligence.llm.adapter;

import com.grioteproject.ai.intelligence.context.TokenEstimator;
import com.grioteproject.ai.intelligence.llm.FinishReason;
import com.grioteproject.ai.intelligence.llm.LlmCompletion;
import com.grioteproject.ai.intelligence.llm.LlmGateway;
import com.grioteproject.ai.intelligence.llm.LlmRequest;
import com.grioteproject.ai.intelligence.llm.LlmTokenListener;
import com.grioteproject.ai.intelligence.llm.TokenUsage;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Used when no model is configured. It never pretends to answer: it says that no model is
 * connected, streamed like an answer, so the whole pipeline can be run and tested without a key.
 */
public class OfflineLlmGateway implements LlmGateway {

    public static final String MODEL = "offline";

    static final String NOTICE = "Griote AI n'a pas encore de modèle de langage branché sur ce serveur. "
            + "Votre question est bien enregistrée, mais je ne peux pas y répondre pour l'instant.";

    private static final Pattern WORD = Pattern.compile("\\S+\\s*");

    @Override
    public LlmCompletion generate(LlmRequest request, LlmTokenListener listener) {
        StringBuilder sent = new StringBuilder();
        Matcher words = WORD.matcher(NOTICE);
        while (words.find()) {
            if (listener.cancelled()) {
                return completion(request, sent, FinishReason.CANCELLED);
            }
            listener.onToken(words.group());
            sent.append(words.group());
        }
        return completion(request, sent, FinishReason.STOP);
    }

    private static LlmCompletion completion(LlmRequest request, CharSequence text, FinishReason finish) {
        int input = request.messages().stream().mapToInt(message -> TokenEstimator.estimate(message.content())).sum();
        return new LlmCompletion(text.toString(), MODEL, new TokenUsage(input, TokenEstimator.estimate(text.toString()), true), finish);
    }
}
