package com.grioteproject.ai.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import com.grioteproject.ai.intelligence.intent.ResearchIntent;
import com.grioteproject.ai.intelligence.intent.adapter.KeywordIntentClassifier;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Runs at every build, with no model: the set stays well formed and the rules keep their floor. */
class ReferenceSetTest {

    @Test
    @DisplayName("covers every intent, in French and English, and parses")
    void wellFormed() throws IOException {
        List<ModelEvaluationTest.Case> cases = ModelEvaluationTest.cases();
        assertThat(cases).hasSizeGreaterThanOrEqualTo(40);
        assertThat(cases).extracting(ModelEvaluationTest.Case::intent).containsAll(Arrays.asList(ResearchIntent.values()));
        assertThat(cases).extracting(ModelEvaluationTest.Case::lang).contains("fr", "en");
    }

    @Test
    @DisplayName("the keyword rules route at least 60 % of the set; the cascade exists for the rest")
    void rulesFloor() throws IOException {
        List<ModelEvaluationTest.Case> cases = ModelEvaluationTest.cases();
        KeywordIntentClassifier rules = new KeywordIntentClassifier();
        long right = cases.stream().filter(item -> rules.classify(item.question()).kind() == item.intent()).count();
        assertThat((double) right / cases.size()).isGreaterThanOrEqualTo(0.6);
    }
}
