package com.grioteproject.ai.intelligence.validation.adapter;

import com.grioteproject.ai.intelligence.validation.CitationReport;
import com.grioteproject.ai.intelligence.validation.ValidationInput;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Whether each cited passage supports the sentence that cites it, measured as the share of the
 * sentence's content words found in the passage. It approximates the attribution of Rashkin et
 * al. (2023) lexically: a paraphrase with other words is counted unsupported, so the share it
 * gives is a lower bound, an indicator to watch rather than a reason to refuse an answer.
 */
class CitationSupport {

    static final double MIN_OVERLAP = 0.3;
    private static final Pattern SENTENCE = Pattern.compile("[^.!?\\n]+(?:[.!?]+|$)");
    private static final Pattern CITATION = Pattern.compile("\\[(\\d{1,3})]");

    CitationReport measure(ValidationInput input) {
        if (input.answer() == null || input.sourceCount() == 0) {
            return CitationReport.NONE;
        }
        List<Set<String>> passages = input.sources().stream().map(TextNormalizer::contentWords).toList();
        int citations = 0;
        int supported = 0;
        Matcher sentences = SENTENCE.matcher(input.answer());
        while (sentences.find()) {
            String sentence = sentences.group();
            Set<String> words = TextNormalizer.contentWords(CITATION.matcher(sentence).replaceAll(" "));
            Matcher cited = CITATION.matcher(sentence);
            while (cited.find()) {
                int number = Integer.parseInt(cited.group(1));
                if (number < 1 || number > passages.size()) {
                    continue;
                }
                citations++;
                if (overlap(words, passages.get(number - 1)) >= MIN_OVERLAP) {
                    supported++;
                }
            }
        }
        return new CitationReport(citations, supported);
    }

    private static double overlap(Set<String> sentence, Set<String> passage) {
        if (sentence.isEmpty()) {
            return 0;
        }
        return (double) sentence.stream().filter(passage::contains).count() / sentence.size();
    }
}
