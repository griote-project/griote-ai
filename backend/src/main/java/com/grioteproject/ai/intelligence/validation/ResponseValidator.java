package com.grioteproject.ai.intelligence.validation;

/** The check after generation (dossier, section 6): nothing reaches the history unchecked. */
public interface ResponseValidator {

    Verdict validate(ValidationInput input);
}
