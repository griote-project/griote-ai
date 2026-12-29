package com.grioteproject.ai.api.answer;

import static org.assertj.core.api.Assertions.assertThat;

import com.grioteproject.ai.support.Valkey;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ValkeyAnswerReplayIT {

    private final ValkeyAnswerReplay replay = new ValkeyAnswerReplay(Valkey.template(), Duration.ofMinutes(10));

    @Test
    @DisplayName("replays only what follows Last-Event-ID, then the events still to come, up to the end")
    void resumesAfterLastEvent() throws Exception {
        UUID stream = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        replay.open(stream, owner);
        replay.append(stream, 1, "sources", "{}");
        replay.append(stream, 2, "delta", "{\"text\":\"Bon\"}");
        replay.append(stream, 3, "delta", "{\"text\":\"jour\"}");

        List<AnswerReplay.Event> received = new CopyOnWriteArrayList<>();
        CompletableFuture<Void> following = CompletableFuture.runAsync(
                () -> replay.follow(stream, 2, Duration.ofSeconds(10), received::add));
        Thread.sleep(300);
        replay.append(stream, 4, "done", "{\"outcome\":\"ANSWERED\"}");
        following.get(10, TimeUnit.SECONDS);

        assertThat(received).extracting(AnswerReplay.Event::id).containsExactly(3L, 4L);
        assertThat(received.getLast().name()).isEqualTo("done");
    }

    @Test
    @DisplayName("knows the owner of a stream and carries a stop request to any replica")
    void ownerAndCancel() {
        UUID stream = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        replay.open(stream, owner);

        assertThat(replay.owns(stream, owner)).isTrue();
        assertThat(replay.owns(stream, UUID.randomUUID())).isFalse();
        assertThat(replay.cancelRequested(stream)).isFalse();

        new ValkeyAnswerReplay(Valkey.template(), Duration.ofMinutes(10)).requestCancel(stream);

        assertThat(replay.cancelRequested(stream)).isTrue();
    }
}
