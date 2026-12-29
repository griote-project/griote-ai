package com.grioteproject.ai.intelligence.validation.adapter;

import com.grioteproject.ai.intelligence.validation.ValidationInput;
import com.grioteproject.ai.intelligence.validation.Violation;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A quotation followed by its citation, «…» [n] or "…" [n], must be in passage n, word for
 * word once case, accents and punctuation are set aside. A made-up quotation is worse than a
 * paraphrase: it claims the author's own words.
 */
class QuoteFidelityRule implements ValidationRule {

    static final int MIN_WORDS = 5;
    private static final Pattern QUOTE = Pattern.compile("(?:«\\s*([^»]{10,600}?)\\s*»|\"([^\"]{10,600}?)\"|“([^”]{10,600}?)”)[^\\[\\n]{0,40}\\[(\\d{1,3})]");

    @Override
    public Optional<Violation> check(ValidationInput input) {
        if (input.answer() == null || input.sourceCount() == 0) {
            return Optional.empty();
        }
        TreeSet<Integer> misquoted = new TreeSet<>();
        Matcher matcher = QUOTE.matcher(input.answer());
        while (matcher.find()) {
            String quote = matcher.group(1) != null ? matcher.group(1) : matcher.group(2) != null ? matcher.group(2) : matcher.group(3);
            int number = Integer.parseInt(matcher.group(4));
            String normalized = TextNormalizer.normalize(quote);
            if (number < 1 || number > input.sourceCount() || normalized.split(" ").length < MIN_WORDS) {
                continue;
            }
            if (!TextNormalizer.normalize(input.sources().get(number - 1)).contains(normalized)) {
                misquoted.add(number);
            }
        }
        if (misquoted.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Violation(Violation.Code.MISQUOTED_SOURCE,
                "Les citations entre guillemets attribuées à " + misquoted + " ne figurent pas mot pour mot dans ces documents : "
                        + "reprends le texte exact du document ou reformule sans guillemets."));
    }
}
