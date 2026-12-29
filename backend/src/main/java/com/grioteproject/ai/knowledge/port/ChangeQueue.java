package com.grioteproject.ai.knowledge.port;

import com.grioteproject.ai.integration.WorkChange;
import java.util.function.Consumer;

/**
 * The ingestion queue of the dossier (section 9: Valkey Streams, a consumer group, kept until
 * acknowledged). A handler that throws leaves the change pending: it is delivered again.
 */
public interface ChangeQueue {

    void publish(WorkChange change);

    /** Starts delivering to {@code handler}; called once, when the application is ready. */
    void subscribe(Consumer<WorkChange> handler);

    /** Changes published and not yet acknowledged: the ingestion lag of section 12. */
    long pending();
}
