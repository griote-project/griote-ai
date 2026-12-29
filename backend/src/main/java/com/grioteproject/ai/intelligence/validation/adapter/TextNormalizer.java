package com.grioteproject.ai.intelligence.validation.adapter;

import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Text compared without case, accents, punctuation or spacing: what a reader would call the same words. */
final class TextNormalizer {

    private static final Pattern MARKS = Pattern.compile("\\p{M}");
    private static final Pattern NOT_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Set<String> STOP_WORDS = Set.of(
            "dans", "pour", "avec", "sans", "sont", "cette", "comme", "plus", "leur", "leurs", "elle", "elles", "nous",
            "vous", "mais", "donc", "ainsi", "entre", "tout", "tous", "toute", "toutes", "selon", "aussi", "être", "etre",
            "avoir", "fait", "peut", "these", "this", "that", "with", "from", "which", "have", "their", "there", "about");

    private TextNormalizer() {
    }

    static String normalize(String text) {
        String lower = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return NOT_WORD.matcher(MARKS.matcher(lower).replaceAll("")).replaceAll(" ").strip();
    }

    /** Words of four letters or more that are not grammar words: what carries the meaning of a sentence. */
    static Set<String> contentWords(String text) {
        Set<String> words = new LinkedHashSet<>();
        for (String word : normalize(text).split(" ")) {
            if (word.length() >= 4 && !STOP_WORDS.contains(word)) {
                words.add(stem(word));
            }
        }
        return words;
    }

    /** A light stem: plural and common French and English endings, so that "fraudes" meets "fraude". */
    private static String stem(String word) {
        for (String ending : new String[] {"ements", "ement", "ations", "ation", "ings", "ing", "es", "s", "e"}) {
            if (word.length() - ending.length() >= 4 && word.endsWith(ending)) {
                return word.substring(0, word.length() - ending.length());
            }
        }
        return word;
    }
}
