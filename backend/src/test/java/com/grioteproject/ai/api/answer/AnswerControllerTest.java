package com.grioteproject.ai.api.answer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.grioteproject.ai.api.ApiConfig;
import com.grioteproject.ai.conversation.ConversationNotFoundException;
import com.grioteproject.ai.conversation.ConversationService;
import com.grioteproject.ai.identity.CurrentUser;
import com.grioteproject.ai.identity.CurrentUserProvider;
import com.grioteproject.ai.identity.config.SecurityConfig;
import com.grioteproject.ai.orchestration.AnswerEvent;
import com.grioteproject.ai.orchestration.AnswerResult;
import com.grioteproject.ai.orchestration.AnswerSink;
import com.grioteproject.ai.orchestration.AnswerTrace;
import com.grioteproject.ai.orchestration.Outcome;
import com.grioteproject.ai.research.Exchange;
import com.grioteproject.ai.research.QuotaExceededException;
import com.grioteproject.ai.research.ResearchAssistant;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(AnswerController.class)
@Import({SecurityConfig.class, ApiConfig.class, AnswerControllerTest.Threads.class})
@ActiveProfiles("test")
class AnswerControllerTest {

    private static final CurrentUser ALICE = new CurrentUser(UUID.randomUUID(), "alice");
    private static final UUID CONVERSATION = UUID.randomUUID();
    private static final String PATH = "/api/v1/conversations/" + CONVERSATION + "/messages";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CurrentUserProvider users;

    @MockitoBean
    private ConversationService conversations;

    @MockitoBean
    private ResearchAssistant research;

    @TestConfiguration
    static class Threads {
        @Bean(destroyMethod = "close")
        ExecutorService answerExecutor() {
            return Executors.newVirtualThreadPerTaskExecutor();
        }

        @Bean
        AnswerReplay answerReplay() {
            return AnswerReplay.NONE;
        }
    }

    @BeforeEach
    void signIn() {
        given(users.current()).willReturn(ALICE);
    }

    private static AnswerTrace trace() {
        return new AnswerTrace("corr", Outcome.ANSWERED, "CONCEPT", "m", "p@v1", "SKIPPED", List.of(), 1, List.of(), 1, 1L, 1, 1, false, 0, 0);
    }

    private String stream(String json) throws Exception {
        MvcResult started = mvc.perform(post(PATH).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).accept(MediaType.TEXT_EVENT_STREAM).content(json))
                .andExpect(request().asyncStarted())
                .andReturn();
        mvc.perform(asyncDispatch(started)).andExpect(status().isOk());
        return started.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("streams the pipeline's events, then ends with done and the message id")
    void streams() throws Exception {
        UUID answerId = UUID.randomUUID();
        given(research.ask(any(), any())).willAnswer(invocation -> {
            AnswerSink sink = invocation.getArgument(1);
            sink.emit(new AnswerEvent.Notice(AnswerEvent.NoticeCode.SOURCES_UNAVAILABLE, "Pas de sources."));
            sink.emit(new AnswerEvent.TextDelta("Bon"));
            sink.emit(new AnswerEvent.TextDelta("jour"));
            return new Exchange(UUID.randomUUID(), Optional.of(answerId), new AnswerResult(Outcome.ANSWERED, "Bonjour", List.of(), trace()));
        });

        String body = stream("{\"content\":\"Bonjour ?\"}");

        assertThat(body).containsSubsequence("event:notice", "event:delta", "\"text\":\"Bon\"", "event:delta", "event:done");
        assertThat(body).contains("\"messageId\":\"" + answerId + "\"", "\"outcome\":\"ANSWERED\"");
        assertThat(body).contains("id:1", "id:4");
    }

    @Test
    @DisplayName("answers 429 with Retry-After, before opening any stream, when the quota is used up")
    void quotaExceeded() throws Exception {
        willThrow(new QuotaExceededException(100, Duration.ofHours(24), Duration.ofMinutes(65))).given(research).admit(ALICE);

        mvc.perform(post(PATH).with(jwt()).contentType(MediaType.APPLICATION_JSON).accept(MediaType.TEXT_EVENT_STREAM)
                        .content("{\"content\":\"Question\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(request().asyncNotStarted())
                .andExpect(header().string("Retry-After", "3900"))
                .andExpect(jsonPath("$.detail").value(
                        "Vous avez posé 100 questions en 24 heures, la limite actuelle. Vous pourrez reprendre dans 1 h 05 min."));
        verify(research, never()).ask(any(), any());
    }

    @Test
    @DisplayName("ends with an error event, in French, when the model fails")
    void reportsFailure() throws Exception {
        given(research.ask(any(), any())).willReturn(
                new Exchange(UUID.randomUUID(), Optional.empty(), new AnswerResult(Outcome.FAILED, "", List.of(), trace())));

        assertThat(stream("{\"content\":\"Question\"}")).contains("event:error", "LLM_UNAVAILABLE", SseAnswerSink.LLM_UNAVAILABLE);
    }

    @Test
    @DisplayName("ends with an error event when something unexpected breaks")
    void reportsUnexpectedFailure() throws Exception {
        given(research.ask(any(), any())).willThrow(new IllegalStateException("boom"));

        assertThat(stream("{\"content\":\"Question\"}")).contains("event:error", "INTERNAL").doesNotContain("boom");
    }

    @Test
    @DisplayName("answers a plain 404 before opening any stream")
    void notFoundBeforeStream() throws Exception {
        given(conversations.get(ALICE.id(), CONVERSATION)).willThrow(new ConversationNotFoundException(CONVERSATION));

        mvc.perform(post(PATH).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.TEXT_EVENT_STREAM, MediaType.APPLICATION_PROBLEM_JSON).content("{\"content\":\"Question\"}"))
                .andExpect(request().asyncNotStarted())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Conversation introuvable."));
    }

    @Test
    @DisplayName("refuses an empty question with a French message")
    void validatesQuestion() throws Exception {
        mvc.perform(post(PATH).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.TEXT_EVENT_STREAM, MediaType.APPLICATION_PROBLEM_JSON).content("{\"content\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La question est vide."));
    }
}
