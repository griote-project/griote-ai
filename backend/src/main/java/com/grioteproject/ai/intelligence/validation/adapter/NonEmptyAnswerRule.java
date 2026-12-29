package com.grioteproject.ai.intelligence.validation.adapter;

import com.grioteproject.ai.intelligence.validation.ValidationInput;
import com.grioteproject.ai.intelligence.validation.Violation;
import java.util.Optional;

class NonEmptyAnswerRule implements ValidationRule {

    @Override
    public Optional<Violation> check(ValidationInput input) {
        return input.answer() == null || input.answer().isBlank()
                ? Optional.of(new Violation(Violation.Code.EMPTY_ANSWER, "Ta réponse était vide : réponds à la question."))
                : Optional.empty();
    }
}
