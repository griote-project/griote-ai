package com.grioteproject.ai.api.conversation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.grioteproject.ai.conversation.ConversationNotFoundException;
import com.grioteproject.ai.conversation.ConversationService;
import com.grioteproject.ai.conversation.ConversationSummary;
import com.grioteproject.ai.identity.CurrentUser;
import com.grioteproject.ai.identity.CurrentUserProvider;
import com.grioteproject.ai.identity.config.SecurityConfig;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ConversationController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("test")
class ConversationControllerTest {

    private static final CurrentUser ALICE = new CurrentUser(UUID.randomUUID(), "alice");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CurrentUserProvider users;

    @MockitoBean
    private ConversationService conversations;

    @BeforeEach
    void signIn() {
        given(users.current()).willReturn(ALICE);
    }

    @Test
    @DisplayName("refuses a request without a token")
    void requiresToken() throws Exception {
        mvc.perform(get("/api/v1/conversations")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("lists the user's conversations")
    void lists() throws Exception {
        UUID id = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-29T10:00:00Z");
        given(conversations.list(ALICE.id(), 50)).willReturn(List.of(new ConversationSummary(id, "Mobile money", now, now)));

        mvc.perform(get("/api/v1/conversations").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.toString()))
                .andExpect(jsonPath("$[0].title").value("Mobile money"));
    }

    @Test
    @DisplayName("answers 404 in French for a conversation that is not the user's")
    void notFound() throws Exception {
        UUID id = UUID.randomUUID();
        given(conversations.thread(ALICE.id(), id)).willThrow(new ConversationNotFoundException(id));

        mvc.perform(get("/api/v1/conversations/" + id).with(jwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Conversation introuvable."));
    }

    @Test
    @DisplayName("validates the title, with a French message")
    void validatesTitle() throws Exception {
        mvc.perform(post("/api/v1/conversations").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + "t".repeat(121) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Le titre fait au plus 120 caractères."));
    }

    @Test
    @DisplayName("creates a conversation without a body")
    void createsWithoutTitle() throws Exception {
        Instant now = Instant.parse("2026-12-29T10:00:00Z");
        given(conversations.start(any(), any())).willReturn(new ConversationSummary(UUID.randomUUID(), "Nouvelle conversation", now, now));

        mvc.perform(post("/api/v1/conversations").with(jwt()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Nouvelle conversation"));
    }

    @Test
    @DisplayName("rejects a token the decoder cannot verify")
    void rejectsForgedToken() throws Exception {
        mvc.perform(get("/api/v1/conversations").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }
}
