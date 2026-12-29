package com.grioteproject.ai.integration.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.grioteproject.ai.integration.CanonicalWork;
import com.grioteproject.ai.integration.ChangesPage;
import com.grioteproject.ai.integration.WorkChange;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class GriotePlatformConnectorTest {

    private final Map<String, String> requests = new ConcurrentHashMap<>();
    private HttpServer server;
    private GriotePlatformConnector connector;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/works", this::works);
        server.createContext("/v1/access/check", exchange -> {
            requests.put("access", new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            requests.put("authorization", String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
            reply(exchange, 200, "application/json", "{\"allowed\":[\"w_1\",\"w_9\"]}");
        });
        server.start();
        connector = new GriotePlatformConnector(RestClient.builder()
                .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                .defaultHeader("Authorization", "Bearer service-token")
                .build());
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    @DisplayName("reads a page of changes, keeping the cursor and skipping what it cannot trust")
    void listsChanges() {
        ChangesPage page = connector.listChanges(Instant.parse("2026-12-01T00:00:00Z"), "c1");

        assertThat(requests.get("query")).contains("updatedSince=2026-12-01T00:00:00Z").contains("cursor=c1");
        assertThat(page.nextCursor()).isEqualTo("c2");
        assertThat(page.changes()).containsExactly(
                new WorkChange("griote:w_1", WorkChange.Kind.UPDATED, Instant.parse("2026-12-20T10:00:00Z")),
                new WorkChange("griote:w_2", WorkChange.Kind.DELETED, Instant.parse("2026-12-21T10:00:00Z")));
    }

    @Test
    @DisplayName("turns a platform work into the canonical model, and a missing one into nothing")
    void readsMetadata() {
        Optional<CanonicalWork> work = connector.fetchMetadata("griote:w_1");

        assertThat(work).hasValueSatisfying(found -> {
            assertThat(found.sourceRef()).isEqualTo("griote:w_1");
            assertThat(found.title()).isEqualTo("Capteurs urbains");
            assertThat(found.authors()).containsExactly("A. Nguema");
            assertThat(found.published()).isTrue();
            assertThat(found.files()).singleElement().satisfies(file -> assertThat(file.mediaType()).isEqualTo("application/pdf"));
        });
        assertThat(connector.fetchMetadata("griote:gone")).isEmpty();
        assertThat(connector.fetchMetadata("local:w_1")).isEmpty();
    }

    @Test
    @DisplayName("streams a file, and refuses identifiers that could leave the API")
    void streamsFile() throws IOException {
        try (InputStream file = connector.fetchContent("griote:w_1", "main")) {
            assertThat(new String(file.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("%PDF-fake");
        }
        assertThatThrownBy(() -> connector.fetchContent("griote:w_1", "../secret")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("checks access for every candidate in one call, with the service token, keeping only what was asked")
    void checksAccessInOneCall() {
        assertThat(connector.accessible("1234", List.of("griote:w_1", "griote:w_2", "local:w_3")))
                .containsExactly("griote:w_1");
        assertThat(requests.get("access")).contains("\"subject\":\"1234\"").contains("\"w_1\"").contains("\"w_2\"").doesNotContain("w_3");
        assertThat(requests.get("authorization")).isEqualTo("Bearer service-token");
        assertThat(connector.accessible("1234", List.of("local:w_3"))).isEmpty();
    }

    private void works(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        switch (path) {
            case "/v1/works" -> {
                requests.put("query", exchange.getRequestURI().getQuery());
                reply(exchange, 200, "application/json", """
                        {"items":[
                          {"id":"w_1","change":"UPDATED","occurredAt":"2026-12-20T10:00:00Z"},
                          {"id":"w_2","change":"DELETED","occurredAt":"2026-12-21T10:00:00Z"},
                          {"id":"w_3","change":"RENAMED","occurredAt":"2026-12-21T11:00:00Z"},
                          {"id":"../w","change":"UPDATED","occurredAt":"2026-12-21T12:00:00Z"}
                        ],"nextCursor":"c2"}""");
            }
            case "/v1/works/w_1" -> reply(exchange, 200, "application/json", """
                    {"id":"w_1","title":"Capteurs urbains","authors":["A. Nguema"],"discipline":"Informatique",
                     "license":"CC-BY-4.0","status":"PUBLISHED","url":"https://griote-project.org/works/w_1",
                     "files":[{"id":"main","mediaType":"application/pdf"}],"updatedAt":"2026-12-20T10:00:00Z"}""");
            case "/v1/works/w_1/files/main" -> reply(exchange, 200, "application/pdf", "%PDF-fake");
            default -> reply(exchange, 404, "application/json", "{}");
        }
    }

    private static void reply(HttpExchange exchange, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", type);
        exchange.sendResponseHeaders(status, bytes.length);
        try (var out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
