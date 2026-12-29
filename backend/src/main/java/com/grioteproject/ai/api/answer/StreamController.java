package com.grioteproject.ai.api.answer;

import com.grioteproject.ai.api.ApiProperties;
import com.grioteproject.ai.identity.CurrentUser;
import com.grioteproject.ai.identity.CurrentUserProvider;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Resuming and stopping a streamed answer, on any replica. Both are 404 for a stream that is not
 * the caller's, so that a stream id reveals nothing about someone else's answer.
 */
@RestController
class StreamController {

    private final CurrentUserProvider users;
    private final AnswerReplay replay;
    private final ExecutorService executor;
    private final ApiProperties properties;

    StreamController(CurrentUserProvider users, AnswerReplay replay, @Qualifier("answerExecutor") ExecutorService executor,
                     ApiProperties properties) {
        this.users = users;
        this.replay = replay;
        this.executor = executor;
        this.properties = properties;
    }

    @GetMapping(path = "/api/v1/streams/{streamId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    ResponseEntity<SseEmitter> resume(@PathVariable UUID streamId,
                                      @RequestHeader(name = "Last-Event-ID", required = false) String lastEventId) {
        CurrentUser user = users.current();
        if (!replay.available() || !replay.owns(streamId, user.id())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        long after = parse(lastEventId);
        SseEmitter emitter = new SseEmitter(properties.answerTimeout().toMillis());
        executor.execute(() -> {
            try {
                replay.follow(streamId, after, properties.answerTimeout(), event -> {
                    try {
                        emitter.send(SseEmitter.event().id(Long.toString(event.id())).name(event.name())
                                .data(event.json(), MediaType.APPLICATION_JSON));
                    } catch (IOException exception) {
                        throw new java.io.UncheckedIOException(exception);
                    }
                });
                emitter.complete();
            } catch (RuntimeException exception) {
                emitter.completeWithError(exception);
            }
        });
        return ResponseEntity.ok().header("X-Accel-Buffering", "no").body(emitter);
    }

    @DeleteMapping("/api/v1/streams/{streamId}")
    ResponseEntity<Void> stop(@PathVariable UUID streamId) {
        if (!replay.available() || !replay.owns(streamId, users.current().id())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        replay.requestCancel(streamId);
        return ResponseEntity.accepted().build();
    }

    private static long parse(String lastEventId) {
        if (lastEventId == null) {
            return 0;
        }
        try {
            return Math.max(0, Long.parseLong(lastEventId.strip()));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
