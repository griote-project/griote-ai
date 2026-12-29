package com.grioteproject.ai.api.conversation;

import com.grioteproject.ai.conversation.ConversationService;
import com.grioteproject.ai.identity.CurrentUserProvider;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/conversations")
class ConversationController {

    private final CurrentUserProvider users;
    private final ConversationService conversations;

    ConversationController(CurrentUserProvider users, ConversationService conversations) {
        this.users = users;
        this.conversations = conversations;
    }

    @GetMapping
    List<ConversationResponse> list(@RequestParam(defaultValue = "50") int limit) {
        return conversations.list(users.current().id(), limit).stream().map(ConversationResponse::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ConversationResponse create(@Valid @RequestBody(required = false) CreateConversationRequest request) {
        String title = request == null ? null : request.title();
        return ConversationResponse.of(conversations.start(users.current().id(), title));
    }

    @GetMapping("/{conversationId}")
    ThreadResponse thread(@PathVariable UUID conversationId) {
        return ThreadResponse.of(conversations.thread(users.current().id(), conversationId));
    }

    @DeleteMapping("/{conversationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID conversationId) {
        conversations.delete(users.current().id(), conversationId);
    }
}
