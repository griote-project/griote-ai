package com.grioteproject.ai.api.answer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.grioteproject.ai.api.ApiConfig;
import com.grioteproject.ai.identity.CurrentUser;
import com.grioteproject.ai.identity.CurrentUserProvider;
import com.grioteproject.ai.identity.config.SecurityConfig;
import com.grioteproject.ai.research.Rating;
import com.grioteproject.ai.research.ResearchAssistant;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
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

@WebMvcTest({StreamController.class, FeedbackController.class})
@Import({SecurityConfig.class, ApiConfig.class, StreamAndFeedbackControllerTest.Beans.class})
@ActiveProfiles("test")
class StreamAndFeedbackControllerTest {

    private static final CurrentUser ALICE = new CurrentUser(UUID.randomUUID(), "alice");
    private static final UUID STREAM = UUID.randomUUID();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private MeterRegistry registry;

    @MockitoBean
    private CurrentUserProvider users;

    @MockitoBean
    private AnswerReplay replay;

    @MockitoBean
    private ResearchAssistant research;

    @TestConfiguration
    static class Beans {
        @Bean(destroyMethod = "close")
        ExecutorService answerExecutor() {
            return Executors.newVirtualThreadPerTaskExecutor();
        }

        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }
    }

    @BeforeEach
    void signIn() {
        given(users.current()).willReturn(ALICE);
        given(replay.available()).willReturn(true);
    }

    @Test
    @DisplayName("resumes the caller's stream after Last-Event-ID, with the same event ids")
    void resumes() throws Exception {
        given(replay.owns(STREAM, ALICE.id())).willReturn(true);
        willAnswer(invocation -> {
            Consumer<AnswerReplay.Event> sink = invocation.getArgument(3);
            sink.accept(new AnswerReplay.Event(5, "delta", "{\"text\":\"suite\"}"));
            sink.accept(new AnswerReplay.Event(6, "done", "{\"outcome\":\"ANSWERED\"}"));
            return null;
        }).given(replay).follow(eq(STREAM), eq(4L), any(), any());

        MvcResult started = mvc.perform(get("/api/v1/streams/" + STREAM).with(jwt())
                        .accept(MediaType.TEXT_EVENT_STREAM).header("Last-Event-ID", "4"))
                .andExpect(request().asyncStarted())
                .andReturn();
        mvc.perform(asyncDispatch(started)).andExpect(status().isOk());

        assertThat(started.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .containsSubsequence("id:5", "event:delta", "suite", "id:6", "event:done");
    }

    @Test
    @DisplayName("hides a stream that is not the caller's, for resume and stop alike")
    void hidesOthersStreams() throws Exception {
        given(replay.owns(STREAM, ALICE.id())).willReturn(false);

        mvc.perform(get("/api/v1/streams/" + STREAM).with(jwt()).accept(MediaType.TEXT_EVENT_STREAM)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/streams/" + STREAM).with(jwt())).andExpect(status().isNotFound());

        verify(replay, never()).follow(any(), anyLong(), any(), any());
        verify(replay, never()).requestCancel(any());
    }

    @Test
    @DisplayName("passes a stop request on to every replica")
    void stops() throws Exception {
        given(replay.owns(STREAM, ALICE.id())).willReturn(true);

        mvc.perform(delete("/api/v1/streams/" + STREAM).with(jwt())).andExpect(status().isAccepted());

        verify(replay).requestCancel(STREAM);
    }

    @Test
    @DisplayName("records a rating on one's own answer, counts it, and hides other answers")
    void rates() throws Exception {
        UUID conversation = UUID.randomUUID();
        UUID mine = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        given(research.rate(ALICE, conversation, mine, Rating.UP)).willReturn(true);
        String path = "/api/v1/conversations/" + conversation + "/messages/";

        mvc.perform(put(path + mine + "/feedback").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":\"up\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(put(path + other + "/feedback").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":\"UP\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(put(path + mine + "/feedback").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":\"maybe\"}"))
                .andExpect(status().isBadRequest());

        assertThat(registry.get("griote.ai.feedback").tag("rating", "UP").counter().count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("requires a token")
    void requiresToken() throws Exception {
        mvc.perform(delete("/api/v1/streams/" + STREAM)).andExpect(status().isUnauthorized());
    }
}
