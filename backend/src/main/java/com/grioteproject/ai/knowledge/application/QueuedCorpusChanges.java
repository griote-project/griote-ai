package com.grioteproject.ai.knowledge.application;

import com.grioteproject.ai.integration.WorkChange;
import com.grioteproject.ai.knowledge.CorpusChanges;
import com.grioteproject.ai.knowledge.port.ChangeQueue;

/** A webhook returns as soon as its change is queued: indexing a thesis takes longer than an HTTP call should. */
public class QueuedCorpusChanges implements CorpusChanges {

    private final ChangeQueue queue;

    public QueuedCorpusChanges(ChangeQueue queue, IngestionService ingestion) {
        this.queue = queue;
        queue.subscribe(ingestion::apply);
    }

    @Override
    public void submit(WorkChange change) {
        queue.publish(change);
    }
}
