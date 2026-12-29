package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.integration.WorkChange;
import com.grioteproject.ai.knowledge.port.ChangeQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Without Valkey: each change is applied at once on a virtual thread of this instance. Nothing
 * survives a restart; the next full synchronisation catches up, since the source stays the truth.
 */
public class DirectChangeQueue implements ChangeQueue, AutoCloseable {

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final AtomicLong inFlight = new AtomicLong();
    private volatile Consumer<WorkChange> handler;

    @Override
    public void publish(WorkChange change) {
        Consumer<WorkChange> current = handler;
        if (current == null) {
            throw new IllegalStateException("no subscriber yet");
        }
        inFlight.incrementAndGet();
        executor.execute(() -> {
            try {
                current.accept(change);
            } finally {
                inFlight.decrementAndGet();
            }
        });
    }

    @Override
    public void subscribe(Consumer<WorkChange> handler) {
        this.handler = handler;
    }

    @Override
    public long pending() {
        return inFlight.get();
    }

    @Override
    public void close() {
        executor.close();
    }
}
