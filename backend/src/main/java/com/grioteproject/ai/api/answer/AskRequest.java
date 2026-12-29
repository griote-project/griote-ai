package com.grioteproject.ai.api.answer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AskRequest(
        @NotBlank(message = "La question est vide.")
        @Size(max = 4000, message = "La question fait au plus 4000 caractères.")
        String content) {
}
