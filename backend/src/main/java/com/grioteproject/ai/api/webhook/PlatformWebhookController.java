package com.grioteproject.ai.api.webhook;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.grioteproject.ai.api.ApiProperties;
import com.grioteproject.ai.integration.WorkAccessCache;
import com.grioteproject.ai.integration.WorkChange;
import com.grioteproject.ai.knowledge.CorpusChanges;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * The webhooks of Griote Platform (dossier, section 7): work.updated, work.deleted and
 * work.access_changed. The signature is checked on the raw body before anything is parsed; the
 * change is queued and the call returns 202 at once. Delivering the same webhook twice is
 * harmless: ingestion is idempotent on the content hash.
 */
@RestController
class PlatformWebhookController {

    private static final Map<String, WorkChange.Kind> EVENTS = Map.of(
            "work.updated", WorkChange.Kind.UPDATED,
            "work.deleted", WorkChange.Kind.DELETED,
            "work.access_changed", WorkChange.Kind.ACCESS_CHANGED);
    private static final Pattern WORK_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final String PLATFORM_PREFIX = "griote:";

    private final WebhookSignature signature;
    private final ObjectMapper json;
    private final CorpusChanges changes;
    private final WorkAccessCache access;
    private final Clock clock;

    PlatformWebhookController(ApiProperties properties, ObjectMapper json, CorpusChanges changes, WorkAccessCache access, Clock clock) {
        this.signature = new WebhookSignature(properties.webhookSecret(), properties.webhookTolerance());
        this.json = json;
        this.changes = changes;
        this.access = access;
        this.clock = clock;
    }

    @PostMapping("/api/v1/webhooks/platform")
    ResponseEntity<Void> receive(@RequestHeader(name = "X-Griote-Timestamp", required = false) String timestamp,
                                 @RequestHeader(name = "X-Griote-Signature", required = false) String signed,
                                 @RequestBody byte[] body) {
        if (!signature.configured()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
        if (!signature.verify(timestamp, signed, body, clock.instant())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Event event;
        try {
            event = json.readValue(body, Event.class);
        } catch (JacksonException exception) {
            return ResponseEntity.badRequest().build();
        }
        WorkChange.Kind kind = event.type() == null ? null : EVENTS.get(event.type());
        if (kind == null || event.workId() == null || !WORK_ID.matcher(event.workId()).matches()) {
            return ResponseEntity.badRequest().build();
        }
        String sourceRef = PLATFORM_PREFIX + event.workId();
        if (kind != WorkChange.Kind.UPDATED) {
            // Before the queue: from now on no answer reuses a decision made under the old rights.
            access.invalidate(sourceRef);
        }
        changes.submit(new WorkChange(sourceRef, kind, event.occurredAt() == null ? clock.instant() : event.occurredAt()));
        return ResponseEntity.accepted().build();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Event(String type, String workId, Instant occurredAt) {
    }
}
