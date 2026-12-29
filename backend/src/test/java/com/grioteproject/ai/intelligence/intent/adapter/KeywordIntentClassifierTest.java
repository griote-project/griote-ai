package com.grioteproject.ai.intelligence.intent.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.grioteproject.ai.intelligence.intent.Intent;
import com.grioteproject.ai.intelligence.intent.ResearchIntent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class KeywordIntentClassifierTest {

    private final KeywordIntentClassifier classifier = new KeywordIntentClassifier();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Quel est l'état de l'art sur la cybersécurité des PME ? | LITERATURE",
            "Existe-t-il des mémoires sur l'irrigation connectée ?    | LITERATURE",
            "Comment formuler ma problématique sur le mobile money ?  | PROBLEM_STATEMENT",
            "Quelle méthode pour évaluer une application hors ligne ? | METHODOLOGY",
            "Comment structurer l'introduction de mon mémoire ?       | WRITING",
            "Qu'est-ce qu'un transformeur ?                           | CONCEPT",
            "Bonjour !                                                | CONVERSATIONAL"})
    @DisplayName("recognises the kind of research question, accents and case aside")
    void classifies(String question, ResearchIntent expected) {
        assertThat(classifier.classify(question).kind()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Quels travaux existent sur la fraude ?      | true",
            "Comment formuler ma problématique ?          | false"})
    @DisplayName("asks for sources only for literature questions")
    void decidesRetrieval(String question, boolean needsSources) {
        Intent intent = classifier.classify(question);
        assertThat(intent.needsSources()).isEqualTo(needsSources);
    }
}
