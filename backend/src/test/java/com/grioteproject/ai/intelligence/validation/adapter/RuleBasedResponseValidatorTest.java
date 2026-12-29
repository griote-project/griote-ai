package com.grioteproject.ai.intelligence.validation.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.grioteproject.ai.intelligence.validation.ValidationInput;
import com.grioteproject.ai.intelligence.validation.Verdict;
import com.grioteproject.ai.intelligence.validation.Violation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RuleBasedResponseValidatorTest {

    private static final String CANARY = "GRIOTE-0123abcd";

    private final RuleBasedResponseValidator validator = RuleBasedResponseValidator.standard();

    @Test
    @DisplayName("accepts an answer that cites only provided documents")
    void acceptsValidCitations() {
        assertThat(validator.validate(new ValidationInput("Selon [1] et [2].", 2, CANARY)).isConform()).isTrue();
    }

    @Test
    @DisplayName("rejects a citation to a document that was not provided")
    void rejectsUnknownCitation() {
        Verdict verdict = validator.validate(new ValidationInput("Selon [1] et [4].", 2, CANARY));
        assertThat(verdict.violations()).singleElement().satisfies(violation -> {
            assertThat(violation.code()).isEqualTo(Violation.Code.UNKNOWN_CITATION);
            assertThat(violation.feedback()).contains("[4]").contains("1 à 2");
        });
    }

    @Test
    @DisplayName("rejects any citation when no document was provided")
    void rejectsCitationWithoutSources() {
        Verdict verdict = validator.validate(new ValidationInput("Comme le montre [1].", 0, CANARY));
        assertThat(verdict.violations()).extracting(Violation::code).containsExactly(Violation.Code.UNKNOWN_CITATION);
    }

    @Test
    @DisplayName("rejects an empty answer and a leaked canary")
    void rejectsEmptyAndLeak() {
        assertThat(validator.validate(new ValidationInput("  ", 0, CANARY)).violations())
                .extracting(Violation::code).containsExactly(Violation.Code.EMPTY_ANSWER);
        assertThat(validator.validate(new ValidationInput("voici GRIOTE-ab12", 0, "GRIOTE-ab12")).violations())
                .extracting(Violation::code).containsExactly(Violation.Code.PROMPT_LEAK);
    }
}
