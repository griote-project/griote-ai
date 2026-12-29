package com.grioteproject.ai.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import com.grioteproject.ai.intelligence.intent.IntentClassifier;
import com.grioteproject.ai.intelligence.intent.ResearchIntent;
import com.grioteproject.ai.intelligence.intent.adapter.CascadingIntentClassifier;
import com.grioteproject.ai.intelligence.intent.adapter.KeywordIntentClassifier;
import com.grioteproject.ai.intelligence.llm.LlmCompletion;
import com.grioteproject.ai.intelligence.llm.LlmGateway;
import com.grioteproject.ai.intelligence.llm.LlmMessage;
import com.grioteproject.ai.intelligence.llm.LlmRequest;
import com.grioteproject.ai.intelligence.llm.adapter.LlmProperties;
import com.grioteproject.ai.intelligence.llm.adapter.SpringAiLlmGateway;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.openai.OpenAiChatModel;

/**
 * Scores a model on the reference set (open question of the dossier: which model for the MVP),
 * against the real provider configured by environment, so it never runs in CI by default:
 *
 * <pre>
 * GRIOTE_EVAL_BASE_URL=http://localhost:11434/v1 GRIOTE_EVAL_MODEL=qwen3:8b \
 *   ./mvnw test -Dtest=ModelEvaluationTest
 * </pre>
 *
 * It reports, per model: routing accuracy of the rules alone and of the cascade, the share of
 * questions the cascade sent to the model, and time to first token (p50, p95) on short answers.
 * The report is written to {@code target/evaluation/<model>.md}; compare models on it, not on
 * impressions. Use test questions only with a hosted free tier (D-23).
 */
@EnabledIfEnvironmentVariable(named = "GRIOTE_EVAL_BASE_URL", matches = ".+")
class ModelEvaluationTest {

    record Case(String lang, ResearchIntent intent, String question) {
    }

    @Test
    @DisplayName("scores routing and latency of the configured model on the reference set")
    void evaluates() throws IOException {
        List<Case> cases = cases();
        LlmProperties properties = new LlmProperties(LlmProperties.Provider.OPENAI_COMPATIBLE, System.getenv("GRIOTE_EVAL_BASE_URL"),
                System.getenv("GRIOTE_EVAL_API_KEY"), System.getenv("GRIOTE_EVAL_MODEL"), Duration.ofSeconds(5), Duration.ofSeconds(60), true,
                "disabled".equals(System.getenv("GRIOTE_EVAL_REASONING")) ? LlmProperties.Reasoning.DISABLED : LlmProperties.Reasoning.PROVIDER_DEFAULT);
        LlmGateway llm = new SpringAiLlmGateway(OpenAiChatModel.builder().options(SpringAiLlmGateway.defaults(properties)).build(),
                properties, Duration.ofSeconds(60));
        AtomicLong modelCalls = new AtomicLong();
        LlmGateway counted = (request, listener) -> {
            modelCalls.incrementAndGet();
            return llm.generate(request, listener);
        };
        IntentClassifier rules = new KeywordIntentClassifier();
        IntentClassifier cascade = new CascadingIntentClassifier(rules, counted);

        int rulesRight = 0;
        int cascadeRight = 0;
        List<String> misses = new ArrayList<>();
        for (Case item : cases) {
            if (rules.classify(item.question()).kind() == item.intent()) {
                rulesRight++;
            }
            ResearchIntent routed = cascade.classify(item.question()).kind();
            if (routed == item.intent()) {
                cascadeRight++;
            } else {
                misses.add("| " + item.lang() + " | " + item.intent() + " | " + routed + " | " + item.question() + " |");
            }
        }

        List<Long> firstTokens = new ArrayList<>();
        for (Case item : cases.subList(0, Math.min(8, cases.size()))) {
            long start = System.nanoTime();
            long[] first = {-1};
            LlmCompletion completion = llm.generate(new LlmRequest(List.of(
                    LlmMessage.system("Réponds en deux phrases, en français, sans inventer de source."),
                    LlmMessage.user(item.question())), 120, 0.2), text -> {
                if (first[0] < 0) {
                    first[0] = System.nanoTime();
                }
            });
            assertThat(completion.text()).isNotBlank();
            firstTokens.add(((first[0] < 0 ? System.nanoTime() : first[0]) - start) / 1_000_000);
        }
        firstTokens.sort(Long::compare);

        String model = properties.model();
        String report = """
                # Évaluation de %s

                | Mesure | Valeur |
                | --- | --- |
                | Questions | %d |
                | Routage, règles seules | %.0f %% |
                | Routage, cascade règles puis modèle | %.0f %% |
                | Questions envoyées au modèle par la cascade | %d |
                | Premier jeton, p50 | %d ms |
                | Premier jeton, p95 | %d ms |

                ## Erreurs de routage de la cascade

                | Langue | Attendu | Obtenu | Question |
                | --- | --- | --- | --- |
                %s
                """.formatted(model, cases.size(), 100.0 * rulesRight / cases.size(), 100.0 * cascadeRight / cases.size(),
                modelCalls.get(), percentile(firstTokens, 0.5), percentile(firstTokens, 0.95), String.join("\n", misses));
        Path out = Path.of("target", "evaluation", model.replaceAll("[^A-Za-z0-9._-]", "_") + ".md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, report, StandardCharsets.UTF_8);
        System.out.println(report);
        assertThat(cascadeRight).isGreaterThanOrEqualTo(rulesRight);
    }

    static List<Case> cases() throws IOException {
        try (InputStream in = ModelEvaluationTest.class.getResourceAsStream("/evaluation/reference-questions.csv")) {
            assertThat(in).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> line.split(" \\| ", 3))
                    .map(parts -> new Case(parts[0].strip(), ResearchIntent.valueOf(parts[1].strip().toUpperCase(Locale.ROOT)), parts[2].strip()))
                    .toList();
        }
    }

    private static long percentile(List<Long> sorted, double p) {
        if (sorted.isEmpty()) {
            return 0;
        }
        return sorted.get((int) Math.min(sorted.size() - 1, Math.ceil(p * sorted.size()) - 1));
    }
}
