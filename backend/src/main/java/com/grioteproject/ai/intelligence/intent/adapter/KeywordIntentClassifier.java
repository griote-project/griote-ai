package com.grioteproject.ai.intelligence.intent.adapter;

import com.grioteproject.ai.intelligence.intent.Intent;
import com.grioteproject.ai.intelligence.intent.IntentClassifier;
import com.grioteproject.ai.intelligence.intent.ResearchIntent;
import java.text.Normalizer;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A deterministic first classifier, French and English cues. It is cheap, explainable and
 * testable; a model-based classifier can replace it behind the same port once a labelled set of
 * questions exists to compare them on (Adaptive-RAG trains its router the same way).
 */
public class KeywordIntentClassifier implements IntentClassifier {

    static final int CONVERSATIONAL_MAX_LENGTH = 40;

    // Order matters on a tie: the first kind listed wins.
    private static final Map<ResearchIntent, List<String>> CUES = cues();

    @Override
    public Intent classify(String question) {
        String text = normalize(question);
        if (text.length() <= CONVERSATIONAL_MAX_LENGTH && containsAny(text, "bonjour", "salut", "merci", "hello", "thanks", "bonsoir")) {
            return new Intent(ResearchIntent.CONVERSATIONAL, false, 0.9);
        }
        ResearchIntent best = ResearchIntent.CONCEPT;
        int bestScore = 0;
        for (Map.Entry<ResearchIntent, List<String>> entry : CUES.entrySet()) {
            int score = (int) entry.getValue().stream().filter(text::contains).count();
            if (score > bestScore) {
                best = entry.getKey();
                bestScore = score;
            }
        }
        double confidence = bestScore == 0 ? 0.4 : Math.min(0.95, 0.6 + 0.15 * bestScore);
        return new Intent(best, best == ResearchIntent.LITERATURE, confidence);
    }

    static String normalize(String text) {
        String lower = text == null ? "" : text.toLowerCase(Locale.ROOT).replace('’', '\'');
        return Normalizer.normalize(lower, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("\\s+", " ").strip();
    }

    private static boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.matches(".*\\b" + word + "\\b.*")) {
                return true;
            }
        }
        return false;
    }

    private static Map<ResearchIntent, List<String>> cues() {
        Map<ResearchIntent, List<String>> cues = new EnumMap<>(ResearchIntent.class);
        cues.put(ResearchIntent.LITERATURE, List.of(
                "etat de l'art", "revue de litterature", "litterature", "memoires", "articles", "travaux",
                "references", "bibliographie", "deja ete fait", "existe-t-il", "existent", "publications",
                "related work", "literature", "state of the art", "papers"));
        cues.put(ResearchIntent.PROBLEM_STATEMENT, List.of(
                "problematique", "question de recherche", "hypothese", "objectif", "research question", "problem statement"));
        cues.put(ResearchIntent.METHODOLOGY, List.of(
                "methode", "methodologie", "protocole", "evaluer", "mesurer", "echantillon", "experimentation",
                "metrique", "jeu de donnees", "dataset", "methodology", "evaluate", "benchmark"));
        cues.put(ResearchIntent.WRITING, List.of(
                "rediger", "redaction", "structurer", "plan du", "introduction", "conclusion", "reformuler",
                "resume", "abstract", "write", "outline"));
        return cues;
    }
}
