package com.grioteproject.ai.intelligence.validation.adapter;

import com.grioteproject.ai.intelligence.validation.ValidationInput;
import com.grioteproject.ai.intelligence.validation.Violation;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A citation {@code [n]} must point to a document that was provided. A citation to nothing is the
 * most harmful hallucination for a research assistant (Ji et al., 2023): it looks verifiable and
 * is not. Whether the cited document supports the sentence (Rashkin et al., 2023, attribution) is
 * a later, model-based rule.
 */
class CitationIntegrityRule implements ValidationRule {

    private static final Pattern CITATION = Pattern.compile("\\[(\\d{1,3})]");

    @Override
    public Optional<Violation> check(ValidationInput input) {
        TreeSet<Integer> unknown = new TreeSet<>();
        Matcher matcher = CITATION.matcher(input.answer() == null ? "" : input.answer());
        while (matcher.find()) {
            int number = Integer.parseInt(matcher.group(1));
            if (number < 1 || number > input.sourceCount()) {
                unknown.add(number);
            }
        }
        if (unknown.isEmpty()) {
            return Optional.empty();
        }
        String feedback = input.sourceCount() == 0
                ? "Tu as cité " + unknown + " alors qu'aucun document ne t'a été fourni : retire toute citation."
                : "Tu as cité " + unknown + " alors que seuls les documents 1 à " + input.sourceCount()
                        + " existent : ne cite que ceux-là.";
        return Optional.of(new Violation(Violation.Code.UNKNOWN_CITATION, feedback));
    }
}
