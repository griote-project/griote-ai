package com.grioteproject.ai.api.webhook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.grioteproject.ai.api.ApiConfig;
import com.grioteproject.ai.identity.CurrentUserProvider;
import com.grioteproject.ai.identity.config.SecurityConfig;
import com.grioteproject.ai.integration.WorkAccessCache;
import com.grioteproject.ai.integration.WorkChange;
import com.grioteproject.ai.knowledge.CorpusChanges;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(PlatformWebhookController.class)
@Import({SecurityConfig.class, ApiConfig.class, PlatformWebhookControllerTest.FixedClock.class})
@ActiveProfiles("test")
@TestPropertySource(properties = "griote.api.webhook-secret=" + PlatformWebhookControllerTest.SECRET)
class PlatformWebhookControllerTest {

    static final String SECRET = "webhook-test-secret-of-at-least-32-bytes";
    private static final Instant NOW = Instant.parse("2026-12-29T10:00:00Z");
    private static final String PATH = "/api/v1/webhooks/platform";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CorpusChanges changes;

    @MockitoBean
    private WorkAccessCache access;

    @MockitoBean
    private CurrentUserProvider users;

    @TestConfiguration
    static class FixedClock {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Test
    @DisplayName("queues a signed change without a bearer token, and leaves the access cache alone on an update")
    void acceptsSignedUpdate() throws Exception {
        mvc.perform(signed("{\"type\":\"work.updated\",\"workId\":\"w_42\",\"occurredAt\":\"2026-12-29T09:59:00Z\"}", NOW))
                .andExpect(status().isAccepted());

        ArgumentCaptor<WorkChange> change = ArgumentCaptor.forClass(WorkChange.class);
        verify(changes).submit(change.capture());
        assertThat(change.getValue().sourceRef()).isEqualTo("griote:w_42");
        assertThat(change.getValue().kind()).isEqualTo(WorkChange.Kind.UPDATED);
        verifyNoInteractions(access);
    }

    @Test
    @DisplayName("expires the cached access decisions before queueing an access change")
    void invalidatesAccessOnRightsChange() throws Exception {
        mvc.perform(signed("{\"type\":\"work.access_changed\",\"workId\":\"w_42\"}", NOW)).andExpect(status().isAccepted());

        verify(access).invalidate("griote:w_42");
        verify(changes).submit(any());
    }

    @Test
    @DisplayName("refuses a wrong signature, a stale timestamp and a missing one")
    void refusesUnsigned() throws Exception {
        String body = "{\"type\":\"work.deleted\",\"workId\":\"w_42\"}";
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)
                        .header("X-Griote-Timestamp", NOW.getEpochSecond())
                        .header("X-Griote-Signature", "sha256=" + "00".repeat(32)))
                .andExpect(status().isUnauthorized());
        mvc.perform(signed(body, NOW.minus(Duration.ofMinutes(6)))).andExpect(status().isUnauthorized());
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isUnauthorized());

        verify(changes, never()).submit(any());
    }

    @Test
    @DisplayName("rejects an unknown event and an identifier the platform cannot have issued")
    void rejectsBadEvents() throws Exception {
        mvc.perform(signed("{\"type\":\"work.renamed\",\"workId\":\"w_42\"}", NOW)).andExpect(status().isBadRequest());
        mvc.perform(signed("{\"type\":\"work.deleted\",\"workId\":\"../etc\"}", NOW)).andExpect(status().isBadRequest());
        mvc.perform(signed("not json", NOW)).andExpect(status().isBadRequest());

        verify(changes, never()).submit(any());
    }

    @Test
    @DisplayName("a signature checks the body it came with")
    void signatureCoversBody() {
        WebhookSignature signature = new WebhookSignature(SECRET, Duration.ofMinutes(5));
        String timestamp = Long.toString(NOW.getEpochSecond());
        String header = WebhookSignature.PREFIX + HexFormat.of().formatHex(signature.sign(timestamp, bytes("{\"a\":1}")));

        assertThat(signature.verify(timestamp, header, bytes("{\"a\":1}"), NOW)).isTrue();
        assertThat(signature.verify(timestamp, header, bytes("{\"a\":2}"), NOW)).isFalse();
        assertThat(new WebhookSignature("too-short", Duration.ofMinutes(5)).configured()).isFalse();
    }

    private static MockHttpServletRequestBuilder signed(String body, Instant at) {
        String timestamp = Long.toString(at.getEpochSecond());
        byte[] mac = new WebhookSignature(SECRET, Duration.ofMinutes(5)).sign(timestamp, bytes(body));
        return post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)
                .header("X-Griote-Timestamp", timestamp)
                .header("X-Griote-Signature", WebhookSignature.PREFIX + HexFormat.of().formatHex(mac));
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
