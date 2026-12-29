package com.grioteproject.ai.intelligence.validation.adapter;

import com.grioteproject.ai.intelligence.validation.ValidationInput;
import com.grioteproject.ai.intelligence.validation.Violation;
import java.util.Optional;

public interface ValidationRule {

    Optional<Violation> check(ValidationInput input);
}
