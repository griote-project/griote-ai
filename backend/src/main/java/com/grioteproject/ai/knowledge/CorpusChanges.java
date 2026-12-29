package com.grioteproject.ai.knowledge;

import com.grioteproject.ai.integration.WorkChange;

/**
 * Changes announced by the source (the webhooks work.updated, work.deleted and
 * work.access_changed): queued, then applied to the index one by one, at least once.
 */
public interface CorpusChanges {

    void submit(WorkChange change);
}
