package com.grioteproject.ai.intelligence.validation.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.grioteproject.ai.intelligence.validation.ValidationInput;
import com.grioteproject.ai.intelligence.validation.Verdict;
import com.grioteproject.ai.intelligence.validation.Violation;
import org.junit.jupiter.api.DisplayName;
import java.util.List;
import org.junit.jupiter.api.Test;

class RuleBasedResponseValidatorTest {

    private static final String CANARY = "GRIOTE-0123abcd";
    private static final List<String> TWO = List.of(
            "Les réseaux de capteurs consomment peu d'énergie lorsque le protocole regroupe les messages.",
            "L'apprentissage fédéré garde les données sur chaque appareil et partage seulement les gradients.");

    private final RuleBasedResponseValidator validator = RuleBasedResponseValidator.standard();

    @Test
    @DisplayName("accepts an answer that cites only provided documents")
    void acceptsValidCitations() {
        assertThat(validator.validate(new ValidationInput("Selon [1] et [2].", TWO, CANARY)).isConform()).isTrue();
    }

    @Test
    @DisplayName("rejects a citation to a document that was not provided")
    void rejectsUnknownCitation() {
        Verdict verdict = validator.validate(new ValidationInput("Selon [1] et [4].", TWO, CANARY));
        assertThat(verdict.violations()).singleElement().satisfies(violation -> {
            assertThat(violation.code()).isEqualTo(Violation.Code.UNKNOWN_CITATION);
            assertThat(violation.feedback()).contains("[4]").contains("1 à 2");
        });
    }

    @Test
    @DisplayName("rejects any citation when no document was provided")
    void rejectsCitationWithoutSources() {
        Verdict verdict = validator.validate(new ValidationInput("Comme le montre [1].", List.of(), CANARY));
        assertThat(verdict.violations()).extracting(Violation::code).containsExactly(Violation.Code.UNKNOWN_CITATION);
    }

    @Test
    @DisplayName("rejects an empty answer and a leaked canary")
    void rejectsEmptyAndLeak() {
        assertThat(validator.validate(new ValidationInput("  ", List.of(), CANARY)).violations())
                .extracting(Violation::code).containsExactly(Violation.Code.EMPTY_ANSWER);
        assertThat(validator.validate(new ValidationInput("voici GRIOTE-ab12", List.of(), "GRIOTE-ab12")).violations())
                .extracting(Violation::code).containsExactly(Violation.Code.PROMPT_LEAK);
    }

    @Test
    @DisplayName("accepts a quotation found word for word in the cited passage, case and accents aside")
    void acceptsFaithfulQuote() {
        String answer = "Comme l'écrit l'auteur, « l'apprentissage federe garde les donnees sur chaque appareil » [2].";
        assertThat(validator.validate(new ValidationInput(answer, TWO, CANARY)).isConform()).isTrue();
    }

    @Test
    @DisplayName("rejects a quotation the cited passage does not contain")
    void rejectsMadeUpQuote() {
        String answer = "L'auteur affirme : \"le protocole double toujours la durée de vie du réseau\" [1].";
        Verdict verdict = validator.validate(new ValidationInput(answer, TWO, CANARY));
        assertThat(verdict.violations()).singleElement().satisfies(violation -> {
            assertThat(violation.code()).isEqualTo(Violation.Code.MISQUOTED_SOURCE);
            assertThat(violation.feedback()).contains("[1]");
        });
    }

    @Test
    @DisplayName("ignores quotations too short to be a claim of the author's words")
    void ignoresShortQuotes() {
        String answer = "Le terme « gradients partagés » [2] revient souvent.";
        assertThat(validator.validate(new ValidationInput(answer, TWO, CANARY)).isConform()).isTrue();
    }

    @Test
    @DisplayName("counts the citations whose passage shares the content words of their sentence")
    void measuresCitationSupport() {
        String answer = "Les capteurs consomment peu d'énergie quand le protocole regroupe les messages [1]. "
                + "La blockchain remplace entièrement les serveurs centraux [2].";
        Verdict verdict = validator.validate(new ValidationInput(answer, TWO, CANARY));
        assertThat(verdict.isConform()).isTrue();
        assertThat(verdict.citations().citations()).isEqualTo(2);
        assertThat(verdict.citations().supported()).isEqualTo(1);
    }
}
