package com.grioteproject.ai.intelligence.validation.adapter;

import com.grioteproject.ai.intelligence.validation.ResponseValidator;
import com.grioteproject.ai.intelligence.validation.ValidationInput;
import com.grioteproject.ai.intelligence.validation.Verdict;
import com.grioteproject.ai.intelligence.validation.Violation;
import java.util.List;
import java.util.Optional;

/**
 * Deterministic checks first: they are exact, free and never wrong about what they check. A
 * model-as-judge (Zheng et al., 2023) for faithfulness is a further rule, added once the
 * reference set of the roadmap exists to calibrate it.
 */
public class RuleBasedResponseValidator implements ResponseValidator {

    private final List<ValidationRule> rules;
    private final CitationSupport support = new CitationSupport();

    public RuleBasedResponseValidator(List<ValidationRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public static RuleBasedResponseValidator standard() {
        return new RuleBasedResponseValidator(List.of(
                new NonEmptyAnswerRule(), new CitationIntegrityRule(), new QuoteFidelityRule(), new PromptLeakRule()));
    }

    @Override
    public Verdict validate(ValidationInput input) {
        return new Verdict(rules.stream().map(rule -> rule.check(input)).flatMap(Optional::stream).toList(), support.measure(input));
    }
}
