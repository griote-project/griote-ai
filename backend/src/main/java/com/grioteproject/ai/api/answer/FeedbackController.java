package com.grioteproject.ai.api.answer;

import com.grioteproject.ai.identity.CurrentUserProvider;
import com.grioteproject.ai.research.Rating;
import com.grioteproject.ai.research.ResearchAssistant;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** A thumb up or down on an answer: {@code griote_ai_feedback_total} by rating, and ops.answer_feedback. */
@RestController
class FeedbackController {

    private final CurrentUserProvider users;
    private final ResearchAssistant research;
    private final MeterRegistry registry;

    FeedbackController(CurrentUserProvider users, ResearchAssistant research, MeterRegistry registry) {
        this.users = users;
        this.research = research;
        this.registry = registry;
    }

    @PutMapping("/api/v1/conversations/{conversationId}/messages/{messageId}/feedback")
    ResponseEntity<Void> rate(@PathVariable UUID conversationId, @PathVariable UUID messageId, @Valid @RequestBody FeedbackRequest request) {
        Rating rating;
        try {
            rating = Rating.valueOf(request.rating().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().build();
        }
        if (!research.rate(users.current(), conversationId, messageId, rating)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        Counter.builder("griote.ai.feedback").tag("rating", rating.name()).register(registry).increment();
        return ResponseEntity.noContent().build();
    }

    record FeedbackRequest(@NotNull String rating) {
    }
}
